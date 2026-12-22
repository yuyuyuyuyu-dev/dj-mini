package dev.yuyuyuyuyu.djmini.spec.appfunctions

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.appfunctions.AppFunctionData
import androidx.appfunctions.AppFunctionManager
import androidx.appfunctions.AppFunctionSearchSpec
import androidx.appfunctions.ExecuteAppFunctionRequest
import androidx.appfunctions.ExecuteAppFunctionResponse
import androidx.appfunctions.metadata.AppFunctionMetadata
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.media3.common.Player
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import dev.yuyuyuyuyu.djmini.MainActivity
import dev.yuyuyuyuyu.djmini.R
import dev.yuyuyuyuyu.djmini.appfunctions.PlayedSong
import dev.yuyuyuyuyu.djmini.music.ExcludedTitlePatterns
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import kotlin.math.PI
import kotlin.math.sin
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class PlaySongTest {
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
    fun shouldPlayTheSongThatIsAskedForFirstAndThenSimilarSongsUntilNoneAreLeft() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val askedFor = "Tone 440 Hz $id"
            val others = listOf("Tone 445 Hz $id", "Tone 450 Hz $id")
            insertSong(title = askedFor, frequency = 440.0)
            insertSong(title = others[0], frequency = 445.0)
            insertSong(title = others[1], frequency = 450.0)
            val manager = AppFunctionManager.getInstance(context)!!
            val request = playSongRequest(playSong = awaitPlaySongRegistered(manager), title = askedFor)

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertEquals(expected = askedFor, actual = response.playedSong().title)
            withMediaController { controller ->
                withTimeout(5.minutes) {
                    while (controller.mediaItemCount < 1 + others.size || controller.playbackState != Player.STATE_ENDED) delay(100)
                }
                delay(5.seconds)
                val playedTitles = List(controller.mediaItemCount) { controller.getMediaItemAt(it).mediaMetadata.title.toString() }
                assertEquals(expected = askedFor, actual = playedTitles.first())
                assertEquals(expected = others.sorted(), actual = playedTitles.drop(1).sorted())
                assertEquals(expected = Player.STATE_ENDED, actual = controller.playbackState)
            }
        }

    @Test
    fun shouldSkipSongsWhoseTitlesContainTheTextSetToSkipAfterTheSongThatIsAskedFor() =
        runBlocking {
            // Arrange
            val id = UUID.randomUUID()
            val askedFor = "Tone 440 Hz $id"
            val unskipped = listOf("Tone 445 Hz $id", "Tone 450 Hz $id")
            insertSong(title = askedFor, frequency = 440.0)
            insertSong(title = unskipped[0], frequency = 445.0)
            insertSong(title = unskipped[1], frequency = 450.0)
            insertSong(title = "Tone 442 Hz (TV Size) $id", frequency = 442.0)
            insertSong(title = "Tone 447 Hz (TV Size) $id", frequency = 447.0)
            skipTitlesContaining("TV Size")
            val manager = AppFunctionManager.getInstance(context)!!
            val request = playSongRequest(playSong = awaitPlaySongRegistered(manager), title = askedFor)

            // Act
            val response = manager.executeAppFunction(request)

            // Assert
            assertEquals(expected = askedFor, actual = response.playedSong().title)
            withMediaController { controller ->
                withTimeout(5.minutes) {
                    while (controller.mediaItemCount < 1 + unskipped.size || controller.playbackState != Player.STATE_ENDED) delay(100)
                }
                delay(5.seconds)
                val playedTitles = List(controller.mediaItemCount) { controller.getMediaItemAt(it).mediaMetadata.title.toString() }
                assertEquals(expected = askedFor, actual = playedTitles.first())
                assertEquals(expected = unskipped.sorted(), actual = playedTitles.drop(1).sorted())
                assertEquals(expected = Player.STATE_ENDED, actual = controller.playbackState)
            }
        }

    private fun skipTitlesContaining(text: String) {
        val label = context.getString(R.string.excluded_title_pattern_label)
        composeTestRule.waitUntilAtLeastOneExists(hasText(label) and hasSetTextAction(), timeoutMillis = 1.minutes.inWholeMilliseconds)
        composeTestRule.onNodeWithText(label).performScrollTo().performTextInput(text)
        composeTestRule.onNodeWithText(context.getString(R.string.excluded_title_pattern_add)).performScrollTo().performClick()
        composeTestRule.waitUntilAtLeastOneExists(
            hasContentDescription(context.getString(R.string.excluded_title_pattern_remove_description, text)),
            timeoutMillis = 5.seconds.inWholeMilliseconds,
        )
    }

    private fun playSongRequest(
        playSong: AppFunctionMetadata,
        title: String,
    ): ExecuteAppFunctionRequest =
        ExecuteAppFunctionRequest(
            targetPackageName = context.packageName,
            functionIdentifier = playSong.id,
            functionParameters =
                AppFunctionData
                    .Builder(playSong.parameters, playSong.components)
                    .setString("title", title)
                    .build(),
        )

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

    private fun insertSong(
        title: String,
        frequency: Double,
    ) {
        val resolver = context.contentResolver
        val values =
            ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, "$title.wav")
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/x-wav")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/DJ Mini Test")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        val uri = resolver.insert(MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values)!!
        insertedSongs += uri
        resolver.openOutputStream(uri)!!.use { it.write(toneWav(frequency = frequency, seconds = 3)) }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }, null, null)
    }

    private fun toneWav(
        frequency: Double,
        seconds: Int,
    ): ByteArray {
        val sampleRate = 16_000
        val samples =
            ByteBuffer
                .allocate(sampleRate * seconds * Short.SIZE_BYTES)
                .order(ByteOrder.LITTLE_ENDIAN)
                .apply {
                    repeat(sampleRate * seconds) {
                        putShort((sin(2 * PI * frequency * it / sampleRate) * Short.MAX_VALUE / 2).toInt().toShort())
                    }
                }
                .array()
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
                .putInt(sampleRate * Short.SIZE_BYTES)
                .putShort(Short.SIZE_BYTES.toShort())
                .putShort(Short.SIZE_BITS.toShort())
                .put("data".toByteArray())
                .putInt(samples.size)
                .array()
        return header + samples
    }
}
