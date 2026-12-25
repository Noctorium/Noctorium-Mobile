package app.noctorium.android.ui

import app.noctorium.language.t
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.surfaceColorAtElevation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.core.AppState
import app.noctorium.core.Destination
import app.noctorium.domain.Track
import app.noctorium.playback.PlaybackState
import app.noctorium.playback.RepeatMode
import app.noctorium.radio.isRadio
import app.noctorium.settings.BarBackground
import app.noctorium.settings.BarElement
import app.noctorium.settings.BarItem
import app.noctorium.settings.NowPlayingZone
import androidx.compose.foundation.layout.heightIn
import app.noctorium.playback.PlaybackStatus
import app.noctorium.settings.BarProgress
import app.noctorium.settings.BarZone
import app.noctorium.settings.BlockAlign
import app.noctorium.settings.BlockItem
import app.noctorium.settings.CoverShape
import app.noctorium.settings.CustomNowPlaying
import app.noctorium.settings.CustomPlayerBar
import app.noctorium.settings.NowPlayingBackground
import app.noctorium.settings.NowPlayingBlock
import app.noctorium.settings.PartColour
import app.noctorium.settings.PartSize
import app.noctorium.settings.PlayStyle
import app.noctorium.settings.ProgressBarStyle
import app.noctorium.settings.TimeShown
import app.noctorium.settings.TitleLines
import app.noctorium.settings.JUMP_MS
import app.noctorium.settings.VerticalPlace
import app.noctorium.settings.queueLength
import app.noctorium.settings.seekWidth
import app.noctorium.settings.spacerHeight
import app.noctorium.settings.spacerWidth

/*
 * The player bar and Now playing the listener builds in the editor pages (PhoneEditorPage.kt), as the shell and the
 * Now playing screen draw them -- and as the editor's preview draws them too, the very same composables, so what is
 * seen while editing is what is seen after. See PlayerEditor.kt in Base.
 */

/** Where the editor's preview hears where each part was drawn, by its place in the list; null everywhere else. */
internal val LocalEditorParts = staticCompositionLocalOf<((Int, Rect) -> Unit)?> { null }

/** Says where this part is drawn, for the editor's preview to know what a tap was on. */
@Composable
internal fun Modifier.editorPart(index: Int): Modifier {
    val report = LocalEditorParts.current ?: return this
    return onGloballyPositioned { report(index, it.boundsInRoot()) }
}

/** The colour a part was given; null for the theme's own. */
@Composable
internal fun partInk(colour: PartColour, argb: Long, coverUrl: String?): Color? = when (colour) {
    PartColour.THEME -> null
    PartColour.ACCENT -> MaterialTheme.colorScheme.primary
    PartColour.MUTED -> MaterialTheme.colorScheme.onSurfaceVariant
    PartColour.COVER -> rememberArtworkColour(coverUrl)?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    PartColour.CUSTOM -> Color(argb)
}

/** [content] in [ink]: its writing, its icons and what it lights. */
@Composable
internal fun InPartColour(ink: Color?, content: @Composable () -> Unit) {
    if (ink == null) return content()
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primary = ink, onPrimary = inkOn(ink)), shapes = MaterialTheme.shapes, typography = MaterialTheme.typography) {
        CompositionLocalProvider(LocalContentColor provides ink, content = content)
    }
}

/** Writing that reads on [face]. */
internal fun inkOn(face: Color): Color = if (face.luminance() > .3f) Color(0xFF16171B) else Color.White // past ~.3 dark ink has the higher contrast

/** Text in it [scale] times its size. */
@Composable
private fun Scaled(scale: Float, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale * scale), content = content)
}

/** Turning slowly while [playing], as a record does; still where motion is turned down. */
@Composable
internal fun Modifier.spinning(on: Boolean, playing: Boolean): Modifier {
    if (!on || !LocalMotion.current) return this
    val angle = remember { Animatable(0f) }
    LaunchedEffect(playing) {
        while (playing) angle.animateTo(angle.value + 360f, tween(12_000, easing = LinearEasing))
    }
    return graphicsLayer { rotationZ = angle.value % 360f }
}

/** The cover's corners at [side]: [standard] is what the app drew before there was a choice. */
internal fun coverCorner(shape: CoverShape, side: Dp, standard: Dp): Dp = when (shape) {
    CoverShape.ROUNDED -> standard
    CoverShape.SQUARE -> 0.dp
    CoverShape.CIRCLE -> side / 2
}

