package app.noctorium.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.core.AppState
import app.noctorium.playback.PlaybackState
import app.noctorium.playback.RepeatMode
import app.noctorium.domain.Track
import app.noctorium.settings.BarElement
import app.noctorium.settings.BarItem
import app.noctorium.settings.BarProgress
import app.noctorium.settings.BarZone
import app.noctorium.settings.CustomNowPlaying
import app.noctorium.settings.CustomPlayerBar
import app.noctorium.settings.NowPlayingBlock
import app.noctorium.settings.PartSize
import app.noctorium.settings.ProgressBarStyle
import app.noctorium.settings.SettingsState

/*
 * The player bar and Now playing the listener builds, and the editors they are built in: a live picture at the top,
 * then each part with a switch to show it, buttons to move it and a chip for its size. See PlayerEditor.kt in Base.
 */

/** The bar as the editor has it: three places in a row, each part in its place's order, and the progress line. */
@Composable
internal fun CustomBar(bar: CustomPlayerBar, track: Track, playback: PlaybackState, state: AppState, style: ProgressBarStyle, glass: Boolean, onSpotify: Boolean, hasNext: Boolean) {
    Column {
        if (bar.progress == BarProgress.TOP && !glass) PlaybackLine(playback, style)
        Row(
            Modifier.fillMaxWidth().height(bar.height.dp).padding(horizontal = if (glass) 10.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // A phone is narrow: the side with the title takes the room, the other only what its parts need.
            val titled = BarZone.entries.firstOrNull { zone -> bar.inZone(zone).any { it.element == BarElement.TITLE } }
            fun side(zone: BarZone) = if (titled == null || titled == zone) Modifier.weight(1f) else Modifier
            Row(side(BarZone.START), verticalAlignment = Alignment.CenterVertically) {
                bar.inZone(BarZone.START).forEach { BarPart(it, bar, track, playback, state, glass, onSpotify, hasNext, weighted = true) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                bar.inZone(BarZone.CENTRE).forEach { BarPart(it, bar, track, playback, state, glass, onSpotify, hasNext, weighted = false) }
            }
            Row(side(BarZone.END), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                bar.inZone(BarZone.END).forEach { BarPart(it, bar, track, playback, state, glass, onSpotify, hasNext, weighted = true) }
            }
        }
        // Inside glass, along the foot and kept clear of the pill's rounded ends, as the other bars draw it.
        val foot = bar.progress == BarProgress.BOTTOM || (bar.progress == BarProgress.TOP && glass)
        if (foot) Box(Modifier.padding(start = if (glass) 28.dp else 0.dp, end = if (glass) 28.dp else 0.dp, bottom = if (glass) 5.dp else 0.dp).clip(RoundedCornerShape(50))) { PlaybackLine(playback, style) }
    }
}

@Composable
private fun RowScope.BarPart(
    item: BarItem, bar: CustomPlayerBar, track: Track, playback: PlaybackState, state: AppState,
    glass: Boolean, onSpotify: Boolean, hasNext: Boolean, weighted: Boolean,
) {
    val scale = item.size.scale
    val icon = (22 * scale).dp
    val haptics = rememberHaptics(state)
    val queue = state.playerQueue()
    val lit = MaterialTheme.colorScheme.primary
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    when (item.element) {
        BarElement.COVER -> {
            val side = (bar.height * .68f * scale).coerceAtMost(bar.height - 8f).dp
            Artwork(track.artworkUrl, side, corner = if (glass) side / 2 else 8.dp)
            Spacer(Modifier.width(10.dp))
        }
        BarElement.TITLE -> TrackLines(track, playback, onSpotify, if (weighted) Modifier.weight(1f) else Modifier.widthIn(max = 160.dp))
        BarElement.LIKE -> {
            val likes by state.likes.collectAsState()
            if (likes.supports(track)) {
                val liked = likes.isLiked(track)
                IconButton({ state.toggleLike(track) }, enabled = !likes.isBusy(track)) {
                    Icon(if (liked) Glyph.FAVORITE.image else Glyph.FAVORITE_BORDER.image, if (liked) "Remove from likes" else "Like", Modifier.size(icon), tint = if (liked) lit else quiet)
                }
            }
        }
        BarElement.SHUFFLE -> IconButton({ haptics.tick(); state.toggleShuffle() }) {
            Icon(Glyph.SHUFFLE.image, "Shuffle", Modifier.size(icon), tint = if (queue.shuffleEnabled) lit else quiet)
        }
        BarElement.PREVIOUS -> IconButton({ haptics.tick(); state.previous() }) { Icon(Glyph.SKIP_PREVIOUS.image, "Previous track", Modifier.size(icon)) }
        BarElement.PLAY -> PlayPauseButton(playback, state, size = (24 * scale).dp)
        BarElement.NEXT -> IconButton({ haptics.tick(); state.next() }, enabled = hasNext) { Icon(Glyph.SKIP_NEXT.image, "Next track", Modifier.size(icon)) }
        BarElement.REPEAT -> IconButton({ haptics.tick(); state.cycleRepeat() }) {
            Icon(
                if (queue.repeatMode == RepeatMode.ONE) Glyph.REPEAT_ONE.image else Glyph.REPEAT.image,
                when (queue.repeatMode) { RepeatMode.OFF -> "Repeat off"; RepeatMode.ALL -> "Repeat all"; RepeatMode.ONE -> "Repeat one" },
                Modifier.size(icon),
                tint = if (queue.repeatMode != RepeatMode.OFF) lit else quiet,
            )
        }
        BarElement.TIME -> Text(
            "${formatDuration(playback.positionMs)} / ${if (playback.durationMs > 0) formatDuration(playback.durationMs) else "--:--"}",
            fontSize = (11 * scale).sp, color = quiet, maxLines = 1, modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}

/** Now playing as the editor has it: its blocks, top to bottom; the cover takes whatever room is left. */
@Composable
internal fun CustomNowPlayingLayout(screen: NowPlaying, layout: CustomNowPlaying) {
    NowPlayingColumn(Modifier.swipeUpForQueue(screen)) {
        NowPlayingTopBar(screen, speedOnTop = true, queueButton = false)
        val blocks = layout.shownBlocks
        blocks.forEach { item -> NowPlayingPart(item.block, item.size, screen) }
        if (blocks.none { it.block == NowPlayingBlock.COVER }) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun ColumnScope.NowPlayingPart(block: NowPlayingBlock, size: PartSize, screen: NowPlaying) {
    when (block) {
        NowPlayingBlock.COVER -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (screen.showLyrics) {
                LyricsPane(screen.lyrics, screen.playback.positionMs, screen.track, screen.state)
            } else {
                val side = (280 * size.scale).dp
                Box(Modifier.size(side).seekOnDoubleTap(screen)) {
                    Artwork(screen.track.artworkUrl, side, corner = side * screen.settings.preferences.phone.artworkShape.cornerPercent / 100)
                }
            }
        }
        NowPlayingBlock.TITLE -> {
            TrackHeading(screen, titleSize = (22 * size.scale).sp)
            Spacer(Modifier.height(10.dp))
        }
        NowPlayingBlock.SEEKBAR -> NowPlayingSeekbar(screen)
        NowPlayingBlock.CONTROLS -> TransportRow(screen)
        NowPlayingBlock.TOOLS -> ToolsRow(screen, speed = false, spread = true)
        NowPlayingBlock.LYRICS -> {
            // Its own lyrics, a few lines of them: fetched for this block, as they are for the lyrics button.
            LaunchedEffect(screen.track.queueKey) { screen.state.loadLyrics(screen.track) }
            Box(Modifier.fillMaxWidth().height((150 * size.scale).dp)) {
                LyricsPane(screen.lyrics, screen.playback.positionMs, screen.track, screen.state)
            }
        }
        NowPlayingBlock.UP_NEXT -> {
            val next = screen.queue.tracks.getOrNull(screen.queue.currentIndex + 1) ?: screen.queue.suggestions.firstOrNull()
            Text(
                next?.let { "Up next: ${it.title} · ${it.artistLine}" } ?: "Nothing up next",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = (12 * size.scale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            )
        }
        NowPlayingBlock.VISUALISER -> if (!screen.onSpotify && !screen.remote) {
            Visualiser(screen.state, screen.settings.preferences.visualiser.orBars(), Modifier.fillMaxWidth().height((48 * size.scale).dp).padding(vertical = 4.dp))
        }
    }
}

// --- The editors ---

/** The player bar's editor: on or off, a live bar, then every part by its place. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PlayerBarEditorCard(settings: SettingsState, state: AppState) {
    val bar = settings.preferences.customPlayerBar.normalised()
    val playback = state.playerPlayback()
    SettingsCardShell {
        CardHeading(Glyph.TUNE.image, "Edit the player bar")
        EditorSwitch("Use my own player bar", "In place of the bar chosen above, built here part by part.", bar.on) { on -> state.editPlayerBar { copy(on = on) } }
        // The bar itself, on the song playing: what is changed below is seen here at once.
        playback.track?.let { track ->
            androidx.compose.material3.Surface(tonalElevation = 3.dp, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                CustomBar(bar, track, playback, state, settings.preferences.progressBarStyle, glass = false, onSpotify = false, hasNext = state.playerQueue().hasNext)
            }
        } ?: EditorNote("Play something to see the bar here as you change it.")
        Text("Height", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Slider(bar.height.toFloat(), { h -> state.editPlayerBar { copy(height = h.toInt()) } }, valueRange = CustomPlayerBar.LOWEST.toFloat()..CustomPlayerBar.HIGHEST.toFloat())
        Text("Progress", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BarProgress.entries.forEach { p -> SkinnedFilterChip(selected = bar.progress == p, onClick = { state.editPlayerBar { copy(progress = p) } }, label = { Text(p.displayName, fontSize = 11.sp) }) }
        }
        BarZone.entries.forEach { zone ->
            Text(zone.displayName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
            val here = bar.items.filter { it.zone == zone }
            if (here.isEmpty()) EditorNote("Nothing here.")
            here.forEachIndexed { i, item ->
                EditorRow(
                    name = item.element.displayName,
                    shown = item.shown,
                    show = { on -> state.editPlayerBar { with(item.element) { copy(shown = on) } } },
                    size = item.size,
                    resize = { s -> state.editPlayerBar { with(item.element) { copy(size = s) } } },
                    up = if (i > 0) ({ state.editPlayerBar { moved(item.element, -1) } }) else null,
                    down = if (i < here.lastIndex) ({ state.editPlayerBar { moved(item.element, 1) } }) else null,
                    elsewhere = BarZone.entries.filter { it != zone }.map { other -> other.displayName to { state.editPlayerBar { with(item.element) { copy(zone = other) } } } },
                )
            }
        }
        SkinnedTextButton({ state.editPlayerBar { CustomPlayerBar(on = on) } }) { Text("As it was", fontSize = 12.sp) }
    }
}

/** Now playing's editor: on or off, then every block top to bottom. */
@Composable
internal fun NowPlayingEditorCard(settings: SettingsState, state: AppState) {
    val layout = settings.preferences.customNowPlaying.normalised()
    SettingsCardShell {
        CardHeading(Glyph.TUNE.image, "Edit Now playing")
        EditorSwitch("Use my own Now playing", "In place of the layout chosen above: these parts, in this order, top to bottom.", layout.on) { on -> state.editNowPlaying { copy(on = on) } }
        EditorNote("Open Now playing to see it; the cover takes whatever room the rest leave.")
        layout.blocks.forEachIndexed { i, item ->
            EditorRow(
                name = item.block.displayName,
                shown = item.shown,
                show = { on -> state.editNowPlaying { with(item.block) { copy(shown = on) } } },
                size = item.size.takeIf { item.block in SIZED },
                resize = { s -> state.editNowPlaying { with(item.block) { copy(size = s) } } },
                up = if (i > 0) ({ state.editNowPlaying { moved(item.block, -1) } }) else null,
                down = if (i < layout.blocks.lastIndex) ({ state.editNowPlaying { moved(item.block, 1) } }) else null,
            )
        }
        SkinnedTextButton({ state.editNowPlaying { CustomNowPlaying(on = on) } }) { Text("As it was", fontSize = 12.sp) }
    }
}

/** The blocks that come in sizes; the rest are as tall as what is in them. */
private val SIZED = setOf(NowPlayingBlock.COVER, NowPlayingBlock.TITLE, NowPlayingBlock.LYRICS, NowPlayingBlock.UP_NEXT, NowPlayingBlock.VISUALISER)

@Composable
private fun EditorSwitch(title: String, about: String, on: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp)
            Text(about, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Switch(on, change)
    }
}

@Composable
private fun EditorNote(text: String) =
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(vertical = 4.dp))

/** One part: shown or not, earlier or later, its size, and the other places it can go. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorRow(
    name: String, shown: Boolean, show: (Boolean) -> Unit, size: PartSize?, resize: (PartSize) -> Unit,
    up: (() -> Unit)?, down: (() -> Unit)?, elsewhere: List<Pair<String, () -> Unit>> = emptyList(),
) {
    Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(shown, show, Modifier.padding(end = 10.dp))
            Text(name, fontSize = 13.sp, modifier = Modifier.weight(1f), color = if (shown) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            IconButton({ up?.invoke() }, enabled = up != null) { Icon(Glyph.EXPAND_LESS.image, "Move $name earlier") }
            IconButton({ down?.invoke() }, enabled = down != null) { Icon(Glyph.EXPAND_MORE.image, "Move $name later") }
        }
        if (shown && (size != null || elsewhere.isNotEmpty())) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(start = 58.dp)) {
                size?.let { now -> PartSize.entries.forEach { s -> SkinnedFilterChip(selected = now == s, onClick = { resize(s) }, label = { Text(s.displayName, fontSize = 11.sp) }) } }
                elsewhere.forEach { (where, go) -> SkinnedFilterChip(selected = false, onClick = go, label = { Text("To the ${where.lowercase()}", fontSize = 11.sp) }) }
            }
        }
    }
}
