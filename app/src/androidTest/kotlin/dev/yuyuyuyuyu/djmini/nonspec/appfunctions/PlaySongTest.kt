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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class PlaySongTest {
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
    fun shouldPlayTheSongWhoseTitleMatchesIgnoringCase() =
        runBlocking {
            // Arrange
            val title = "DJ Mini Test Song ${UUID.randomUUID()}"
            insertTaggedSong(title = title)

            // Act
            val response = executePlaySong("title" to title.lowercase())

            // Assert
            assertEquals(title, response.playedSong().title)
        }

    @Test
    fun shouldPlayASongWhoseTitleContainsTheGivenText() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val title = "Opening Theme $id"
            insertTaggedSong(title = title)

            // Act
            val response = executePlaySong("title" to "Theme $id")

            // Assert
            assertEquals(title, response.playedSong().title)
        }

    @Test
    fun shouldPlayTheSongWhoseTitleIsExactlyTheGivenTitleWhenSeveralSongsMatch() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val title = "Opening $id"
            insertTaggedSong(title = "Acoustic $title")
            insertTaggedSong(title = title)

            // Act
            val response = executePlaySong("title" to title)

            // Assert
            assertEquals(title, response.playedSong().title)
        }

    @Test
    fun shouldPlayTheFirstMatchInTitleOrderWhenNoTitleIsExactlyTheGivenTitle() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            insertTaggedSong(title = "b Opening $id")
            insertTaggedSong(title = "A Opening $id")
            insertTaggedSong(title = "C Opening $id")

            // Act
            val response = executePlaySong("title" to "Opening $id")

            // Assert
            assertEquals("A Opening $id", response.playedSong().title)
        }

    @Test
    fun shouldPlayTheSongByTheGivenArtistWhenSongsByOtherArtistsHaveTheSameTitle() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val title = "Opening $id"
            insertTaggedSong(title = title, tags = mapOf("ARTIST" to "Artist A $id"))
            insertTaggedSong(title = title, tags = mapOf("ARTIST" to "Artist B $id"))

            // Act
            val response = executePlaySong("title" to title, "artist" to "artist b $id")

            // Assert
            assertEquals("Artist B $id", response.playedSong().artist)
        }

    @Test
    fun shouldPlayASongOfTheGivenAlbumWhenOnlyTheAlbumIsGiven() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val album = "DJ Mini Test Album $id"
            insertTaggedSong(title = "Opening $id", tags = mapOf("ALBUM" to album))

            // Act
            val response = executePlaySong("album" to album)

            // Assert
            assertEquals(PlayedSong(title = "Opening $id", artist = null, album = album), response.playedSong())
        }

    @Test
    fun shouldPlayOneOfTheThreeSongsThatSoundMostLikeTheFirstSongNext() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val first = "Tone 440.0 Hz $id"
            insertTaggedSong(title = "Noise $id", samples = noise(seed = 0))
            insertTaggedSong(title = first, samples = tone(440.0))
            val similar = insertSimilarTones(id)

            // Act
            executePlaySong("title" to first)

            // Assert
            assertTrue(nextSongTitle() in similar)
        }

    @Test
    fun shouldNotAlwaysPlayTheSameSongNext() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val first = "Tone 440.0 Hz $id"
            insertTaggedSong(title = first, samples = tone(440.0))
            insertSimilarTones(id)

            // Act
            val nextTitles =
                List(10) {
                    executePlaySong("title" to first)
                    nextSongTitle().also { withMediaController { controller -> controller.stop() } }
                }

            // Assert
            assertTrue(nextTitles.toSet().size > 1)
        }

    @Test
    fun shouldNotPlayASongThatAlreadyPlayed() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val first = "Low Tone $id"
            insertTaggedSong(title = "Noise $id", samples = noise(seed = 0))
            insertTaggedSong(title = first, samples = tone(440.0))
            insertTaggedSong(title = "High Tone $id", samples = tone(660.0))
            executePlaySong("title" to first)
            withMediaController { awaitMediaItemCount(it, 2) }

            // Act
            withMediaController { it.seekToNextMediaItem() }

            // Assert
            withMediaController { controller ->
                awaitMediaItemCount(controller, 3)
                assertNotEquals(
                    first,
                    controller
                        .getMediaItemAt(2)
                        .mediaMetadata
                        .title
                        .toString(),
                )
            }
        }

    @Test
    fun shouldFailWhenNoSongMatches() =
        runBlocking {
            // Arrange
            val title = "DJ Mini Missing Song ${UUID.randomUUID()}"

            // Act
            val response = executePlaySong("title" to title)

            // Assert
            assertTrue((response as ExecuteAppFunctionResponse.Error).error is AppFunctionElementNotFoundException)
        }

    @Test
    fun shouldFailWhenTheSongWithTheTitleIsNotByTheGivenArtist() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val title = "Opening $id"
            insertTaggedSong(title = title, tags = mapOf("ARTIST" to "Artist A $id"))

            // Act
            val response = executePlaySong("title" to title, "artist" to "Artist B $id")

            // Assert
            assertTrue((response as ExecuteAppFunctionResponse.Error).error is AppFunctionElementNotFoundException)
        }

    @Test
    fun shouldFailWhenNoTitleArtistOrAlbumIsGiven() =
        runBlocking {
            // Act
            val response = executePlaySong("title" to " ")

            // Assert
            assertTrue((response as ExecuteAppFunctionResponse.Error).error is AppFunctionInvalidArgumentException)
        }

    private suspend fun executePlaySong(vararg parameters: Pair<String, String>): ExecuteAppFunctionResponse {
        val manager = AppFunctionManager.getInstance(context)!!
        val metadata = awaitPlaySongRegistered(manager)
        val data =
            AppFunctionData
                .Builder(metadata.parameters, metadata.components)
                .apply { parameters.forEach { (name, value) -> setString(name, value) } }
                .build()
        return manager.executeAppFunction(ExecuteAppFunctionRequest(context.packageName, metadata.id, data))
    }

    private suspend fun awaitPlaySongRegistered(manager: AppFunctionManager): AppFunctionMetadata =
        withTimeout(1.minutes) {
            var playSong = findPlaySong(manager)
            while (playSong == null) {
                delay(1.seconds)
                playSong = findPlaySong(manager)
            }
            playSong
        }

    private suspend fun findPlaySong(manager: AppFunctionManager): AppFunctionMetadata? =
        manager
            .searchAppFunctions(AppFunctionSearchSpec(packageNames = setOf(context.packageName)))
            .singleOrNull { it.id.endsWith("#playSong") }

    private fun ExecuteAppFunctionResponse.playedSong(): PlayedSong =
        (this as ExecuteAppFunctionResponse.Success)
            .returnValue
            .getAppFunctionData(ExecuteAppFunctionResponse.Success.PROPERTY_RETURN_VALUE)!!
            .deserialize(PlayedSong::class.java)

    private fun insertSimilarTones(id: UUID): List<String> =
        listOf(445.0, 450.0, 455.0).map { frequency ->
            "Tone $frequency Hz $id".also { insertTaggedSong(title = it, samples = tone(frequency)) }
        }

    private suspend fun nextSongTitle(): String =
        withMediaController { controller ->
            awaitMediaItemCount(controller, 2)
            controller
                .getMediaItemAt(1)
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

    private fun insertTaggedSong(
        title: String,
        tags: Map<String, String> = emptyMap(),
        samples: FloatArray = silence(),
    ) {
        val resolver = context.contentResolver
        val values =
            ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, "$title ${UUID.randomUUID()}.flac")
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/flac")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/DJ Mini Test")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        val uri = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)!!
        insertedSongs += uri
        resolver.openOutputStream(uri)!!.use { it.write(flac(samples, mapOf("TITLE" to title) + tags)) }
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
