package dev.yuyuyuyuyu.djmini.nonspec.appfunctions

import android.Manifest
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.appfunctions.AppFunctionData
import androidx.appfunctions.AppFunctionElementNotFoundException
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionManager
import androidx.appfunctions.AppFunctionSearchSpec
import androidx.appfunctions.ExecuteAppFunctionRequest
import androidx.appfunctions.ExecuteAppFunctionResponse
import androidx.appfunctions.metadata.AppFunctionMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import dev.yuyuyuyuyu.djmini.appfunctions.PlayedAlbum
import dev.yuyuyuyuyu.djmini.appfunctions.PlayedSong
import dev.yuyuyuyuyu.djmini.playback.PlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class MusicAppFunctionServiceTest {
    @get:Rule
    val grantPermissionRule: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO)

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val insertedSongs = mutableListOf<Uri>()

    @After
    fun tearDown() =
        runBlocking {
            withMediaController { it.stop() }
            insertedSongs.forEach { context.contentResolver.delete(it, null, null) }
        }

    @Test
    fun shouldPlayTheSongsOfTheAlbumInTrackOrder() =
        runBlocking {
            // Arrange
            val album = "DJ Mini Test Album ${UUID.randomUUID()}"
            insertAlbumSong(album, track = 2, title = "B Second $album")
            insertAlbumSong(album, track = 3, title = "A Third $album")
            insertAlbumSong(album, track = 1, title = "C First $album")

            // Act
            val response = executePlayAlbum(album = album.lowercase())

            // Assert
            val playedAlbum =
                (response as ExecuteAppFunctionResponse.Success)
                    .returnValue
                    .getAppFunctionData(ExecuteAppFunctionResponse.Success.PROPERTY_RETURN_VALUE)!!
                    .deserialize(PlayedAlbum::class.java)
            val trackOrder = listOf("C First $album", "B Second $album", "A Third $album")
            assertEquals(expected = album, actual = playedAlbum.title)
            assertEquals(expected = trackOrder, actual = playedAlbum.songs.map { it.title })
            withMediaController { controller ->
                awaitMediaItemCount(controller, 3)
                assertEquals(
                    expected = trackOrder,
                    actual =
                        List(controller.mediaItemCount) {
                            controller
                                .getMediaItemAt(it)
                                .mediaMetadata
                                .title
                                .toString()
                        },
                )
            }
        }

    @Test
    fun shouldStopAfterTheLastSongOfTheAlbum() =
        runBlocking {
            // Arrange
            val album = "DJ Mini Test Album ${UUID.randomUUID()}"
            insertAlbumSong(album, track = 1, title = "First $album")
            insertAlbumSong(album, track = 2, title = "Last $album")
            insertSong("DJ Mini Test Tone ${UUID.randomUUID()}", toneWav(frequency = 440.0))

            // Act
            executePlayAlbum(album = album)

            // Assert
            withMediaController { controller ->
                awaitMediaItemCount(controller, 2)
                withTimeout(1.minutes) {
                    while (controller.playbackState != Player.STATE_ENDED) delay(100)
                }
                delay(5.seconds)
                assertEquals(expected = Player.STATE_ENDED, actual = controller.playbackState)
                assertEquals(expected = 2, actual = controller.mediaItemCount)
                assertEquals(expected = "Last $album", actual = controller.mediaMetadata.title.toString())
            }
        }

    @Test
    fun shouldFailWhenNoAlbumMatches() =
        runBlocking<Unit> {
            // Arrange
            val album = "DJ Mini Missing Album ${UUID.randomUUID()}"

            // Act
            val response = executePlayAlbum(album = album)

            // Assert
            assertIs<AppFunctionElementNotFoundException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    @Test
    fun shouldFailWhenNoAlbumTitleIsGiven() =
        runBlocking<Unit> {
            // Act
            val response = executePlayAlbum(album = " ")

            // Assert
            assertIs<AppFunctionInvalidArgumentException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    @Test
    fun shouldPlayEverySongCreditedToTheArtistOnceAndThenStop() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val artist = "DJ Mini Test Artist $id"
            val otherArtist = "DJ Mini Test Other Artist $id"
            val songsByArtist =
                mapOf(
                    "Alone $id" to artist,
                    "Shared $id" to "$artist、$otherArtist",
                    "Featured $id" to "$otherArtist feat. $artist",
                )
            songsByArtist.forEach { (title, credit) -> insertArtistSong(artist = credit, title = title, samples = silence()) }
            insertArtistSong(artist = otherArtist, title = "Other $id", samples = silence())
            insertArtistSong(artist = "${artist}B", title = "Longer Name $id", samples = silence())
            insertSong("DJ Mini Test Song $id")

            // Act
            val response = executePlayArtist(artist = artist.lowercase())

            // Assert
            assertEverySongPlayedOnceAndThenStopped(response = response, titles = songsByArtist.keys)
        }

    @Test
    fun shouldPlayOneOfTheThreeSongsByTheArtistThatSoundMostLikeTheFirstSongNext() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val artist = "DJ Mini Test Artist $id"
            val tones =
                listOf(440.0, 445.0, 450.0, 455.0).map { frequency ->
                    "Tone $frequency Hz $id".also { insertArtistSong(artist = artist, title = it, samples = tone(frequency)) }
                }
            val noises =
                (0..3).map { seed ->
                    "Noise $seed $id".also { insertArtistSong(artist = artist, title = it, samples = noise(seed)) }
                }

            // Act
            val firstAndNextTitles =
                List(5) {
                    executePlayArtist(artist = artist)
                    withMediaController { controller ->
                        awaitMediaItemCount(controller, 2)
                        val titles =
                            List(2) {
                                controller
                                    .getMediaItemAt(it)
                                    .mediaMetadata
                                    .title
                                    .toString()
                            }
                        controller.stop()
                        titles
                    }
                }

            // Assert
            firstAndNextTitles.forEach { (first, next) ->
                val soundsLikeFirst = if (first in tones) tones else noises
                assertContains(iterable = soundsLikeFirst, element = next)
            }
        }

    @Test
    fun shouldFailWhenNoSongIsByTheArtist() =
        runBlocking<Unit> {
            // Arrange
            val artist = "DJ Mini Missing Artist ${UUID.randomUUID()}"

            // Act
            val response = executePlayArtist(artist = artist)

            // Assert
            assertIs<AppFunctionElementNotFoundException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    @Test
    fun shouldFailWhenNoArtistIsGiven() =
        runBlocking<Unit> {
            // Act
            val response = executePlayArtist(artist = " ")

            // Assert
            assertIs<AppFunctionInvalidArgumentException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    @Test
    fun shouldPlayEverySongWhoseMusicOrLyricsTheSongwriterWroteOnceAndThenStop() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val songwriter = "DJ Mini Test Songwriter $id"
            val otherSongwriter = "DJ Mini Test Other Songwriter $id"
            val songsBySongwriter =
                mapOf(
                    "Music $id" to mapOf("COMPOSER" to songwriter, "LYRICIST" to otherSongwriter),
                    "Lyrics $id" to mapOf("COMPOSER" to otherSongwriter, "LYRICIST" to songwriter),
                    "Both $id" to mapOf("COMPOSER" to songwriter, "LYRICIST" to songwriter),
                    "Shared $id" to mapOf("COMPOSER" to "$otherSongwriter / $songwriter"),
                )
            songsBySongwriter.forEach { (title, tags) -> insertTaggedSong(title = title, tags = tags) }
            insertTaggedSong(title = "Performed $id", tags = mapOf("ARTIST" to songwriter, "COMPOSER" to otherSongwriter))
            insertTaggedSong(title = "Longer Name $id", tags = mapOf("COMPOSER" to "${songwriter}B", "LYRICIST" to "${songwriter}B"))

            // Act
            val response = executePlaySongwriter(songwriter = songwriter.lowercase())

            // Assert
            assertEverySongPlayedOnceAndThenStopped(response = response, titles = songsBySongwriter.keys)
        }

    @Test
    fun shouldNotPlaySongsThatTheArtistOnlyPerformsForTheSongwriter() =
        runBlocking<Unit> {
            // Arrange
            val name = "DJ Mini Test Singer ${UUID.randomUUID()}"
            insertTaggedSong(title = "Performed $name", tags = mapOf("ARTIST" to name))

            // Act
            val response = executePlaySongwriter(songwriter = name)

            // Assert
            assertIs<AppFunctionElementNotFoundException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    @Test
    fun shouldNotPlaySongsThatTheSongwriterOnlyWroteForTheArtist() =
        runBlocking<Unit> {
            // Arrange
            val name = "DJ Mini Test Writer ${UUID.randomUUID()}"
            insertTaggedSong(title = "Written $name", tags = mapOf("COMPOSER" to name, "LYRICIST" to name))

            // Act
            val response = executePlayArtist(artist = name)

            // Assert
            assertIs<AppFunctionElementNotFoundException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    @Test
    fun shouldFailWhenNoSongwriterIsGiven() =
        runBlocking<Unit> {
            // Act
            val response = executePlaySongwriter(songwriter = " ")

            // Assert
            assertIs<AppFunctionInvalidArgumentException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    private suspend fun executePlayAlbum(album: String): ExecuteAppFunctionResponse = executeAppFunction("playAlbum", "album" to album)

    private suspend fun executePlayArtist(artist: String): ExecuteAppFunctionResponse = executeAppFunction("playArtist", "artist" to artist)

    private suspend fun executePlaySongwriter(songwriter: String): ExecuteAppFunctionResponse =
        executeAppFunction("playSongwriter", "songwriter" to songwriter)

    private suspend fun executeAppFunction(
        name: String,
        parameter: Pair<String, String>,
    ): ExecuteAppFunctionResponse {
        val manager = AppFunctionManager.getInstance(context)!!
        val metadata = awaitRegistered(manager = manager, name = name)
        val parameters =
            AppFunctionData
                .Builder(metadata.parameters, metadata.components)
                .setString(parameter.first, parameter.second)
                .build()
        return manager.executeAppFunction(ExecuteAppFunctionRequest(context.packageName, metadata.id, parameters))
    }

    private suspend fun awaitRegistered(
        manager: AppFunctionManager,
        name: String,
    ): AppFunctionMetadata =
        withTimeout(1.minutes) {
            var function = find(manager = manager, name = name)
            while (function == null) {
                delay(1.seconds)
                function = find(manager = manager, name = name)
            }
            function
        }

    private suspend fun find(
        manager: AppFunctionManager,
        name: String,
    ): AppFunctionMetadata? =
        manager
            .searchAppFunctions(AppFunctionSearchSpec(packageNames = setOf(context.packageName)))
            .singleOrNull { it.id.endsWith("#$name") }

    private suspend fun assertEverySongPlayedOnceAndThenStopped(
        response: ExecuteAppFunctionResponse,
        titles: Set<String>,
    ) {
        val playedSong =
            (response as ExecuteAppFunctionResponse.Success)
                .returnValue
                .getAppFunctionData(ExecuteAppFunctionResponse.Success.PROPERTY_RETURN_VALUE)!!
                .deserialize(PlayedSong::class.java)
        assertContains(iterable = titles, element = playedSong.title)
        withMediaController { controller ->
            awaitMediaItemCount(controller, titles.size)
            withTimeout(1.minutes) {
                while (controller.playbackState != Player.STATE_ENDED) delay(100)
            }
            delay(5.seconds)
            assertEquals(expected = Player.STATE_ENDED, actual = controller.playbackState)
            assertEquals(
                expected = titles.sorted(),
                actual =
                    List(controller.mediaItemCount) {
                        controller
                            .getMediaItemAt(it)
                            .mediaMetadata
                            .title
                            .toString()
                    }.sorted(),
            )
        }
    }

    private suspend fun awaitMediaItemCount(
        controller: MediaController,
        count: Int,
    ) {
        withTimeout(5.minutes) {
            while (controller.mediaItemCount < count) delay(100)
        }
    }

    private fun insertSong(
        title: String,
        wav: ByteArray = silentWav(seconds = 30),
    ) = insertSongFile("$title.wav", "audio/x-wav", wav)

    private fun insertAlbumSong(
        album: String,
        track: Int,
        title: String,
    ) = insertSongFile(
        "$title.flac",
        "audio/flac",
        flac(silence(), mapOf("TITLE" to title, "ALBUM" to album, "ARTIST" to "DJ Mini Test Artist", "TRACKNUMBER" to "$track")),
    )

    private fun insertArtistSong(
        artist: String,
        title: String,
        samples: FloatArray,
    ) = insertTaggedSong(title = title, tags = mapOf("ARTIST" to artist), samples = samples)

    private fun insertTaggedSong(
        title: String,
        tags: Map<String, String>,
        samples: FloatArray = silence(),
    ) = insertSongFile("$title.flac", "audio/flac", flac(samples, mapOf("TITLE" to title) + tags))

    private fun insertSongFile(
        displayName: String,
        mimeType: String,
        bytes: ByteArray,
    ) {
        val resolver = context.contentResolver
        val values =
            ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Audio.Media.MIME_TYPE, mimeType)
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/DJ Mini Test")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        val uri = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)!!
        insertedSongs += uri
        resolver.openOutputStream(uri)!!.use { it.write(bytes) }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
    }

    private fun silentWav(seconds: Int): ByteArray {
        val sampleRate = 8000
        val samples = ByteArray(sampleRate * seconds) { 0x80.toByte() }
        val header =
            ByteBuffer
                .allocate(44)
                .order(ByteOrder.LITTLE_ENDIAN)
                .put("RIFF".toByteArray())
                .putInt(36 + samples.size)
                .put("WAVE".toByteArray())
                .put("fmt ".toByteArray())
                .putInt(16)
                .putShort(1)
                .putShort(1)
                .putInt(sampleRate)
                .putInt(sampleRate)
                .putShort(1)
                .putShort(8)
                .put("data".toByteArray())
                .putInt(samples.size)
                .array()
        return ByteArrayOutputStream()
            .apply {
                write(header)
                write(samples)
            }
            .toByteArray()
    }

    private fun toneWav(frequency: Double): ByteArray = wav16Bit(tone(frequency))

    private fun tone(frequency: Double): FloatArray =
        FloatArray(FLAC_BLOCK_SIZE * SOUND_BLOCKS) { (sin(2 * PI * frequency * it / SAMPLE_RATE) * 0.5).toFloat() }

    private fun noise(seed: Int): FloatArray {
        val random = Random(seed)
        return FloatArray(FLAC_BLOCK_SIZE * SOUND_BLOCKS) { random.nextFloat() - 0.5f }
    }

    private fun silence(): FloatArray = FloatArray(FLAC_BLOCK_SIZE * SILENCE_BLOCKS)

    private fun wav16Bit(samples: FloatArray): ByteArray {
        val data = ByteBuffer.allocate(samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        samples.forEach { data.putShort((it * Short.MAX_VALUE).toInt().toShort()) }
        val header =
            ByteBuffer
                .allocate(44)
                .order(ByteOrder.LITTLE_ENDIAN)
                .put("RIFF".toByteArray())
                .putInt(36 + data.capacity())
                .put("WAVE".toByteArray())
                .put("fmt ".toByteArray())
                .putInt(16)
                .putShort(1)
                .putShort(1)
                .putInt(SAMPLE_RATE)
                .putInt(SAMPLE_RATE * 2)
                .putShort(2)
                .putShort(16)
                .put("data".toByteArray())
                .putInt(data.capacity())
                .array()
        return header + data.array()
    }

    private fun flac(
        samples: FloatArray,
        tags: Map<String, String>,
    ): ByteArray {
        val frames = samples.size / FLAC_BLOCK_SIZE
        val streamInfo =
            ByteBuffer
                .allocate(34)
                .putShort(FLAC_BLOCK_SIZE.toShort())
                .putShort(FLAC_BLOCK_SIZE.toShort())
                .put(ByteArray(6))
                .putLong((SAMPLE_RATE.toLong() shl 44) or (15L shl 36) or frames.toLong() * FLAC_BLOCK_SIZE)
                .put(ByteArray(16))
                .array()
        val vendor = "DJ Mini Test".toByteArray()
        val comments = tags.map { (key, value) -> "$key=$value".toByteArray() }
        val vorbisComment =
            ByteBuffer
                .allocate(8 + vendor.size + comments.sumOf { 4 + it.size })
                .order(ByteOrder.LITTLE_ENDIAN)
                .putInt(vendor.size)
                .put(vendor)
                .putInt(comments.size)
                .apply { comments.forEach { putInt(it.size).put(it) } }
                .array()
        return ByteArrayOutputStream()
            .apply {
                write("fLaC".toByteArray())
                write(flacMetadataBlockHeader(type = 0, isLast = false, length = streamInfo.size))
                write(streamInfo)
                write(flacMetadataBlockHeader(type = 4, isLast = true, length = vorbisComment.size))
                write(vorbisComment)
                repeat(frames) {
                    write(flacFrame(number = it, samples = samples.copyOfRange(it * FLAC_BLOCK_SIZE, (it + 1) * FLAC_BLOCK_SIZE)))
                }
            }
            .toByteArray()
    }

    private fun flacMetadataBlockHeader(
        type: Int,
        isLast: Boolean,
        length: Int,
    ): ByteArray =
        byteArrayOf((type or if (isLast) 0x80 else 0).toByte(), (length shr 16).toByte(), (length shr 8).toByte(), length.toByte())

    private fun flacFrame(
        number: Int,
        samples: FloatArray,
    ): ByteArray {
        val header = byteArrayOf(0xFF.toByte(), 0xF8.toByte(), 0xC5.toByte(), 0x08, number.toByte())
        val bigEndianSamples = ByteBuffer.allocate(samples.size * 2)
        samples.forEach { bigEndianSamples.putShort((it * Short.MAX_VALUE).toInt().toShort()) }
        val verbatimSubframe = byteArrayOf(0x02) + bigEndianSamples.array()
        val frame = header + crc8(header) + verbatimSubframe
        val crc = crc16(frame)
        return frame + byteArrayOf((crc shr 8).toByte(), crc.toByte())
    }

    private fun crc8(bytes: ByteArray): Byte {
        var crc = 0
        bytes.forEach { byte ->
            crc = crc xor (byte.toInt() and 0xFF)
            repeat(8) { crc = if (crc and 0x80 != 0) (crc shl 1) xor 0x07 else crc shl 1 }
            crc = crc and 0xFF
        }
        return crc.toByte()
    }

    private fun crc16(bytes: ByteArray): Int {
        var crc = 0
        bytes.forEach { byte ->
            crc = crc xor ((byte.toInt() and 0xFF) shl 8)
            repeat(8) { crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x8005 else crc shl 1 }
            crc = crc and 0xFFFF
        }
        return crc
    }

    private suspend fun <T> withMediaController(block: suspend (MediaController) -> T): T =
        withContext(Dispatchers.Main) {
            val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
            val controller = MediaController.Builder(context, token).buildAsync().await()
            try {
                block(controller)
            } finally {
                controller.release()
            }
        }

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val FLAC_BLOCK_SIZE = 4096
        const val SILENCE_BLOCKS = 4
        const val SOUND_BLOCKS = 40
    }
}
