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
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class PlayArtistTest {
    @get:Rule
    val grantPermissionRule: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO)

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val manager = AppFunctionManager.getInstance(context)!!
    private val insertedSongs = mutableListOf<Uri>()

    @After
    fun tearDown() =
        runBlocking {
            withMediaController { it.stop() }
            insertedSongs.forEach { context.contentResolver.delete(it, null, null) }
        }

    @Test
    fun shouldPlayTheSongsByTheArtistWhoseNameMatchesIgnoringCase() =
        runBlocking {
            // Arrange
            val artist = "DJ Mini Test Artist ${UUID.randomUUID()}"
            insertSong(title = "Opening $artist", artist = artist)
            val request = playArtistRequest(artist = artist.lowercase())

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertEquals(expected = "Opening $artist", actual = response.playedSong().title)
        }

    @Test
    fun shouldPlayEverySongThatCreditsTheArtistAmongOtherArtistsOnceAndThenStop() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val artist = "DJ Mini Test Artist $id"
            val otherArtist = "DJ Mini Test Other Artist $id"
            val songsByArtist =
                mapOf(
                    "Alone $id" to artist,
                    "Shared $id" to "$artist、$otherArtist",
                    "Listed $id" to "$otherArtist, $artist",
                    "Featured $id" to "$otherArtist feat. $artist",
                )
            songsByArtist.forEach { (title, credit) -> insertSong(title = title, artist = credit) }
            insertSong(title = "Other $id", artist = otherArtist)
            val request = playArtistRequest(artist = artist)

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertContains(iterable = songsByArtist.keys, element = response.playedSong().title)
            withMediaController { controller ->
                awaitMediaItemCount(controller = controller, count = songsByArtist.size)
                withTimeout(1.minutes) {
                    while (controller.playbackState != Player.STATE_ENDED) delay(100)
                }
                delay(5.seconds)
                assertEquals(expected = Player.STATE_ENDED, actual = controller.playbackState)
                assertEquals(expected = songsByArtist.keys.sorted(), actual = queuedTitles(controller).sorted())
            }
        }

    @Test
    fun shouldNotPlaySongsByAnArtistWhoseNameContainsTheGivenNameOnlyAsPartOfAWord() =
        runBlocking<Unit> {
            // Arrange
            val artist = "DJ Mini Test Artist ${UUID.randomUUID()}"
            insertSong(title = "Longer Name $artist", artist = "${artist}B")
            insertSong(title = "Prefixed Name $artist", artist = "B$artist")
            val request = playArtistRequest(artist = artist)

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertIs<AppFunctionElementNotFoundException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    @Test
    fun shouldReturnTheSongThatStartsPlayingFirst() =
        runBlocking {
            // Arrange
            val artist = "DJ Mini Test Artist ${UUID.randomUUID()}"
            listOf("Opening", "Interlude", "Ending").forEach { insertSong(title = "$it $artist", artist = artist) }
            val request = playArtistRequest(artist = artist)

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            withMediaController { controller ->
                awaitMediaItemCount(controller = controller, count = 1)
                assertEquals(expected = queuedTitles(controller).first(), actual = response.playedSong().title)
            }
        }

    @Test
    fun shouldPickTheFirstSongAtRandomFromTheSongsByTheArtist() =
        runBlocking {
            // Arrange
            val artist = "DJ Mini Test Artist ${UUID.randomUUID()}"
            listOf("A", "B", "C", "D").forEach { insertSong(title = "$it $artist", artist = artist) }
            val request = playArtistRequest(artist = artist)

            // Act
            val responses = List(10) { manager.executeAppFunction(request) }

            // Assert
            val firstTitles = responses.map { it.playedSong().title }
            assertTrue(actual = firstTitles.distinct().size > 1, message = "Every call played $firstTitles first.")
        }

    @Test
    fun shouldPlayOneOfTheThreeSongsByTheArtistThatSoundMostLikeTheFirstSongNext() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val artist = "DJ Mini Test Artist $id"
            val tones =
                listOf(440.0, 445.0, 450.0, 455.0).map { frequency ->
                    "Tone $frequency Hz $id".also { insertSong(title = it, artist = artist, samples = tone(frequency)) }
                }
            val noises =
                (0..3).map { seed ->
                    "Noise $seed $id".also { insertSong(title = it, artist = artist, samples = noise(seed)) }
                }
            val request = playArtistRequest(artist = artist)

            // Act
            val firstAndNextTitles =
                List(5) {
                    manager.executeAppFunction(request)
                    withMediaController { controller ->
                        awaitMediaItemCount(controller = controller, count = 2)
                        val titles = queuedTitles(controller).take(2)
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
    fun shouldNotPlaySongsThatTheArtistOnlyWrote() =
        runBlocking<Unit> {
            // Arrange
            val artist = "DJ Mini Test Writer ${UUID.randomUUID()}"
            insertSong(title = "Written $artist", tags = mapOf("COMPOSER" to artist, "LYRICIST" to artist))
            val request = playArtistRequest(artist = artist)

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertIs<AppFunctionElementNotFoundException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    @Test
    fun shouldFailWhenNoSongIsByTheArtist() =
        runBlocking<Unit> {
            // Arrange
            val request = playArtistRequest(artist = "DJ Mini Missing Artist ${UUID.randomUUID()}")

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertIs<AppFunctionElementNotFoundException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    @Test
    fun shouldFailWhenNoArtistIsGiven() =
        runBlocking<Unit> {
            // Arrange
            val request = playArtistRequest(artist = " ")

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertIs<AppFunctionInvalidArgumentException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    private suspend fun playArtistRequest(artist: String): ExecuteAppFunctionRequest {
        val playArtist = awaitPlayArtistRegistered()
        return ExecuteAppFunctionRequest(
            targetPackageName = context.packageName,
            functionIdentifier = playArtist.id,
            functionParameters =
                AppFunctionData
                    .Builder(playArtist.parameters, playArtist.components)
                    .setString("artist", artist)
                    .build(),
        )
    }

    private suspend fun awaitPlayArtistRegistered(): AppFunctionMetadata =
        withTimeout(1.minutes) {
            var playArtist = findPlayArtist()
            while (playArtist == null) {
                delay(1.seconds)
                playArtist = findPlayArtist()
            }
            playArtist
        }

    private suspend fun findPlayArtist(): AppFunctionMetadata? =
        manager
            .searchAppFunctions(AppFunctionSearchSpec(packageNames = setOf(context.packageName)))
            .singleOrNull { it.id.endsWith("#playArtist") }

    private fun ExecuteAppFunctionResponse.playedSong(): PlayedSong =
        (this as ExecuteAppFunctionResponse.Success)
            .returnValue
            .getAppFunctionData(ExecuteAppFunctionResponse.Success.PROPERTY_RETURN_VALUE)!!
            .deserialize(PlayedSong::class.java)

    private fun queuedTitles(controller: MediaController): List<String> =
        List(controller.mediaItemCount) {
            controller
                .getMediaItemAt(it)
                .mediaMetadata
                .title
                .toString()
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
        artist: String? = null,
        tags: Map<String, String> = emptyMap(),
        samples: FloatArray = silence(),
    ) {
        val resolver = context.contentResolver
        val values =
            ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, "$title.flac")
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/flac")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/DJ Mini Test")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        val uri = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)!!
        insertedSongs += uri
        val artistTag = artist?.let { mapOf("ARTIST" to it) }.orEmpty()
        resolver.openOutputStream(uri)!!.use { it.write(flac(samples = samples, tags = mapOf("TITLE" to title) + artistTag + tags)) }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
    }

    private fun tone(frequency: Double): FloatArray =
        FloatArray(FLAC_BLOCK_SIZE * SOUND_BLOCKS) { (sin(2 * PI * frequency * it / SAMPLE_RATE) * 0.5).toFloat() }

    private fun noise(seed: Int): FloatArray {
        val random = Random(seed)
        return FloatArray(FLAC_BLOCK_SIZE * SOUND_BLOCKS) { random.nextFloat() - 0.5f }
    }

    private fun silence(): FloatArray = FloatArray(FLAC_BLOCK_SIZE * SILENCE_BLOCKS)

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
