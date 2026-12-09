package app.noctorium.android

import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import app.noctorium.playback.PlaybackState
import app.noctorium.playback.PlaybackStatus
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Outside the class: the state is first asked for while it is being built, before its own fields are set. */
private val OWN_COMMANDS = Player.Commands.Builder().addAll(
    Player.COMMAND_PLAY_PAUSE,
    Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
    Player.COMMAND_STOP,
    Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
    Player.COMMAND_GET_METADATA,
    Player.COMMAND_GET_TIMELINE,
).build()

/**
 * Noctorium's own player as the media session sees it, while it is the one playing: the lock screen, the notification,
 * Bluetooth and headset buttons and Android Auto read its state from here and send their presses back. Next and previous
 * are [QueueAwarePlayer]'s, around this, as they are around ExoPlayer.
 */
@OptIn(UnstableApi::class)
class OwnSessionPlayer(
    private val playback: StateFlow<PlaybackState>,
    private val onPlay: () -> Unit,
    private val onPause: () -> Unit,
    private val onSeek: (Long) -> Unit,
    private val onStop: () -> Unit,
    scope: CoroutineScope,
) : SimpleBasePlayer(Looper.getMainLooper()) {

    init {
        scope.launch { playback.collect { invalidateState() } }
    }

    override fun getState(): State = stateFor(playback.value)

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady) onPlay() else onPause()
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        onSeek(positionMs.coerceAtLeast(0))
        return Futures.immediateVoidFuture()
    }

    override fun handleStop(): ListenableFuture<*> {
        onStop()
        return Futures.immediateVoidFuture()
    }

    /** The app's playback as Media3 states it. */
    private fun stateFor(now: PlaybackState): State {
            val track = now.track
            val playing = now.status == PlaybackStatus.PLAYING || now.status == PlaybackStatus.RESOLVING
            val builder = State.Builder()
                .setAvailableCommands(OWN_COMMANDS)
                .setPlayWhenReady(playing, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                .setPlaybackState(
                    when {
                        track == null -> Player.STATE_IDLE
                        now.status == PlaybackStatus.RESOLVING -> Player.STATE_BUFFERING
                        now.status == PlaybackStatus.PLAYING || now.status == PlaybackStatus.PAUSED -> Player.STATE_READY
                        now.status == PlaybackStatus.IDLE -> Player.STATE_ENDED
                        else -> Player.STATE_IDLE
                    },
                )
                .setContentPositionMs(
                    if (now.status == PlaybackStatus.PLAYING) PositionSupplier.getExtrapolating(now.positionMs, 1f) else PositionSupplier.getConstant(now.positionMs),
                )
            if (track != null) {
                val item = MediaItem.Builder()
                    .setMediaId(track.queueKey)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(track.title)
                            .setArtist(track.artistLine.takeIf(String::isNotBlank) ?: track.provider.displayName)
                            .setAlbumTitle(track.album?.title)
                            // Not an http picture, as for ExoPlayer: Android refuses to fetch one for the notification.
                            .setArtworkUri(track.artworkUrl?.takeUnless { it.startsWith("http://", ignoreCase = true) }?.let(android.net.Uri::parse))
                            .setIsBrowsable(false)
                            .setIsPlayable(true)
                            .build(),
                    )
                    .build()
                val duration = now.durationMs.takeIf { it > 0 } ?: track.durationMs?.takeIf { it > 0 }
                builder.setPlaylist(listOf(MediaItemData.Builder(track.queueKey).setMediaItem(item).setDurationUs(duration?.times(1000) ?: androidx.media3.common.C.TIME_UNSET).build()))
            }
            return builder.build()
    }
}
