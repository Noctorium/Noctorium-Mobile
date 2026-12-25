package app.noctorium.android.ui

import app.noctorium.language.t
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.core.AppState
import app.noctorium.core.Destination
import app.noctorium.domain.Track
import app.noctorium.playback.PlaybackState
import app.noctorium.playback.PlaybackStatus
import app.noctorium.playback.QueueState
import app.noctorium.playback.RepeatMode
import app.noctorium.settings.AutoplaySource
import app.noctorium.settings.ThemeSkin

/**
 * The queue: what is playing, what follows it, and what autoplay has lined up after that.
 *
 * Autoplay's songs are shown under the queue rather than in it, and quieter, because nobody chose them.
 * Each can be played now, kept in the queue, or left out, and the queue the listener built stays as they
 * built it. Whatever autoplay is doing -- off, waiting for the end, or handing over to Spotify -- is said in
 * the same place, so the end of the queue is never a surprise.
 *
 * [overNowPlaying] when it is opened over the song from Now playing's queue button, which closes it again from a
 * button of its own; as the Queue tab it is left by the tabs, and needs none.
 *
 * While this phone is another device's remote control it is that device's queue, as far as that device has said:
 * a song tapped plays there, and one taken out goes from there. What only this phone's own queue can do -- saving
 * it, clearing it, autoplay's songs -- is left off until the music is back.
 */
@Composable
internal fun QueueScreen(
    state: AppState,
    overNowPlaying: Boolean = false,
    /** In the swipe-up sheet, which has its own way down: the handle, and a pull down at the first song. */
    sheet: Boolean = false,
    close: () -> Unit = { state.navigate(Destination.HOME) },
) {
    val queue = state.playerQueue()
    val remote = state.connectNow().target
    val settings by state.settings.collectAsStateWithLifecycle()
    var naming by remember { mutableStateOf(false) }
    // What saving the queue came to, in the library's own words; gone again once the queue changes.
    var saved by remember(queue.tracks) { mutableStateOf<String?>(null) }

    if (naming) {
        PlaylistNameDialog(t("Save queue as playlist"), "", t("Save")) { title ->
            naming = false
            if (title != null) {
                state.saveQueueAsPlaylist(title)
                saved = state.library.value.notice
            }
        }
    }

    ScreenScaffold {
        ScreenTitle(t("Queue"), remote?.let { t("What is playing on {0}, and what follows", it.name) } ?: t("What is playing, and what follows"), close = close) {
            if (queue.tracks.isNotEmpty() && remote == null) QueueMenu(queue, state) { naming = true }
            // The Windows skins put the close on the title bar; the others need it here.
            if (overNowPlaying && !sheet && LocalSkin.current == ThemeSkin.STANDARD) {
                IconButton(close) { Icon(Glyph.EXPAND_MORE.image, t("Back to the song")) }
            }
        }
        saved?.let {
            Text(
                it,
                color = MaterialTheme.colorScheme.primary,
                fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
        if (queue.tracks.isEmpty()) {
            EmptyNote(t("Nothing queued"), t("Play something and it will show up here."))
            return@ScreenScaffold
        }
        val upNext = upNext(queue, settings.preferences.autoplay)
        // Opened at the song playing rather than at the top: in a long queue that is where the next songs are.
        val list = rememberLazyListState(initialFirstVisibleItemIndex = queue.currentIndex.coerceIn(0, queue.tracks.lastIndex))
        LazyColumn(Modifier.skinList(), state = list, contentPadding = chromePadding(24.dp)) {
            items(queue.tracks.size) { index ->
                val track = queue.tracks[index]
                TrackRow(
                    track,
                    state,
                    isCurrent = index == queue.currentIndex,
                    showCover = state.settings.value.preferences.queueCovers,
                    trailing = {
                        IconButton({ state.removeQueueItem(index) }) {
                            Icon(Glyph.DELETE.image, t("Remove from the queue"), Modifier.size(18.dp))
                        }
                    },
                ) { state.jumpToQueueItem(index) }
            }
            // Autoplay is this phone's, and lines up after this phone's queue: not after another device's.
            if (remote != null) return@LazyColumn
            item(key = "autoplay") {
                AutoplayHeading(autoplayHeading(queue, upNext), refreshable = upNext == UpNext.LINED_UP, settings.preferences.autoplay, state)
            }
            item(key = "autoplay-note") { AutoplayNote(upNext) }
            if (upNext == UpNext.LINED_UP) {
                itemsIndexed(queue.suggestions) { index, track -> SuggestionRow(track, index, state) }
            }
        }
    }
}

/**
 * What can be done to the queue as a whole: shuffle or clear what is still to come, save it, stop once this song
 * ends, or empty it -- all of it, or all of it but the song playing.
 */
@Composable
private fun QueueMenu(queue: QueueState, state: AppState, saveAs: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    val stopAfter by state.stopAfterCurrent.collectAsStateWithLifecycle()
    Box {
        IconButton({ open = true }) { Icon(Glyph.MORE_VERT.image, t("Queue actions")) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(t("Shuffle what's next")) },
                leadingIcon = { Icon(Glyph.SHUFFLE.image, null) },
                // Two songs at least: one has nowhere to be shuffled to.
                enabled = queue.upNext.size >= 2,
                onClick = { state.shuffleUpcoming(); open = false },
            )
            DropdownMenuItem(
                text = { Text(t("Clear what's next")) },
                leadingIcon = { Icon(Glyph.CLEAR_ALL.image, null) },
                enabled = queue.upNext.isNotEmpty(),
                onClick = { state.clearUpcoming(); open = false },
            )
            DropdownMenuItem(
                text = { Text(t("Save queue as playlist…")) },
                leadingIcon = { Icon(Glyph.PLAYLIST_ADD.image, null) },
                onClick = { open = false; saveAs() },
            )
            DropdownMenuItem(
                text = { Text(t("Stop after this song")) },
                leadingIcon = { Icon(Glyph.STOP_AFTER.image, null) },
                trailingIcon = { if (stopAfter) Icon(Glyph.CHECK.image, t("On"), tint = MaterialTheme.colorScheme.primary) },
                enabled = queue.current != null,
                onClick = { state.toggleStopAfterCurrent(); open = false },
            )
            HorizontalDivider()
            // Beside the one that empties it: everything goes but the song playing, which plays on, and autoplay
            // finds its songs after it as it would after any last song.
            DropdownMenuItem(
                text = { Text(t("Clear all but this song")) },
                leadingIcon = { Icon(Glyph.CLEAR_ALL_BUT_THIS.image, null) },
                enabled = canClearAllButCurrent(queue),
                onClick = { state.clearAllButCurrent(); open = false },
            )
            DropdownMenuItem(
                text = { Text(t("Clear the queue")) },
                leadingIcon = { Icon(Glyph.DELETE.image, null) },
                onClick = { state.clearQueue(); open = false },
            )
        }
    }
}

