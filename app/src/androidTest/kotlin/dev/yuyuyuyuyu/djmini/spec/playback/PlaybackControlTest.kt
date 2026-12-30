package dev.yuyuyuyuyu.djmini.spec.playback

import android.Manifest
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import dev.yuyuyuyuyu.djmini.spec.appfunctions.withMediaController
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class PlaybackControlTest {
    @get:Rule(order = 0)
    val grantPermissionRule: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO)

    @get:Rule(order = 1)
    val music = SilentMusic()

    private val id = UUID.randomUUID()
    private val album = "DJ Mini Test Album $id"
    private val songTitles = listOf("Opening $id", "Interlude $id", "Ending $id")

    @Test
    fun shouldPlayTheNextSongWhenAskedToSkip() =
        runBlocking {
            // Arrange
            music.addAlbum(title = album, songTitles = songTitles)
            askForAlbum(title = album)
            awaitPlaying(title = songTitles[0])
            val controls = assistantControls()

            // Act
            controls.skipToNext()

            // Assert
            assertStartsPlaying(title = songTitles[1], within = 10.seconds)
        }

    @Test
    fun shouldPlayThePreviousSongWhenAskedToGoBack() =
        runBlocking {
            // Arrange
            music.addAlbum(title = album, songTitles = songTitles)
            askForAlbum(title = album)
            awaitPlaying(title = songTitles[0])
            val controls = assistantControls()
            controls.skipToNext()
            awaitPlaying(title = songTitles[1])

            // Act
            controls.skipToPrevious()

            // Assert
            assertStartsPlaying(title = songTitles[0], within = 10.seconds)
        }

    @Test
    fun shouldPauseWhenAskedToAndResumeFromWhereItStoppedWhenAskedTo() =
        runBlocking {
            // Arrange
            music.addAlbum(title = album, songTitles = songTitles)
            askForAlbum(title = album)
            awaitPlaying(title = songTitles[0], position = 5.seconds)
            val controls = assistantControls()

            // Act
            controls.pause()

            // Assert
            assertPauses(within = 10.seconds)
            val pausedAt = withMediaController { it.currentPosition }
            delay(3.seconds)
            withMediaController { controller ->
                assertFalse(actual = controller.isPlaying)
                assertEquals(expected = pausedAt, actual = controller.currentPosition)
            }

            // Act
            controls.play()

            // Assert
            assertStartsPlaying(title = songTitles[0], within = 10.seconds)
            val resumedAt = withMediaController { it.currentPosition }
            assertTrue(actual = resumedAt in pausedAt..pausedAt + 3.seconds.inWholeMilliseconds)
        }
}
