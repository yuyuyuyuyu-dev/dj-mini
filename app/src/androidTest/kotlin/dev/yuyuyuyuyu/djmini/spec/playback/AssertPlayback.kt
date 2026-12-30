package dev.yuyuyuyuyu.djmini.spec.playback

import androidx.media3.session.MediaController
import dev.yuyuyuyuyu.djmini.spec.appfunctions.withMediaController
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.fail
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

suspend fun assertStartsPlaying(
    title: String,
    within: Duration,
) = assertPlayback(
    expected = "\"$title\" to be playing",
    within = within,
    condition = { it.isPlaying && it.currentTitle == title },
)

suspend fun assertPauses(within: Duration) =
    assertPlayback(
        expected = "playback to be paused",
        within = within,
        condition = { !it.isPlaying },
    )

suspend fun assertPlayback(
    expected: String,
    within: Duration,
    condition: (MediaController) -> Boolean,
) = withMediaController { controller ->
    withTimeoutOrNull(within) {
        while (!condition(controller)) delay(100.milliseconds)
    } ?: fail(message = "Expected $expected within $within, but was ${controller.describePlayback()}")
}

private fun MediaController.describePlayback(): String =
    (if (isPlaying) "playing" else "not playing") +
        " \"$currentTitle\" at ${currentPosition.milliseconds}, song ${currentMediaItemIndex + 1} of $mediaItemCount"