/**
 * The line that starts autoplay's part of the queue: a way to ask for other songs once there are some, and
 * autoplay's own switch, on or off from here as from Settings -- where the songs it brings are is where somebody
 * decides they would rather the music stopped.
 */
@Composable
private fun AutoplayHeading(heading: String, refreshable: Boolean, autoplay: Boolean, state: AppState) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Glyph.ALL_INCLUSIVE.image, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(8.dp))
        Text(
            heading,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            // Two lines: "More from <a long band name> on Bandcamp" does not fit one on a narrow phone.
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (refreshable) {
            IconButton(state::refreshSuggestions) {
                Icon(Glyph.REFRESH.image, t("Other songs"), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        SkinnedSwitch(autoplay, onCheckedChange = state::setAutoplay, Modifier.semantics { contentDescription = t("Autoplay") })
        Spacer(Modifier.width(8.dp))
    }
}

/** What autoplay is doing, in a line. */
@Composable
private fun AutoplayNote(upNext: UpNext) {
    Text(
        autoplayNote(upNext),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 12.sp,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 4.dp),
    )
}

/**
 * One of autoplay's songs: quieter than a song in the queue, since nobody chose it. Tapping it plays it now,
 * with the ones above it joining the queue on the way; the buttons keep it in the queue or leave it out.
 */
@Composable
private fun SuggestionRow(track: Track, index: Int, state: AppState) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = t("Play now")) { state.playSuggestion(index) }
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.alpha(SUGGESTION_ALPHA)) { Artwork(track.artworkUrl, 44.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).alpha(SUGGESTION_ALPHA)) {
            Text(track.title, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(
                    track.artistLine.ifBlank { t("Unknown artist") },
                    track.provider.displayName,
                    track.durationMs?.let(::formatDuration),
                ).joinToString(" · "),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton({ state.keepSuggestion(index) }, Modifier.size(40.dp)) {
            Icon(Glyph.QUEUE_MUSIC.image, t("Add to queue"), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton({ state.removeSuggestion(index) }, Modifier.size(40.dp)) {
            Icon(Glyph.CLOSE.image, t("Leave out"), Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** How much quieter autoplay's songs are drawn than the queue's own. */
private const val SUGGESTION_ALPHA = .72f

/**
 * Whether "Clear all but this song" has anything to do: a song playing, and something else in the queue or lined
 * up after it by autoplay for a song that is not this one.
 */
internal fun canClearAllButCurrent(queue: QueueState): Boolean {
    val playing = queue.current ?: return false
    val suggestionsForIt = queue.suggestionsSeed?.startsWith("${playing.queueKey}|") == true
    return queue.tracks.size > 1 || (queue.suggestions.isNotEmpty() && !suggestionsForIt)
}

/** Where the queue stands with autoplay, which decides what is said and shown under it. */
internal enum class UpNext {
    /** Autoplay is switched off: the music stops when the queue does. */
    OFF,

    /** The queue goes round, so it never ends for autoplay to follow. */
    REPEATING,

    /** Songs are lined up after the queue. */
    LINED_UP,

    /** The queue goes on in Spotify's own autoplay, which cannot be lined up here. */
    ELSEWHERE,

    /** On, and nothing lined up yet: autoplay looks as the queue nears its end. */
    WAITING,
}

internal fun upNext(queue: QueueState, autoplay: Boolean): UpNext = when {
    !autoplay -> UpNext.OFF
    queue.repeatMode != RepeatMode.OFF -> UpNext.REPEATING
    queue.suggestions.isNotEmpty() -> UpNext.LINED_UP
    queue.continuesElsewhere -> UpNext.ELSEWHERE
    else -> UpNext.WAITING
}

/** "Autoplay · Related on SoundCloud": autoplay's part of the queue, named for where its songs come from. */
internal fun autoplayHeading(queue: QueueState, upNext: UpNext): String = when (upNext) {
    UpNext.OFF -> t("Autoplay is off")
    UpNext.LINED_UP -> listOfNotNull(t("Autoplay"), queue.suggestionsFrom?.takeIf(String::isNotBlank)).joinToString(" · ")
    UpNext.ELSEWHERE -> t("Autoplay · Spotify")
    UpNext.REPEATING, UpNext.WAITING -> t("Autoplay")
}

/** The line under that heading. */
internal fun autoplayNote(upNext: UpNext): String = when (upNext) {
    UpNext.OFF -> t("When the queue ends, the music stops.")
    UpNext.REPEATING -> t("Repeat is on, so the queue never ends for autoplay to follow.")
    UpNext.LINED_UP -> t("These play when the queue ends. Tap one to play it now.")
    UpNext.ELSEWHERE ->
        t("When the queue ends, Spotify chooses what comes next, and each song joins the queue as it starts. Next still works: it asks Spotify to move on.")
    UpNext.WAITING -> t("As the queue nears its end, autoplay lines up songs like the last one here.")
}

/**
 * What autoplay's switch says it does, for the source chosen: the same service's own idea of what comes next,
 * which is what makes autoplay sound like the service the listener picked, or YouTube Music's radio for all.
 */
internal fun autoplayDetail(source: AutoplaySource): String = when (source) {
    AutoplaySource.SAME_SERVICE ->
        t("When the queue ends, songs like the last one follow it from the same service: YouTube Music's radio, SoundCloud's related tracks, more from the artist on Bandcamp or Spotify (or Spotify's own autoplay, while Spotify plays its songs itself).")
    AutoplaySource.YOUTUBE_MUSIC -> t("When the queue ends, YouTube Music's radio carries on from the last song, whatever service it was on.")
}

/**
 * What the player shows: what is playing, or -- when nothing is, after a launch that put a kept queue back
 * -- the song that queue was left on, paused, so play picks it up rather than the player being nowhere.
 *
 * Only while the player is idle with nothing in it; a song loading, playing, paused or failed is shown as
 * it is.
 */
internal fun shownPlayback(playback: PlaybackState, queue: QueueState): PlaybackState {
    if (playback.track != null || playback.status != PlaybackStatus.IDLE) return playback
    val kept = queue.current ?: return playback
    return playback.copy(track = kept, positionMs = 0, durationMs = kept.durationMs ?: 0)
}
