package dev.yuyuyuyuyu.djmini.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.ForwardingSimpleBasePlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
internal class SkippableWhileSearchingPlayer(
    player: Player,
    private val similarSongQueue: SimilarSongQueue,
    scope: CoroutineScope,
) : ForwardingSimpleBasePlayer(player) {
    init {
        scope.launch { similarSongQueue.isSearching.collect { invalidateState() } }
    }

    override fun getState(): State {
        val state = super.getState()
        if (!similarSongQueue.isSearching.value) return state
        val availableCommands =
            state.availableCommands
                .buildUpon()
                .add(Player.COMMAND_SEEK_TO_NEXT)
                .build()
        return state.buildUpon().setAvailableCommands(availableCommands).build()
    }

    override fun handleSeek(
        mediaItemIndex: Int,
        positionMs: Long,
        seekCommand: Int,
    ): ListenableFuture<*> {
        val hasNoSongToSkipTo = seekCommand == Player.COMMAND_SEEK_TO_NEXT && mediaItemIndex == C.INDEX_UNSET
        if (hasNoSongToSkipTo && similarSongQueue.isSearching.value) {
            similarSongQueue.skipOnceFound()
            return Futures.immediateVoidFuture()
        }
        similarSongQueue.cancelSkip()
        return super.handleSeek(mediaItemIndex, positionMs, seekCommand)
    }
}