/** Set by the bar's lyrics button: Now playing opens on the lyrics. */
internal val lyricsFromBar = mutableStateOf(false)

/** The bar as the editor has it: three places in a row, each part in its place's order, on its own face. */
@Composable
internal fun CustomBar(
    bar: CustomPlayerBar, track: Track, playback: PlaybackState, state: AppState, style: ProgressBarStyle,
    glass: Boolean, onSpotify: Boolean, hasNext: Boolean, open: () -> Unit = {}, openConnect: () -> Unit = {},
) {
    val raised = MaterialTheme.colorScheme.surfaceColorAtElevation(3.dp)
    val ownFace = bar.floating || bar.corner > 0
    val face = when (bar.background) {
        BarBackground.THEME -> if (ownFace && !glass) raised else Color.Transparent
        BarBackground.COVER_COLOUR -> rememberArtworkColour(track.artworkUrl)?.let { Color(it) } ?: raised
        BarBackground.BLURRED_COVER -> if (glass) Color.Transparent else MaterialTheme.colorScheme.surface
        BarBackground.CLEAR -> Color.Transparent
        BarBackground.CUSTOM -> Color(bar.backgroundArgb)
        BarBackground.COVER_FADE -> if (glass) Color.Transparent else MaterialTheme.colorScheme.surface
    }
    val ink = if (bar.background == BarBackground.COVER_COLOUR || bar.background == BarBackground.CUSTOM) inkOn(face) else LocalContentColor.current
    val thickness = bar.thickness?.dp
    val outer = if (bar.floating) Modifier.padding(horizontal = bar.margin.dp, vertical = (bar.margin / 2).dp) else Modifier
    // A bar narrower than the screen sits in its middle, as the desktop's Island does.
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Box(outer.then(bar.width?.let { Modifier.widthIn(max = it.dp) } ?: Modifier).fillMaxWidth().clip(RoundedCornerShape(bar.corner.dp)).background(face)) {
        if (bar.background == BarBackground.COVER_FADE) {
            val colour = rememberArtworkColour(track.artworkUrl)?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
            Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(colour.copy(alpha = .4f), colour.copy(alpha = .08f)))))
        }
        if (bar.background == BarBackground.BLURRED_COVER) SpotlightBackdrop(track.artworkUrl, glass)
        if (bar.progress == BarProgress.FILL) {
            Box(Modifier.matchParentSize()) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(playbackFraction(playback.positionMs, playback.durationMs)).background(MaterialTheme.colorScheme.primary.copy(alpha = .22f)))
            }
        }
        CompositionLocalProvider(LocalContentColor provides ink) {
            Column {
                if (bar.progress == BarProgress.TOP && !glass) PlaybackLine(playback, style, thickness)
                Row(
                    Modifier.fillMaxWidth().height(bar.height.dp).padding(horizontal = bar.padding?.dp ?: if (glass) 10.dp else 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // A phone is narrow: the place with the title, or a space that fills, takes the room, the others
                    // only what their parts need; with neither, the two sides share it and the middle stays the middle.
                    val growing = BarZone.entries.filter { zone -> bar.fills(zone) || bar.inZone(zone).any { it.element == BarElement.TITLE } }
                    fun grows(zone: BarZone) = if (growing.isEmpty()) zone != BarZone.CENTRE else zone in growing
                    BarZone.entries.forEach { zone ->
                        // A place with parts on more than one row stacks its rows, each lined up the way its place is.
                        val lines = bar.lines(zone)
                        val rowHeight = bar.height / lines.size.coerceAtLeast(1)
                        val arrangement = if (zone == BarZone.END) Arrangement.spacedBy(bar.spacing.dp, Alignment.End) else Arrangement.spacedBy(bar.spacing.dp)
                        val across = when (zone) { BarZone.END -> Alignment.End; BarZone.CENTRE -> if (zone in growing) Alignment.Start else Alignment.CenterHorizontally; else -> Alignment.Start }
                        val whole = lines.isNotEmpty() && bar.inZone(zone).all { it.panel }
                        Column(
                            (if (grows(zone)) Modifier.weight(1f) else Modifier).then(if (whole) Modifier.partPanel() else Modifier),
                            horizontalAlignment = across, verticalArrangement = Arrangement.Center,
                        ) {
                            lines.forEach { line ->
                                Row(
                                    (if (grows(zone)) Modifier.fillMaxWidth() else Modifier).height(if (whole) (rowHeight - 8).coerceAtLeast(20).dp else rowHeight.dp),
                                    horizontalArrangement = arrangement, verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    // Neighbours on a panel share one, unless the whole place already is one.
                                    val runs = bar.placed(zone, line).fold(mutableListOf<MutableList<IndexedValue<BarItem>>>()) { runs, part ->
                                        if (!whole && part.value.panel && runs.lastOrNull()?.last()?.value?.panel == true) runs.last().add(part) else runs.add(mutableListOf(part))
                                        runs
                                    }
                                    runs.forEach { run ->
                                        if (!whole && run.first().value.panel) {
                                            val wide = grows(zone) && run.any { it.value.element == BarElement.TITLE }
                                            Row((if (wide) Modifier.weight(1f) else Modifier).partPanel(), horizontalArrangement = Arrangement.spacedBy(bar.spacing.dp), verticalAlignment = Alignment.CenterVertically) {
                                                run.forEach { (index, item) -> BarPart(index, item, bar, track, playback, state, glass, onSpotify, hasNext, wide, open, openConnect, rowHeight) }
                                            }
                                        } else {
                                            run.forEach { (index, item) -> BarPart(index, item, bar, track, playback, state, glass, onSpotify, hasNext, grows(zone), open, openConnect, rowHeight) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                // Inside glass, along the foot and kept clear of the pill's rounded ends, as the other bars draw it.
                val foot = bar.progress == BarProgress.BOTTOM || (bar.progress == BarProgress.TOP && glass)
                if (foot) {
                    val inset = if (glass || bar.corner > 12) 28.dp else 0.dp
                    Box(Modifier.padding(start = inset, end = inset, bottom = if (glass) 5.dp else 0.dp).clip(RoundedCornerShape(50))) { PlaybackLine(playback, style, thickness) }
                }
            }
        }
    }
    }
}

/** The panel parts on one share: the Taskbar's song button and tray. */
@Composable
private fun Modifier.partPanel(): Modifier {
    val ink = LocalContentColor.current
    val shape = MaterialTheme.shapes.small
    return clip(shape).background(ink.copy(alpha = .09f)).border(1.dp, ink.copy(alpha = .1f), shape).padding(horizontal = 6.dp, vertical = 2.dp)
}

@Composable
private fun RowScope.BarPart(
    index: Int, item: BarItem, bar: CustomPlayerBar, track: Track, playback: PlaybackState, state: AppState,
    glass: Boolean, onSpotify: Boolean, hasNext: Boolean, weighted: Boolean, open: () -> Unit, openConnect: () -> Unit,
    rowHeight: Int = bar.height,
) {
    val scale = item.size.scale
    val icon = (22 * scale).dp
    val haptics = rememberHaptics(state)
    val queue = state.playerQueue()
    val lit = MaterialTheme.colorScheme.primary
    val quiet = MaterialTheme.colorScheme.onSurfaceVariant
    val tag = Modifier.editorPart(index)
    val ink = partInk(item.colour, item.argb, track.artworkUrl)
    when (item.element) {
        BarElement.TITLE -> Box(if (weighted) Modifier.weight(1f).then(tag) else Modifier.widthIn(max = 160.dp).then(tag)) {
            InPartColour(ink) { Scaled(scale) { BarTitle(item.title, track, playback, onSpotify, oneLine = !bar.twoLineTitle(item, LocalDensity.current.fontScale)) } }
        }
        BarElement.SPACER -> {
            val width = spacerWidth(item.size)
            Spacer(if (width == null && weighted) Modifier.weight(1f).then(tag) else Modifier.width((width ?: 24).dp).then(tag))
        }
        BarElement.SEEK -> {
            val width = seekWidth(item.size)
            val room = if (width == null && weighted) Modifier.weight(1f) else Modifier.width((width ?: 200).dp)
            val settings by state.settings.collectAsStateWithLifecycle()
            Box(room.padding(horizontal = 4.dp).then(tag), contentAlignment = Alignment.Center) {
                InPartColour(ink) {
                    Seekbar(
                        playback.positionMs, playback.durationMs, settings.preferences.timeDisplay, settings.preferences.progressBarStyle, playback.isPlaying,
                        state::seekTo, seed = track.queueKey, live = track.isRadio, timesAfter = item.timesAfter,
                    )
                }
            }
        }
        else -> Box(tag, contentAlignment = Alignment.Center) {
            InPartColour(ink) {
                when (item.element) {
                    BarElement.COVER -> {
                        val tall = (rowHeight * .68f * scale).coerceAtMost(rowHeight - 8f).dp
                        // Smaller, never squashed, when the other parts leave it less width than its height.
                        BoxWithConstraints(Modifier.padding(end = 10.dp)) {
                            val side = if (maxWidth < tall) maxWidth else tall
                            Box(Modifier.spinning(item.spin, playback.isPlaying)) {
                                Artwork(track.artworkUrl, side, corner = coverCorner(item.cover, side, if (glass) side / 2 else 8.dp))
                            }
                        }
                    }
                    BarElement.LIKE -> {
                        val likes by state.likes.collectAsStateWithLifecycle()
                        if (likes.supports(track)) {
                            val liked = likes.isLiked(track)
                            IconButton({ state.toggleLike(track) }, enabled = !likes.isBusy(track)) {
                                Icon(if (liked) Glyph.FAVORITE.image else Glyph.FAVORITE_BORDER.image, if (liked) t("Remove from likes") else t("Like"), Modifier.size(icon), tint = if (liked) lit else quiet(ink, quiet))
                            }
                        }
                    }
                    BarElement.SHUFFLE -> IconButton({ haptics.tick(); state.toggleShuffle() }) {
                        Icon(Glyph.SHUFFLE.image, t("Shuffle"), Modifier.size(icon), tint = if (queue.shuffleEnabled) lit else quiet(ink, quiet))
                    }
                    BarElement.PREVIOUS -> IconButton({ haptics.tick(); state.previous() }) { Icon(Glyph.SKIP_PREVIOUS.image, t("Previous track"), Modifier.size(icon)) }
                    BarElement.PLAY -> when (item.play) {
                        PlayStyle.FILLED -> Surface(
                            onClick = state::togglePlayback, shape = CircleShape, color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(horizontal = 4.dp).size((40 * scale).dp),
                        ) { Box(contentAlignment = Alignment.Center) { PlayPauseIcon(playback.isPlaying, (22 * scale).dp, LocalContentColor.current) } }
                        // Two buttons, as the Toolbar has them: play lit while playing, pause lit while paused.
                        PlayStyle.APART -> Row {
                            IconButton({ haptics.tick(); if (!playback.isPlaying) state.togglePlayback() }) {
                                Icon(Glyph.PLAY_ARROW.image, t("Play"), Modifier.size(icon), tint = if (playback.isPlaying) lit else LocalContentColor.current)
                            }
                            IconButton({ haptics.tick(); state.togglePlayback() }, enabled = playback.status == PlaybackStatus.PLAYING || playback.status == PlaybackStatus.PAUSED) {
                                Icon(Glyph.PAUSE.image, t("Pause"), Modifier.size(icon), tint = if (playback.status == PlaybackStatus.PAUSED) lit else LocalContentColor.current)
                            }
                        }
                        else -> PlayPauseButton(playback, state, size = (24 * scale).dp)
                    }
                    BarElement.NEXT -> IconButton({ haptics.tick(); state.next() }, enabled = hasNext) { Icon(Glyph.SKIP_NEXT.image, t("Next track"), Modifier.size(icon)) }
                    BarElement.REPEAT -> IconButton({ haptics.tick(); state.cycleRepeat() }) {
                        Icon(
                            if (queue.repeatMode == RepeatMode.ONE) Glyph.REPEAT_ONE.image else Glyph.REPEAT.image,
                            when (queue.repeatMode) { RepeatMode.OFF -> t("Repeat off"); RepeatMode.ALL -> t("Repeat all"); RepeatMode.ONE -> t("Repeat one") },
                            Modifier.size(icon),
                            tint = if (queue.repeatMode != RepeatMode.OFF) lit else quiet(ink, quiet),
                        )
                    }
                    BarElement.TIME -> Scaled(scale) {
                        Text(barTime(item.time, playback), fontSize = 11.sp, color = ink ?: quiet, maxLines = 1, modifier = Modifier.padding(horizontal = 6.dp))
                    }
                    BarElement.VOLUME -> VolumeButton(playback, state, size = icon)
                    BarElement.LYRICS -> IconButton({ haptics.tick(); lyricsFromBar.value = true; open() }) { Icon(Glyph.LYRICS.image, t("Lyrics"), Modifier.size(icon)) }
                    BarElement.QUEUE -> IconButton({ haptics.tick(); state.navigate(Destination.QUEUE) }) { Icon(Glyph.QUEUE_MUSIC.image, t("Queue"), Modifier.size(icon)) }
                    BarElement.DEVICES -> DevicesButton(state, haptics, openConnect)
                    BarElement.VISUALISER -> {
                        val settings by state.settings.collectAsStateWithLifecycle()
                        Visualiser(state, settings.preferences.visualiser.orBars(), Modifier.padding(horizontal = 4.dp).width((44 * scale).dp).height((rowHeight * .5f).dp))
                    }
                    BarElement.SPEED -> {
                        val settings by state.settings.collectAsStateWithLifecycle()
                        SpeedButton(settings.preferences.playbackSpeed, state)
                    }
                    BarElement.SLEEP -> SleepTimerButton(state, haptics)
                    BarElement.DIVIDER -> Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height((rowHeight * .45f).dp).background(LocalContentColor.current.copy(alpha = .25f)))
                    BarElement.STOP -> IconButton({ haptics.tick(); state.stop() }) { Icon(Glyph.STOP.image, t("Stop"), Modifier.size(icon)) }
                    BarElement.ADD -> {
                        var adding by remember { mutableStateOf(false) }
                        IconButton({ haptics.tick(); adding = true }) { Icon(Glyph.PLAYLIST_ADD.image, t("Add to playlist"), Modifier.size(icon)) }
                        if (adding) AddToPlaylistDialog(track, state) { adding = false }
                    }
                    BarElement.MENU -> TrackMenuButton(track, state)
                    BarElement.CLOCK -> Scaled(scale) { TrayClock(ink ?: quiet, state, Modifier.padding(horizontal = 6.dp)) }
                    BarElement.BACK_10 -> IconButton({ haptics.tick(); state.seekTo((playback.positionMs - JUMP_MS).coerceAtLeast(0)) }) {
                        Icon(Glyph.REPLAY_10.image, t("Back 10 seconds"), Modifier.size(icon))
                    }
                    BarElement.FORWARD_10 -> IconButton({ haptics.tick(); state.seekTo((playback.positionMs + JUMP_MS).coerceAtMost(playback.durationMs.coerceAtLeast(0))) }, enabled = playback.durationMs > 0) {
                        Icon(Glyph.FORWARD_10.image, t("Forward 10 seconds"), Modifier.size(icon))
                    }
                    BarElement.HOME -> Box(
                        Modifier.height((rowHeight - 12).coerceIn(24, 36).dp).width(46.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary)
                            .clickable(onClickLabel = t("Open now playing"), onClick = open),
                        contentAlignment = Alignment.Center,
                    ) { NoctoriumMark(MaterialTheme.colorScheme.onPrimary, Modifier.size(15.dp)) }
                    BarElement.TITLE, BarElement.SPACER, BarElement.SEEK -> Unit
                }
            }
        }
    }
}

/** The quiet colour, or the part's own where it was given one. */
private fun quiet(ink: Color?, quiet: Color) = ink ?: quiet

@Composable
private fun BarTitle(lines: TitleLines, track: Track, playback: PlaybackState, onSpotify: Boolean, oneLine: Boolean) {
    if (oneLine && lines != TitleLines.TITLE) {
        // Too low a bar for two lines: the artist after the title on one, so neither is cut in half.
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(track.title) }
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) { append(" · " + barDetail(track, playback, onSpotify)) }
            },
            fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = if (lines == TitleLines.SCROLLING) Modifier.basicMarquee() else Modifier,
        )
        return
    }
    when (lines) {
        TitleLines.BOTH -> TrackLines(track, playback, onSpotify, Modifier, tight = true)
        TitleLines.TITLE -> Text(track.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        TitleLines.SCROLLING -> Column {
            Text(track.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, modifier = Modifier.basicMarquee())
            Text(barDetail(track, playback, onSpotify), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, maxLines = 1, modifier = Modifier.basicMarquee())
        }
    }
}

internal fun barTime(shown: TimeShown, playback: PlaybackState): String {
    val length = if (playback.durationMs > 0) formatDuration(playback.durationMs) else "--:--"
    return when (shown) {
        TimeShown.BOTH -> "${formatDuration(playback.positionMs)} / $length"
        TimeShown.ELAPSED -> formatDuration(playback.positionMs)
        TimeShown.REMAINING -> if (playback.durationMs > 0) "-" + formatDuration((playback.durationMs - playback.positionMs).coerceAtLeast(0)) else "--:--"
    }
}

/** Behind a Now playing of one's own; false where it leaves that to the backdrop chosen under Now playing. */
@Composable
internal fun CustomNowPlayingBackground(layout: CustomNowPlaying, track: Track): Boolean {
    when (layout.background) {
        NowPlayingBackground.AS_SET -> return false
        NowPlayingBackground.BLURRED_COVER -> AmbientBackdrop(track.artworkUrl)
        NowPlayingBackground.COVER_GRADIENT -> {
            val colour = rememberArtworkColour(track.artworkUrl)?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(colour.copy(alpha = .6f), MaterialTheme.colorScheme.background))))
        }
        NowPlayingBackground.PLAIN -> Unit
        NowPlayingBackground.CUSTOM -> Box(Modifier.fillMaxSize().background(Color(layout.backgroundArgb)))
        NowPlayingBackground.COVER -> Box(Modifier.fillMaxSize()) {
            coil.compose.AsyncImage(model = track.artworkUrl, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize())
            // Darker towards the foot, where the song and the controls sit over it.
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, .5f to Color.Black.copy(alpha = .25f), 1f to Color.Black.copy(alpha = .8f))))
        }
    }
    return true
}

