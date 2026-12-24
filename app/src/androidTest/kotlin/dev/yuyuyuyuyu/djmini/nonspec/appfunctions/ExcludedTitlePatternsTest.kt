package dev.yuyuyuyuyu.djmini.nonspec.appfunctions

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.view.WindowInsets
import androidx.appfunctions.AppFunctionData
import androidx.appfunctions.AppFunctionElementNotFoundException
import androidx.appfunctions.AppFunctionManager
import androidx.appfunctions.AppFunctionSearchSpec
import androidx.appfunctions.ExecuteAppFunctionRequest
import androidx.appfunctions.ExecuteAppFunctionResponse
import androidx.appfunctions.metadata.AppFunctionMetadata
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import dev.yuyuyuyuyu.djmini.MainActivity
import dev.yuyuyuyuyu.djmini.R
import dev.yuyuyuyuyu.djmini.appfunctions.PlayedSong
import dev.yuyuyuyuyu.djmini.music.ExcludedTitlePatterns
import dev.yuyuyuyuyu.djmini.spec.appfunctions.withMediaController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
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
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class ExcludedTitlePatternsTest {
    @get:Rule(order = 0)
    val grantPermissionRule: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO)

    @get:Rule(order = 1)
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val insertedSongs = mutableListOf<Uri>()

    @After
    fun tearDown() =
        runBlocking {
            withMediaController { it.stop() }
            insertedSongs.forEach { context.contentResolver.delete(it, null, null) }
            val excludedTitlePatterns = ExcludedTitlePatterns(context)
            excludedTitlePatterns.all.first().forEach { excludedTitlePatterns.remove(it) }
        }

    @Test
    fun shouldNotPickASongWhoseTitleContainsTheExcludedTextAsTheNextSong() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val first = "Tone 440 Hz $id"
            insertTaggedSong(title = "Noise $id", samples = noise(seed = 0))
            insertTaggedSong(title = first, samples = tone(440.0))
            listOf(445.0, 450.0, 455.0).forEach { insertTaggedSong(title = "Tone $it Hz (TV Size) $id", samples = tone(it)) }
            val unexcluded =
                listOf(460.0, 465.0, 470.0).map { frequency ->
                    "Tone $frequency Hz $id".also { insertTaggedSong(title = it, samples = tone(frequency)) }
                }
            excludeTitlesContaining("tv size")

            // Act
            executeAppFunction("playSong", "title" to first)

            // Assert
            val nextTitle =
                withMediaController { controller ->
                    awaitMediaItemCount(controller, 2)
                    controller
                        .getMediaItemAt(1)
                        .mediaMetadata
                        .title
                        .toString()
                }
            assertContains(iterable = unexcluded, element = nextTitle)
        }

    @Test
    fun shouldStillPlayTheSongAskedForByTitleWhenItsTitleContainsTheExcludedText() =
        runBlocking {
            // Arrange
            val title = "Opening (TV Size) ${UUID.randomUUID()}"
            insertTaggedSong(title = title)
            excludeTitlesContaining("TV Size")

            // Act
            val response = executeAppFunction("playSong", "title" to title)

            // Assert
            assertEquals(expected = title, actual = response.playedSong().title)
        }

    @Test
    fun shouldSkipSongsWhoseTitlesContainTheExcludedTextInAnyLetterCaseAfterTheSongAskedFor() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val askedFor = "Tone 440 Hz $id"
            val unexcluded = "Tone 445 Hz $id"
            insertTaggedSong(title = askedFor, samples = tone(440.0))
            insertTaggedSong(title = unexcluded, samples = tone(445.0))
            insertTaggedSong(title = "Tone 442 Hz (tv size) $id", samples = tone(442.0))
            insertTaggedSong(title = "Tone 447 Hz (TV SIZE) $id", samples = tone(447.0))
            excludeTitlesContaining("TV Size")

            // Act
            executeAppFunction("playSong", "title" to askedFor)

            // Assert
            assertEquals(expected = listOf(askedFor, unexcluded), actual = playedTitlesAfterPlaybackEnds(atLeast = 2))
        }

    @Test
    fun shouldSkipSongsWhoseTitlesContainAnyOfTheExcludedTextsAfterTheSongAskedFor() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val askedFor = "Tone 440 Hz $id"
            val unexcluded = "Tone 445 Hz $id"
            insertTaggedSong(title = askedFor, samples = tone(440.0))
            insertTaggedSong(title = unexcluded, samples = tone(445.0))
            insertTaggedSong(title = "Tone 442 Hz (TV Size) $id", samples = tone(442.0))
            insertTaggedSong(title = "Tone 447 Hz (Instrumental) $id", samples = tone(447.0))
            excludeTitlesContaining("TV Size")
            excludeTitlesContaining("Instrumental")

            // Act
            executeAppFunction("playSong", "title" to askedFor)

            // Assert
            assertEquals(expected = listOf(askedFor, unexcluded), actual = playedTitlesAfterPlaybackEnds(atLeast = 2))
        }

    @Test
    fun shouldStillSkipSongsWithExcludedTitlesAfterTheSongAskedForWhenItsOwnTitleContainsTheExcludedText() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val askedFor = "Tone 440 Hz (TV Size) $id"
            val unexcluded = "Tone 445 Hz $id"
            insertTaggedSong(title = askedFor, samples = tone(440.0))
            insertTaggedSong(title = unexcluded, samples = tone(445.0))
            insertTaggedSong(title = "Tone 442 Hz (TV Size) $id", samples = tone(442.0))
            excludeTitlesContaining("TV Size")

            // Act
            executeAppFunction("playSong", "title" to askedFor)

            // Assert
            assertEquals(expected = listOf(askedFor, unexcluded), actual = playedTitlesAfterPlaybackEnds(atLeast = 2))
        }

    @Test
    fun shouldStopAfterTheSongAskedForWhenTheTitleOfEveryOtherSongContainsTheExcludedText() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val askedFor = "Tone 440 Hz $id"
            insertTaggedSong(title = askedFor, samples = tone(440.0))
            insertTaggedSong(title = "Tone 442 Hz (TV Size) $id", samples = tone(442.0))
            insertTaggedSong(title = "Tone 445 Hz (TV Size) $id", samples = tone(445.0))
            excludeTitlesContaining("TV Size")

            // Act
            executeAppFunction("playSong", "title" to askedFor)

            // Assert
            assertEquals(expected = listOf(askedFor), actual = playedTitlesAfterPlaybackEnds(atLeast = 1))
        }

    @Test
    fun shouldPlayASongAfterTheSongAskedForAgainAfterTheTextInItsTitleIsNoLongerExcluded() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val askedFor = "Tone 440 Hz $id"
            val noLongerExcluded = "Tone 445 Hz (TV Size) $id"
            insertTaggedSong(title = askedFor, samples = tone(440.0))
            insertTaggedSong(title = noLongerExcluded, samples = tone(445.0))
            excludeTitlesContaining("TV Size")
            stopExcludingTitlesContaining("TV Size")

            // Act
            executeAppFunction("playSong", "title" to askedFor)

            // Assert
            assertEquals(expected = listOf(askedFor, noLongerExcluded), actual = playedTitlesAfterPlaybackEnds(atLeast = 2))
        }

    @Test
    fun shouldPlayEverySongByTheArtistExceptThoseWhoseTitlesContainTheExcludedTextAndThenStop() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val artist = "DJ Mini Test Artist $id"
            val unexcluded = setOf("Opening $id", "Ending $id")
            unexcluded.forEach { insertTaggedSong(title = it, tags = mapOf("ARTIST" to artist)) }
            insertTaggedSong(title = "Opening (TV Size) $id", tags = mapOf("ARTIST" to artist))
            insertTaggedSong(title = "Ending (tv size) $id", tags = mapOf("ARTIST" to artist))
            excludeTitlesContaining("TV Size")

            // Act
            val response = executeAppFunction("playArtist", "artist" to artist)

            // Assert
            assertContains(iterable = unexcluded, element = response.playedSong().title)
            withMediaController { controller ->
                awaitMediaItemCount(controller, unexcluded.size)
                withTimeout(1.minutes) {
                    while (controller.playbackState != Player.STATE_ENDED) delay(100)
                }
                delay(5.seconds)
                assertEquals(
                    expected = unexcluded.sorted(),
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

    @Test
    fun shouldPlayEverySongOfTheAlbumEvenWhenTheirTitlesContainTheExcludedText() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val album = "DJ Mini Test Album $id"
            val trackOrder = listOf("Opening (TV Size) $id", "Interlude $id", "Ending (tv size) $id")
            trackOrder.forEachIndexed { index, title ->
                insertTaggedSong(title = title, tags = mapOf("ALBUM" to album, "TRACKNUMBER" to "${index + 1}"))
            }
            excludeTitlesContaining("TV Size")

            // Act
            executeAppFunction("playAlbum", "album" to album)

            // Assert
            withMediaController { controller ->
                awaitMediaItemCount(controller, trackOrder.size)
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
    fun shouldPlayEverySongByTheSongwriterExceptThoseWhoseTitlesContainTheExcludedTextAndThenStop() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val songwriter = "DJ Mini Test Songwriter $id"
            val unexcluded = setOf("Opening $id", "Ending $id")
            unexcluded.forEach { insertTaggedSong(title = it, tags = mapOf("COMPOSER" to songwriter)) }
            insertTaggedSong(title = "Opening (TV Size) $id", tags = mapOf("COMPOSER" to songwriter))
            insertTaggedSong(title = "Ending (tv size) $id", tags = mapOf("LYRICIST" to songwriter))
            excludeTitlesContaining("TV Size")

            // Act
            val response = executeAppFunction("playSongwriter", "songwriter" to songwriter)

            // Assert
            assertContains(iterable = unexcluded, element = response.playedSong().title)
            withMediaController { controller ->
                awaitMediaItemCount(controller, unexcluded.size)
                withTimeout(1.minutes) {
                    while (controller.playbackState != Player.STATE_ENDED) delay(100)
                }
                delay(5.seconds)
                assertEquals(
                    expected = unexcluded.sorted(),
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

    @Test
    fun shouldFailWhenTheTitleOfEverySongByTheSongwriterContainsTheExcludedText() =
        runBlocking<Unit> {
            // Arrange
            val id = UUID.randomUUID()
            val songwriter = "DJ Mini Test Songwriter $id"
            insertTaggedSong(title = "Opening (TV Size) $id", tags = mapOf("COMPOSER" to songwriter))
            excludeTitlesContaining("TV Size")

            // Act
            val response = executeAppFunction("playSongwriter", "songwriter" to songwriter)

            // Assert
            assertIs<AppFunctionElementNotFoundException>(value = (response as ExecuteAppFunctionResponse.Error).error)
        }

    @Test
    fun shouldPlayASongAgainAfterTheTextInItsTitleIsNoLongerExcluded() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val artist = "DJ Mini Test Artist $id"
            val title = "Opening (TV Size) $id"
            insertTaggedSong(title = title, tags = mapOf("ARTIST" to artist))
            excludeTitlesContaining("TV Size")

            // Act
            stopExcludingTitlesContaining("TV Size")

            // Assert
            val response = executeAppFunction("playArtist", "artist" to artist)
            assertEquals(expected = title, actual = response.playedSong().title)
        }

    private fun excludeTitlesContaining(text: String) {
        val label = context.getString(R.string.excluded_title_pattern_label)
        composeTestRule.waitUntilAtLeastOneExists(hasText(label) and hasSetTextAction(), timeoutMillis = 1.minutes.inWholeMilliseconds)
        composeTestRule.onNodeWithText(label).performScrollTo().performTextInput(text)
        val addButton = composeTestRule.onNodeWithText(context.getString(R.string.excluded_title_pattern_add))
        waitUntilAboveTheKeyboard(addButton)
        addButton.performClick()
        composeTestRule.waitUntilAtLeastOneExists(hasContentDescription(removeDescription(text)))
    }

    private fun waitUntilAboveTheKeyboard(node: SemanticsNodeInteraction) =
        composeTestRule.waitUntil(timeoutMillis = 10.seconds.inWholeMilliseconds) {
            val window = composeTestRule.activity.window.decorView
            val insets = window.rootWindowInsets
            val keyboardTop = window.height - insets.getInsets(WindowInsets.Type.ime()).bottom
            insets.isVisible(WindowInsets.Type.ime()) && node.fetchSemanticsNode().boundsInWindow.bottom <= keyboardTop
        }

    private fun stopExcludingTitlesContaining(text: String) {
        composeTestRule.onNodeWithContentDescription(removeDescription(text)).performScrollTo().performClick()
        composeTestRule.waitUntilDoesNotExist(hasContentDescription(removeDescription(text)))
    }

    private fun removeDescription(text: String): String = context.getString(R.string.excluded_title_pattern_remove_description, text)

    private fun ExecuteAppFunctionResponse.playedSong(): PlayedSong =
        (this as ExecuteAppFunctionResponse.Success)
            .returnValue
            .getAppFunctionData(ExecuteAppFunctionResponse.Success.PROPERTY_RETURN_VALUE)!!
            .deserialize(PlayedSong::class.java)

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

    private suspend fun awaitMediaItemCount(
        controller: MediaController,
        count: Int,
    ) {
        withTimeout(5.minutes) {
            while (controller.mediaItemCount < count) delay(100)
        }
    }

    private suspend fun playedTitlesAfterPlaybackEnds(atLeast: Int): List<String> =
        withMediaController { controller ->
            withTimeout(5.minutes) {
                while (controller.mediaItemCount < atLeast || controller.playbackState != Player.STATE_ENDED) delay(100)
            }
            delay(5.seconds)
            List(controller.mediaItemCount) {
                controller
                    .getMediaItemAt(it)
                    .mediaMetadata
                    .title
                    .toString()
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
                put(MediaStore.Audio.Media.DISPLAY_NAME, "$title.flac")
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

    private companion object {
        const val SAMPLE_RATE = 16_000
        const val FLAC_BLOCK_SIZE = 4096
        const val SILENCE_BLOCKS = 4
        const val SOUND_BLOCKS = 40
    }
}
