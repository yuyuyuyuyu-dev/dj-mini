package dev.yuyuyuyuyu.djmini.spec.playback

import androidx.media3.session.MediaController
import dev.yuyuyuyuyu.djmini.spec.appfunctions.withMediaController
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes

val MediaController.currentTitle: String?
    get() = currentMediaItem?.mediaMetadata?.title?.toString()

suspend fun awaitPlaying(
    title: String,
    position: Duration = Duration.ZERO,
    timeout: Duration = 1.minutes,
) = awaitPlayback(timeout = timeout) { it.isPlaying && it.currentTitle == title && it.currentPosition.milliseconds >= position }

suspend fun awaitPlayback(
    timeout: Duration = 1.minutes,
    condition: (MediaController) -> Boolean,
) = withMediaController { controller ->
    withTimeout(timeout) {
        while (!condition(controller)) delay(100.milliseconds)
    }
}