/**
 * Now playing as the editor has it: its blocks, top to bottom, those set beside the one above sharing its row; the
 * cover, or what fills, takes the room left.
 */
@Composable
internal fun CustomNowPlayingLayout(screen: NowPlaying, layout: CustomNowPlaying) {
    val ink = if (layout.background == NowPlayingBackground.CUSTOM) inkOn(Color(layout.backgroundArgb)) else LocalContentColor.current
    CompositionLocalProvider(LocalContentColor provides ink) {
        NowPlayingColumn(Modifier.swipeUpForQueue(screen), horizontal = layout.padding?.dp ?: 24.dp) {
            NowPlayingTopBar(screen, speedOnTop = true, queueButton = false)
            val followInTitle = layout.placed.none { it.value.block == NowPlayingBlock.ARTIST }
            // On a phone held upright the places stack, top to bottom in their order; on a screen wide enough the
            // columns stand side by side, between the bands across the top and the foot.
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                if (layout.allInMiddle || maxWidth < 600.dp) {
                    Column(Modifier.fillMaxSize()) { ZoneRows(layout, NowPlayingZone.entries.flatMap { layout.rows(it) }, band = false, screen, followInTitle) }
                } else {
                    val bandMax = maxHeight / 3
                    Column(Modifier.fillMaxSize()) {
                        if (layout.placed(NowPlayingZone.TOP).isNotEmpty()) {
                            Column(Modifier.fillMaxWidth().heightIn(max = bandMax)) { ZoneRows(layout, layout.rows(NowPlayingZone.TOP), band = true, screen, followInTitle) }
                        }
                        Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                            layout.columns().forEach { (zone, share) ->
                                Column(Modifier.weight(share).fillMaxHeight()) { ZoneRows(layout, layout.rows(zone), band = false, screen, followInTitle) }
                            }
                        }
                        if (layout.placed(NowPlayingZone.BOTTOM).isNotEmpty()) {
                            Column(Modifier.fillMaxWidth().heightIn(max = bandMax)) { ZoneRows(layout, layout.rows(NowPlayingZone.BOTTOM), band = true, screen, followInTitle) }
                        }
                    }
                }
            }
        }
    }
}

