package dev.yuyuyuyuyu.djmini.nonspec.playback

import android.Manifest
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import dev.yuyuyuyuyu.djmini.spec.appfunctions.withMediaController
import dev.yuyuyuyuyu.djmini.spec.playback.SilentMusic
import dev.yuyuyuyuyu.djmini.spec.playback.askForAlbum
import dev.yuyuyuyuyu.djmini.spec.playback.askForSong
import dev.yuyuyuyuyu.djmini.spec.playback.assertPlayback
import dev.yuyuyuyuyu.djmini.spec.playback.assertStartsPlaying
import dev.yuyuyuyuyu.djmini.spec.playback.assistantControls
import dev.yuyuyuyuyu.djmini.spec.playback.awaitPlayback
import dev.yuyuyuyuyu.djmini.spec.playback.awaitPlaying
import dev.yuyuyuyuyu.djmini.spec.playback.currentTitle
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class PlaybackControlTest {
    @get:Rule(order = 0)
    val grantPermissionRule: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO)

    @get:Rule(order = 1)
    val music = SilentMusic()

    private val id = UUID.randomUUID()
    private val album = "DJ Mini Test Album $id"
    private val songTitles = listOf("Opening $id", "Ending $id")

    @Test
    fun shouldSkipToASimilarSongAfterTheSongThatIsAskedFor() =
        runBlocking {
            // Arrange
            songTitles.forEach { music.addSong(title = it) }
            askForSong(title = songTitles[0])
            awaitPlayback { it.isPlaying && it.hasNextMediaItem() }
            val nextTitle = withMediaController { it.getMediaItemAt(it.nextMediaItemIndex).mediaMetadata.title.toString() }
            val controls = assistantControls()

            // Act
            controls.skipToNext()

            // Assert
            assertStartsPlaying(title = nextTitle, within = 10.seconds)
        }

    @Test
    fun shouldSkipAsSoonAsASimilarSongIsFoundWhenAskedToSkipBeforeThat() =
        runBlocking {
            // Arrange
            val askedFor = addSongsThatTakeTimeToCompare()
            askForSong(title = askedFor)
            val controls = assistantControls()
            assertFalse(actual = withMediaController { it.hasNextMediaItem() })

            // Act
            controls.skipToNext()

            // Assert
            assertFindsSimilarSong(within = 1.minutes)
            assertStartsPlayingSimilarSong(within = 5.seconds)
        }

    @Test
    fun shouldNotSkipOnceASimilarSongIsFoundWhenAskedToGoBackAfterAskingToSkip() =
        runBlocking {
            // Arrange
            val askedFor = addSongsThatTakeTimeToCompare()
            askForSong(title = askedFor)
            val controls = assistantControls()
            controls.skipToNext()

            // Act
            controls.skipToPrevious()

            // Assert
            assertFalse(actual = withMediaController { it.hasNextMediaItem() })
            assertFindsSimilarSong(within = 1.minutes)
            delay(2.seconds)
            assertEquals(expected = askedFor, actual = withMediaController { it.currentTitle })
        }

    @Test
    fun shouldKeepPlayingTheLastSongWhenAskedToSkipIt() =
        runBlocking {
            // Arrange
            music.addAlbum(title = album, songTitles = songTitles)
            askForAlbum(title = album)
            awaitPlaying(title = songTitles[0])
            val controls = assistantControls()
            controls.skipToNext()
            awaitPlaying(title = songTitles[1], position = 1.seconds)

            // Act
            controls.skipToNext()

            // Assert
            delay(3.seconds)
            withMediaController { controller ->
                assertTrue(actual = controller.isPlaying)
                assertEquals(expected = songTitles[1], actual = controller.currentTitle)
                assertTrue(actual = controller.currentPosition >= 3.seconds.inWholeMilliseconds)
            }
        }

    @Test
    fun shouldGoBackFromASimilarSongToTheSongThatIsAskedFor() =
        runBlocking {
            // Arrange
            songTitles.forEach { music.addSong(title = it) }
            askForSong(title = songTitles[0])
            awaitPlayback { it.isPlaying && it.hasNextMediaItem() }
            val controls = assistantControls()
            controls.skipToNext()
            awaitPlayback { it.isPlaying && it.currentMediaItemIndex == 1 }

            // Act
            controls.skipToPrevious()

            // Assert
            assertStartsPlaying(title = songTitles[0], within = 10.seconds)
        }

    @Test
    fun shouldStartTheSongOverWhenAskedToGoBackInTheMiddleOfIt() =
        runBlocking {
            // Arrange
            music.addAlbum(title = album, songTitles = songTitles)
            askForAlbum(title = album)
            awaitPlaying(title = songTitles[0])
            val controls = assistantControls()
            controls.skipToNext()
            awaitPlaying(title = songTitles[1], position = 6.seconds)

            // Act
            controls.skipToPrevious()

            // Assert
            assertStartsOver(title = songTitles[1], within = 10.seconds)
        }

    @Test
    fun shouldStartTheFirstSongOverWhenAskedToGoBackFromIt() =
        runBlocking {
            // Arrange
            music.addAlbum(title = album, songTitles = songTitles)
            askForAlbum(title = album)
            awaitPlaying(title = songTitles[0], position = 6.seconds)
            val controls = assistantControls()

            // Act
            controls.skipToPrevious()

            // Assert
            assertStartsOver(title = songTitles[0], within = 10.seconds)
        }

    @Test
    fun shouldStayPausedWhenAskedToPauseAgain() =
        runBlocking {
            // Arrange
            music.addAlbum(title = album, songTitles = songTitles)
            askForAlbum(title = album)
            awaitPlaying(title = songTitles[0], position = 1.seconds)
            val controls = assistantControls()
            controls.pause()
            awaitPlayback { !it.isPlaying }
            val pausedAt = withMediaController { it.currentPosition }

            // Act
            controls.pause()

            // Assert
            delay(3.seconds)
            withMediaController { controller ->
                assertFalse(actual = controller.isPlaying)
                assertEquals(expected = pausedAt, actual = controller.currentPosition)
            }
        }

    @Test
    fun shouldKeepPlayingFromWhereItIsWhenAskedToResumeWhilePlaying() =
        runBlocking {
            // Arrange
            music.addAlbum(title = album, songTitles = songTitles)
            askForAlbum(title = album)
            awaitPlaying(title = songTitles[0], position = 5.seconds)
            val controls = assistantControls()

            // Act
            controls.play()

            // Assert
            delay(3.seconds)
            withMediaController { controller ->
                assertTrue(actual = controller.isPlaying)
                assertEquals(expected = songTitles[0], actual = controller.currentTitle)
                assertTrue(actual = controller.currentPosition >= 7.seconds.inWholeMilliseconds)
            }
        }

    private fun addSongsThatTakeTimeToCompare(): String {
        val titles = List(5) { "Song $it $id" }
        titles.forEach { music.addSong(title = it) }
        return titles.first()
    }

    private suspend fun assertFindsSimilarSong(within: Duration) =
        assertPlayback(
            expected = "a similar song to be queued",
            within = within,
            condition = { it.mediaItemCount > 1 },
        )

    private suspend fun assertStartsPlayingSimilarSong(within: Duration) =
        assertPlayback(
            expected = "the similar song to be playing",
            within = within,
            condition = { it.isPlaying && it.currentMediaItemIndex == 1 },
        )

    private suspend fun assertStartsOver(
        title: String,
        within: Duration,
    ) = assertPlayback(
        expected = "\"$title\" to be playing from its start",
        within = within,
        condition = { it.isPlaying && it.currentTitle == title && it.currentPosition < 3.seconds.inWholeMilliseconds },
    )
}
