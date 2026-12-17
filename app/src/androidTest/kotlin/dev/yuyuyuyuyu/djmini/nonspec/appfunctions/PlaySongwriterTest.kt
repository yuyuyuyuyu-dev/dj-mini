package dev.yuyuyuyuyu.djmini.nonspec.appfunctions

import android.Manifest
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
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import dev.yuyuyuyuyu.djmini.appfunctions.PlayedSong
import dev.yuyuyuyuyu.djmini.spec.appfunctions.withMediaController
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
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
class PlaySongwriterTest {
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
    fun shouldPlayTheSongsByTheSongwriterWhoseNameMatchesIgnoringCase() =
        runBlocking {
            // Arrange
            val songwriter = "DJ Mini Test Songwriter ${UUID.randomUUID()}"
            insertSong(title = "Opening $songwriter", tags = mapOf("COMPOSER" to songwriter))
            val request = playSongwriterRequest(songwriter = songwriter.lowercase())

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertEquals(expected = "Opening $songwriter", actual = response.playedSong().title)
        }

    @Test
    fun shouldPlayEverySongThatCreditsTheSongwriterAmongOtherSongwritersOnceAndThenStop() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val songwriter = "DJ Mini Test Songwriter $id"
            val otherSongwriter = "DJ Mini Test Other Songwriter $id"
            val songsBySongwriter =
                mapOf(
                    "Slashed Music $id" to mapOf("COMPOSER" to "$otherSongwriter / $songwriter"),
                    "Listed Music $id" to mapOf("COMPOSER" to "$songwriter, $otherSongwriter"),
                    "Shared Lyrics $id" to mapOf("LYRICIST" to "$otherSongwriter、$songwriter"),
                )
            songsBySongwriter.forEach { (title, tags) -> insertSong(title = title, tags = tags) }
            insertSong(title = "Other $id", tags = mapOf("COMPOSER" to otherSongwriter, "LYRICIST" to otherSongwriter))
            val request = playSongwriterRequest(songwriter = songwriter)

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertContains(iterable = songsBySongwriter.keys, element = response.playedSong().title)
            withMediaController { controller ->
                awaitMediaItemCount(controller = controller, count = songsBySongwriter.size)
                withTimeout(1.minutes) {
                    while (controller.playbackState != Player.STATE_ENDED) delay(100)
                }
                delay(5.seconds)
                assertEquals(expected = Player.STATE_ENDED, actual = controller.playbackState)
                assertEquals(expected = songsBySongwriter.keys.sorted(), actual = queuedTitles(controller).sorted())
            }
        }

    @Test
    fun shouldNotPlaySongsByASongwriterWhoseNameContainsTheGivenNameOnlyAsPartOfAWord() =
        runBlocking<Unit> {
            // Arrange
            val songwriter = "DJ Mini Test Songwriter ${UUID.randomUUID()}"
            insertSong(title = "Longer Name $songwriter", tags = mapOf("COMPOSER" to "${songwriter}B", "LYRICIST" to "${songwriter}B"))
            insertSong(title = "Prefixed Name $songwriter", tags = mapOf("COMPOSER" to "B$songwriter", "LYRICIST" to "B$songwriter"))
            val request = playSongwriterRequest(songwriter = songwriter)

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertIs<AppFunctionElementNotFoundException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    @Test
    fun shouldReturnTheSongThatStartsPlayingFirst() =
        runBlocking {
            // Arrange
            val songwriter = "DJ Mini Test Songwriter ${UUID.randomUUID()}"
            listOf("Opening", "Interlude", "Ending").forEach {
                insertSong(title = "$it $songwriter", tags = mapOf("COMPOSER" to songwriter))
            }
            val request = playSongwriterRequest(songwriter = songwriter)

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            withMediaController { controller ->
                awaitMediaItemCount(controller = controller, count = 1)
                assertEquals(expected = queuedTitles(controller).first(), actual = response.playedSong().title)
            }
        }

    @Test
    fun shouldPickTheFirstSongAtRandomFromTheSongsByTheSongwriter() =
        runBlocking {
            // Arrange
            val songwriter = "DJ Mini Test Songwriter ${UUID.randomUUID()}"
            listOf("A", "B", "C", "D").forEach { insertSong(title = "$it $songwriter", tags = mapOf("COMPOSER" to songwriter)) }
            val request = playSongwriterRequest(songwriter = songwriter)

            // Act
            val responses = List(10) { manager.executeAppFunction(request) }

            // Assert
            val firstTitles = responses.map { it.playedSong().title }
            assertTrue(actual = firstTitles.distinct().size > 1, message = "Every call played $firstTitles first.")
        }

    @Test
    fun shouldPlayOneOfTheThreeSongsByTheSongwriterThatSoundMostLikeTheFirstSongNext() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val songwriter = "DJ Mini Test Songwriter $id"
            val credits = mapOf("COMPOSER" to songwriter)
            val tones =
                listOf(440.0, 445.0, 450.0, 455.0).map { frequency ->
                    "Tone $frequency Hz $id".also { insertSong(title = it, tags = credits, samples = tone(frequency)) }
                }
            val noises =
                (0..3).map { seed ->
                    "Noise $seed $id".also { insertSong(title = it, tags = credits, samples = noise(seed)) }
                }
            val request = playSongwriterRequest(songwriter = songwriter)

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
    fun shouldNotPlaySongsThatTheSongwriterOnlyPerforms() =
        runBlocking<Unit> {
            // Arrange
            val songwriter = "DJ Mini Test Singer ${UUID.randomUUID()}"
            insertSong(title = "Performed $songwriter", tags = mapOf("ARTIST" to songwriter, "COMPOSER" to "DJ Mini Test Other Songwriter"))
            val request = playSongwriterRequest(songwriter = songwriter)

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertIs<AppFunctionElementNotFoundException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    @Test
    fun shouldFailWhenNoSongIsByTheSongwriter() =
        runBlocking<Unit> {
            // Arrange
            val request = playSongwriterRequest(songwriter = "DJ Mini Missing Songwriter ${UUID.randomUUID()}")

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertIs<AppFunctionElementNotFoundException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    @Test
    fun shouldFailWhenNoSongwriterIsGiven() =
        runBlocking<Unit> {
            // Arrange
            val request = playSongwriterRequest(songwriter = " ")

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertIs<AppFunctionInvalidArgumentException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    private suspend fun playSongwriterRequest(songwriter: String): ExecuteAppFunctionRequest {
        val playSongwriter = awaitPlaySongwriterRegistered()
        return ExecuteAppFunctionRequest(
            targetPackageName = context.packageName,
            functionIdentifier = playSongwriter.id,
            functionParameters =
                AppFunctionData
                    .Builder(playSongwriter.parameters, playSongwriter.components)
                    .setString("songwriter", songwriter)
                    .build(),
        )
    }

    private suspend fun awaitPlaySongwriterRegistered(): AppFunctionMetadata =
        withTimeout(1.minutes) {
            var playSongwriter = findPlaySongwriter()
            while (playSongwriter == null) {
                delay(1.seconds)
                playSongwriter = findPlaySongwriter()
            }
            playSongwriter
        }

    private suspend fun findPlaySongwriter(): AppFunctionMetadata? =
        manager
            .searchAppFunctions(AppFunctionSearchSpec(packageNames = setOf(context.packageName)))
            .singleOrNull { it.id.endsWith("#playSongwriter") }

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
        tags: Map<String, String>,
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
        resolver.openOutputStream(uri)!!.use { it.write(flac(samples = samples, tags = mapOf("TITLE" to title) + tags)) }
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

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val FLAC_BLOCK_SIZE = 4096
        const val SILENCE_BLOCKS = 4
        const val SOUND_BLOCKS = 40
    }
}