/** One place's blocks, top to bottom; in a [band] nothing stretches, since a band takes only the room it needs. */
@Composable
private fun ColumnScope.ZoneRows(layout: CustomNowPlaying, rows: List<List<IndexedValue<BlockItem>>>, band: Boolean, screen: NowPlaying, followInTitle: Boolean) {
            fun fills(item: BlockItem) = !band && fillsRoom(item)
            val filled = rows.any { it.size == 1 && fills(it.single().value) }
            if (!band && !filled && layout.vertical != null && layout.vertical != VerticalPlace.TOP) Spacer(Modifier.weight(1f))
            rows.forEach { row ->
                val first = row.first().value
                if (first.gapAbove > 0 && first.block != NowPlayingBlock.SPACER) Spacer(Modifier.height(first.gapAbove.dp))
                if (row.size == 1) {
                    val (index, item) = row.single()
                    val align = item.align ?: layout.align
                    Box(if (fills(item)) Modifier.weight(1f).fillMaxWidth() else Modifier.fillMaxWidth(), contentAlignment = align.box(Alignment.Center)) {
                        NowPlayingPart(index, item, align, screen, followInTitle, inRow = false, fill = fills(item))
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        row.forEach { (index, item) ->
                            // In a row, writing reads best from the left unless asked otherwise.
                            val align = item.align ?: layout.align ?: BlockAlign.START
                            Box(if (item.block == NowPlayingBlock.COVER) Modifier else Modifier.weight(1f), contentAlignment = align.box(Alignment.CenterStart)) {
                                NowPlayingPart(index, item, align, screen, followInTitle, inRow = true, fill = false)
                            }
                        }
                    }
                }
            }
            if (!band && !filled && layout.vertical != VerticalPlace.BOTTOM) Spacer(Modifier.weight(1f))
}

/** Whether [item], in a row of its own, takes whatever room the rest leave. */
private fun fillsRoom(item: BlockItem) = item.block == NowPlayingBlock.COVER ||
    (item.block == NowPlayingBlock.LYRICS && item.size == PartSize.HUGE) ||
    (item.block == NowPlayingBlock.SPACER && spacerHeight(item.size) == null)

private fun BlockAlign?.horizontal(): Alignment.Horizontal? = when (this) {
    BlockAlign.START -> Alignment.Start
    BlockAlign.CENTRE -> Alignment.CenterHorizontally
    BlockAlign.END -> Alignment.End
    null -> null
}

private fun BlockAlign?.box(standard: Alignment): Alignment = when (this) {
    BlockAlign.START -> Alignment.CenterStart
    BlockAlign.CENTRE -> Alignment.Center
    BlockAlign.END -> Alignment.CenterEnd
    null -> standard
}

@Composable
private fun NowPlayingPart(index: Int, item: BlockItem, align: BlockAlign?, screen: NowPlaying, followInTitle: Boolean, inRow: Boolean, fill: Boolean) {
    val tag = Modifier.editorPart(index)
    val size = item.size
    val ink = partInk(item.colour, item.argb, screen.track.artworkUrl)
    val wide = Modifier.fillMaxWidth((item.width ?: 100) / 100f)
    InPartColour(ink) {
        when (item.block) {
            NowPlayingBlock.COVER -> Box(if (inRow) tag else Modifier.fillMaxSize().then(tag), contentAlignment = align.box(Alignment.Center)) {
                if (screen.showLyrics && !inRow) {
                    LyricsPane(screen.lyrics, screen.playback.positionMs, screen.track, screen.state)
                } else {
                    val side = ((if (inRow) 96 else 280) * size.scale).dp
                    val corner = coverCorner(item.cover, side, side * screen.settings.preferences.phone.artworkShape.cornerPercent / 100)
                    Box(
                        Modifier.size(side)
                            .then(if (item.shadow) Modifier.shadow(18.dp, RoundedCornerShape(corner)) else Modifier)
                            .spinning(item.spin, screen.playback.isPlaying)
                            .seekOnDoubleTap(screen),
                    ) { Artwork(screen.track.artworkUrl, side, corner = corner) }
                }
            }
            NowPlayingBlock.TITLE -> Box(wide.then(tag)) {
                Column {
                    TrackHeading(screen, titleSize = (22 * size.scale).sp, alignment = align.horizontal(), maxLines = item.maxLines, follow = followInTitle)
                    if (!inRow) Spacer(Modifier.height(10.dp))
                }
            }
            NowPlayingBlock.SEEKBAR -> Box(wide.then(tag)) { Column { NowPlayingSeekbar(screen) } }
            NowPlayingBlock.CONTROLS -> Box(tag) { TransportRow(screen, sideButtons = item.sideButtons ?: true, scale = size.scale) }
            NowPlayingBlock.TOOLS -> Box(if (item.width != null) wide.then(tag) else tag) { ToolsRow(screen, speed = false, spread = true) }
            NowPlayingBlock.LYRICS -> {
                // Its own lyrics, a few lines of them: fetched for this block, as they are for the lyrics button.
                LaunchedEffect(screen.track.queueKey) { screen.state.loadLyrics(screen.track) }
                val room = when {
                    fill -> Modifier.fillMaxSize()
                    size == PartSize.HUGE -> wide.height(300.dp)
                    else -> wide.height((150 * size.scale).dp)
                }
                Box(room.then(tag)) { LyricsPane(screen.lyrics, screen.playback.positionMs, screen.track, screen.state) }
            }
            NowPlayingBlock.UP_NEXT -> Box(wide.then(tag), contentAlignment = align.box(Alignment.CenterStart)) {
                val next = screen.queue.tracks.getOrNull(screen.queue.currentIndex + 1) ?: screen.queue.suggestions.firstOrNull()
                Text(
                    next?.let { t("Up next: {0} · {1}", it.title, it.artistLine) } ?: t("Nothing up next"),
                    color = ink ?: MaterialTheme.colorScheme.onSurfaceVariant, fontSize = (12 * size.scale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
            NowPlayingBlock.VISUALISER -> if (!screen.onSpotify && !screen.remote) {
                Visualiser(screen.state, screen.settings.preferences.visualiser.orBars(), wide.height((48 * size.scale).dp).padding(vertical = 4.dp).then(tag))
            }
            NowPlayingBlock.ARTIST -> Box(Modifier.fillMaxWidth().then(tag), contentAlignment = align.box(Alignment.CenterStart)) {
                PhoneFollowArtistChip(screen.track, screen.state)
            }
            NowPlayingBlock.INFO -> Box(Modifier.fillMaxWidth().then(tag), contentAlignment = align.box(Alignment.CenterStart)) {
                Text(
                    listOfNotNull(screen.track.album?.title, screen.track.provider.displayName).joinToString(" · "),
                    color = ink ?: MaterialTheme.colorScheme.onSurfaceVariant, fontSize = (13 * size.scale).sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
            NowPlayingBlock.QUEUE -> Column(wide.padding(vertical = 4.dp).then(tag)) {
                val from = screen.queue.currentIndex + 1
                screen.queue.tracks.drop(from).take(queueLength(size)).forEachIndexed { i, next ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { screen.state.jumpToQueueItem(from + i) }.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Artwork(next.artworkUrl, 36.dp, corner = 6.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(next.title, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(next.artistLine, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                if (screen.queue.tracks.size <= from) Text(t("Nothing up next"), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
            }
            NowPlayingBlock.VOLUME -> Box(wide.then(tag), contentAlignment = align.box(Alignment.Center)) { VolumeButton(screen.playback, screen.state) }
            NowPlayingBlock.LIKE -> Row(tag, verticalAlignment = Alignment.CenterVertically) {
                val likes by screen.state.likes.collectAsStateWithLifecycle()
                if (likes.supports(screen.track)) {
                    val liked = likes.isLiked(screen.track)
                    IconButton({ screen.state.toggleLike(screen.track) }, enabled = !likes.isBusy(screen.track)) {
                        Icon(
                            if (liked) Glyph.FAVORITE.image else Glyph.FAVORITE_BORDER.image, if (liked) t("Remove from likes") else t("Like"),
                            Modifier.size((24 * size.scale).dp), tint = if (liked) MaterialTheme.colorScheme.primary else ink ?: MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                TrackMenuButton(screen.track, screen.state)
            }
            NowPlayingBlock.SPACER -> {
                val height = spacerHeight(size)
                Spacer(
                    when {
                        inRow -> Modifier.width(24.dp).then(tag)
                        height == null -> Modifier.fillMaxSize().then(tag)
                        else -> Modifier.fillMaxWidth().height(height.dp).then(tag)
                    },
                )
            }
        }
    }
}
