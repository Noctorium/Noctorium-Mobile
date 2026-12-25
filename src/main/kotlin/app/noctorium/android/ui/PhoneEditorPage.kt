package app.noctorium.android.ui

import app.noctorium.language.t
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.unit.sp
import app.noctorium.core.AppState
import app.noctorium.domain.Artist
import app.noctorium.domain.ProviderType
import app.noctorium.domain.Track
import app.noctorium.playback.PlaybackState
import app.noctorium.playback.PlaybackStatus
import app.noctorium.settings.BarElement
import app.noctorium.settings.BarZone
import androidx.compose.ui.text.style.TextOverflow
import app.noctorium.settings.NowPlayingZone
import app.noctorium.settings.ChoiceOption
import app.noctorium.settings.ColourOption
import app.noctorium.settings.CustomNowPlaying
import app.noctorium.settings.CustomPlayerBar
import app.noctorium.settings.EDITOR_SWATCHES
import app.noctorium.settings.EditHistory
import app.noctorium.settings.EditorOption
import app.noctorium.settings.EditorPreset
import app.noctorium.settings.NowPlayingBlock
import app.noctorium.settings.NumberOption
import app.noctorium.settings.SettingsState
import app.noctorium.settings.ThemeSkin
import app.noctorium.settings.ToggleOption
import app.noctorium.settings.barPartOptions
import app.noctorium.settings.nowPlayingBlockOptions
import app.noctorium.settings.nowPlayingOptions
import app.noctorium.settings.playerBarOptions
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * The two editor pages, each a whole page of Settings: the player bar's and Now playing's. At the top, the thing
 * itself -- drawn by the very composables the shell and Now playing draw it with, on the song playing or a sample one
 * -- where a tap picks the part to change. Under it the parts, held and dragged to where they go, or into the tray to
 * put them away; then what can be changed about the part picked, or about the whole when none is. The model is
 * PlayerEditor.kt in Base, and what can be changed about each part is PlayerEditorOptions.kt there.
 */

internal enum class PlayerEditorKind(title: String) { BAR("Customize player bar"), NOW_PLAYING("Customize Now playing") ; private val titleInEnglish = title; val title: String get() = t(titleInEnglish) }

/** Opens an editor page, from the cards on the Player bar and Now playing pages; set by Settings. */
internal val LocalOpenEditor = staticCompositionLocalOf<(PlayerEditorKind) -> Unit> { {} }

/** The card on the Player bar page: on or off, and the way into its page. */
@Composable
internal fun PlayerBarEditorCard(settings: SettingsState, state: AppState) {
    val bar = settings.preferences.customPlayerBar
    EditorEntryCard(
        t("Your own player bar"), t("Build the bar part by part: what is on it, where, how big and in which colour."),
        bar.on, { on -> state.editPlayerBar { copy(on = on) } }, PlayerEditorKind.BAR,
    )
}

/** The card on the Now playing page: on or off, and the way into its page. */
@Composable
internal fun NowPlayingEditorCard(settings: SettingsState, state: AppState) {
    val layout = settings.preferences.customNowPlaying
    EditorEntryCard(
        t("Your own Now playing"), t("Build Now playing block by block, top to bottom, with its own background."),
        layout.on, { on -> state.editNowPlaying { copy(on = on) } }, PlayerEditorKind.NOW_PLAYING,
    )
}

@Composable
private fun EditorEntryCard(title: String, about: String, on: Boolean, turn: (Boolean) -> Unit, kind: PlayerEditorKind) {
    val open = LocalOpenEditor.current
    SettingsCardShell {
        CardHeading(Glyph.TUNE.image, title)
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(about, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(10.dp))
            Switch(on, turn)
        }
        SkinnedButton({ open(kind) }, Modifier.fillMaxWidth()) {
            Icon(Glyph.EDIT.image, null, Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(kind.title)
        }
    }
}

/** A song for the preview while nothing is playing. */
private val SAMPLE = Track(
    provider = ProviderType.YOUTUBE_MUSIC, id = "editor-preview", title = "Your song", sourceUrl = "",
    artists = listOf(Artist("editor-preview", "The artist", ProviderType.YOUTUBE_MUSIC)), durationMs = 214_000,
)

@Composable
private fun previewPlayback(state: AppState): PlaybackState {
    val playback = state.playerPlayback()
    return if (playback.track != null) playback else PlaybackState(status = PlaybackStatus.PAUSED, track = SAMPLE, positionMs = 72_000, durationMs = 214_000)
}

/** One of the two editor pages. Back, or its arrow, goes back to the page it was opened from. */
@Composable
internal fun PlayerEditorPage(kind: PlayerEditorKind, state: AppState, backEnabled: Boolean = true, back: () -> Unit) {
    BackHandler(enabled = backEnabled, onBack = back)
    when (kind) {
        PlayerEditorKind.BAR -> BarEditor(state, back)
        PlayerEditorKind.NOW_PLAYING -> NowPlayingEditor(state, back)
    }
}

/**
 * What both pages share: the edits, kept to be undone; the part picked; and changing anything turns the thing on,
 * since nobody builds a bar to keep it put away.
 */
private class EditorSession<T>(val read: () -> T, val write: ((T) -> T) -> Unit, val turnOn: (T) -> T) {
    val history = EditHistory<T>()
    var version by mutableIntStateOf(0)

    /** [change] made, and the thing turned on with it -- unless [switch] is the change, the on and off itself. */
    fun edit(key: String?, switch: Boolean = false, change: (T) -> T) {
        history.record(read(), key)
        write { if (switch) change(it) else turnOn(change(it)) }
        version++
    }

    fun undo() = history.undo(read())?.let { before -> write { before }; version++ }
    fun redo() = history.redo(read())?.let { after -> write { after }; version++ }
}

@Composable
private fun BarEditor(state: AppState, back: () -> Unit) {
    val settings by state.settings.collectAsStateWithLifecycle()
    val bar = settings.preferences.customPlayerBar.normalised()
    val session = remember { EditorSession({ state.settings.value.preferences.customPlayerBar.normalised() }, { change -> state.editPlayerBar { change(this) } }) { it.copy(on = true) } }
    var picked by remember { mutableStateOf<Int?>(null) }
    val item = picked?.let { bar.items.getOrNull(it) }
    // After a move the part is somewhere else in the list: found again by what it is, or let go for a space.
    fun repick(after: CustomPlayerBar, element: BarElement?) {
        picked = element?.takeIf { !it.repeatable }?.let { e -> after.items.indexOfFirst { it.element == e }.takeIf { it >= 0 } }
    }
    fun drop(index: Int, lane: String, at: Int) {
        val element = bar.items.getOrNull(index)?.element
        session.edit(null) { b -> if (lane == TRAY) b.hide(index) else lane.split(':').let { (zone, line) -> b.moveTo(index, BarZone.valueOf(zone), at, line.toInt()) } }
        repick(state.settings.value.preferences.customPlayerBar.normalised(), element)
    }

    EditorScaffold(PlayerEditorKind.BAR.title, session, back, preview = {
        val playback = previewPlayback(state)
        PartPicker(picked, { picked = it }, bar) {
            val glass = settings.preferences.surfaceStyle.isGlass && LocalSkin.current == ThemeSkin.STANDARD
            val face: @Composable () -> Unit = {
                PlayerBar(
                    playback, state, settings.preferences.progressBarStyle, false, settings.preferences.phone.playerBarStyle,
                    glass = glass, editing = bar, open = {},
                )
            }
            // Glass is the page behind it, frosted, which the shell has and this page does not: a pane of its tint stands in.
            if (glass) Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainer, shadowElevation = 8.dp, modifier = Modifier.padding(horizontal = 12.dp)) { face() }
            else face()
        }
    }) {
        EditorOnSwitch(t("Use my own player bar"), bar.on) { on -> session.edit(null, switch = true) { it.copy(on = on) } }
        Presets(CustomPlayerBar.PRESETS.filter { it.shownOn(phone = true) }) { preset -> session.edit(null) { preset.value }; picked = null }
        SectionTitle(t("Parts"), t("Hold a part and drag it from the tray onto the bar -- the seek bar too -- or between places and rows. Tap one to change it."))
        DragBoard(
            lanes = listOf(BoardLane(TRAY, t("Not shown -- drag onto the bar"), bar.hidden.filter { it.value.element.availableOn(phone = true) }.map { (i, it) -> BoardChip(i, it.element.displayName, barGlyph(it.element)) })) +
                (0 until bar.boardLines).flatMap { line ->
                    BarZone.entries.map { zone ->
                        BoardLane("${zone.name}:$line", if (line == 0) zone.displayName else t("{0}, row {1}", zone.displayName, line + 1), bar.placed(zone, line).map { (i, it) -> BoardChip(i, it.element.displayName, barGlyph(it.element)) }, vertical = true, group = line)
                    }
                },
            picked = picked,
            pick = { picked = it },
            drop = ::drop,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
            SkinnedTextButton({ session.edit(null) { it.add(BarElement.SPACER, BarZone.START) } }) { Text(t("+ Space"), fontSize = 12.sp) }
            SkinnedTextButton({ session.edit(null) { it.add(BarElement.DIVIDER, BarZone.START) } }) { Text(t("+ Divider"), fontSize = 12.sp) }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        if (item != null && picked != null) {
            val index = picked!!
            Inspector(item.element.displayName, item, barPartOptions(item.element), { key, f -> session.edit("$index:$key") { it.with(index, f) } }, done = { picked = null }) {
                SkinnedTextButton({ session.edit(null) { it.hide(index) }; picked = null }) { Text(if (item.element.repeatable) t("Take out") else t("Put away"), fontSize = 12.sp) }
            }
        } else {
            Inspector(t("The whole bar"), bar, playerBarOptions(), { key, f -> session.edit(key, change = f) })
        }
        val style = settings.preferences.phone.playerBarStyle
        SkinnedTextButton({ session.edit(null) { CustomPlayerBar.of(style) }; picked = null }, Modifier.padding(top = 10.dp)) { Text(t("Start again from the bar I use now ({0})", style.displayName), fontSize = 12.sp) }
    }
}

@Composable
private fun NowPlayingEditor(state: AppState, back: () -> Unit) {
    val settings by state.settings.collectAsStateWithLifecycle()
    val layout = settings.preferences.customNowPlaying.normalised()
    val session = remember { EditorSession({ state.settings.value.preferences.customNowPlaying.normalised() }, { change -> state.editNowPlaying { change(this) } }) { it.copy(on = true) } }
    var picked by remember { mutableStateOf<Int?>(null) }
    val item = picked?.let { layout.blocks.getOrNull(it) }
    fun drop(index: Int, lane: String, at: Int) {
        val block = layout.blocks.getOrNull(index)?.block
        session.edit(null) { l -> if (lane == TRAY) l.hide(index) else l.moveTo(index, NowPlayingZone.valueOf(lane), at) }
        val after = state.settings.value.preferences.customNowPlaying.normalised()
        picked = block?.takeIf { !it.repeatable }?.let { b -> after.blocks.indexOfFirst { it.block == b }.takeIf { it >= 0 } }
    }

    EditorScaffold(PlayerEditorKind.NOW_PLAYING.title, session, back, preview = { NowPlayingPreview(state, settings, layout, picked) { picked = it } }, previewBeside = true) {
        EditorOnSwitch(t("Use my own Now playing"), layout.on) { on -> session.edit(null, switch = true) { it.copy(on = on) } }
        Presets(CustomNowPlaying.PRESETS.filter { it.shownOn(phone = true) }) { preset -> session.edit(null) { preset.value }; picked = null }
        SectionTitle(t("Blocks"), t("Laid out like the screen: hold a block and drag it into the top, a column or the foot. Tap one to change it. On a phone held upright the places stack, top to bottom."))
        fun lane(zone: NowPlayingZone, title: String, group: Int? = null) =
            BoardLane(zone.name, title, layout.placed(zone).map { (i, it) -> BoardChip(i, it.block.displayName, blockGlyph(it.block)) }, vertical = true, group = group)
        DragBoard(
            lanes = listOf(
                BoardLane(TRAY, t("Not shown -- drag onto the screen"), layout.hidden.filter { it.value.block.availableOn(phone = true) }.map { (i, it) -> BoardChip(i, it.block.displayName, blockGlyph(it.block)) }),
                lane(NowPlayingZone.TOP, t("Across the top")),
                lane(NowPlayingZone.LEFT, t("Left"), 0), lane(NowPlayingZone.MIDDLE, t("Middle"), 0), lane(NowPlayingZone.RIGHT, t("Right"), 0),
                lane(NowPlayingZone.BOTTOM, t("Across the foot")),
            ),
            picked = picked,
            pick = { picked = it },
            drop = ::drop,
        )
        SkinnedTextButton({ session.edit(null) { it.add(NowPlayingBlock.SPACER) } }, Modifier.padding(vertical = 6.dp)) { Text(t("+ Space"), fontSize = 12.sp) }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        if (item != null && picked != null) {
            val index = picked!!
            Inspector(item.block.displayName, item, nowPlayingBlockOptions(item.block), { key, f -> session.edit("$index:$key") { it.with(index, f) } }, done = { picked = null }) {
                SkinnedTextButton({ session.edit(null) { it.hide(index) }; picked = null }) { Text(if (item.block.repeatable) t("Take out") else t("Put away"), fontSize = 12.sp) }
            }
        } else {
            Inspector(t("The whole screen"), layout, nowPlayingOptions(desktop = false), { key, f -> session.edit(key, change = f) })
        }
        SkinnedTextButton({ session.edit(null) { CustomNowPlaying(on = true).normalised() }; picked = null }, Modifier.padding(top = 10.dp)) { Text(t("Start again from Like today"), fontSize = 12.sp) }
    }
}

/** Below this height, in dp, the editor stops keeping the preview above the options. */
private const val SHORT_SCREEN = 500
private const val TRAY = "tray"

/** The page: its title, undo and redo, the preview kept in sight, and what scrolls under it. */
@Composable
private fun <T> EditorScaffold(
    title: String, session: EditorSession<T>, back: () -> Unit,
    preview: @Composable () -> Unit, previewBeside: Boolean = false, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    @Suppress("UNUSED_VARIABLE") val changes = session.version // read, so undo and redo follow the history
    val scroll = rememberScrollState()
    val viewport = remember { mutableStateOf(Rect.Zero) }
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(back) { Icon(Glyph.ARROW_BACK.image, t("Back")) }
                Text(title, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                IconButton(session::undo, enabled = session.history.canUndo) { Icon(Glyph.UNDO.image, t("Undo")) }
                IconButton(session::redo, enabled = session.history.canRedo) { Icon(Glyph.REDO.image, t("Redo")) }
            }
            // On a screen wider than tall Now playing's preview goes beside the options; on a short one (a phone on its
            // side) the bar's, with no height to keep it in sight, scrolls away, the real bar below showing each change.
            val screen = LocalConfiguration.current
            val short = screen.screenHeightDp < SHORT_SCREEN
            val beside = previewBeside && screen.screenWidthDp > screen.screenHeightDp
            val shownPreview = @Composable { modifier: Modifier ->
                Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .35f)).padding(vertical = 14.dp), contentAlignment = Alignment.Center) { preview() }
            }
            Row(Modifier.weight(1f).fillMaxWidth()) {
                if (beside) shownPreview(Modifier.weight(.45f).fillMaxHeight())
                Column(Modifier.weight(if (beside) .55f else 1f).fillMaxHeight()) {
                    if (!short && !beside) shownPreview(Modifier.fillMaxWidth())
                    CompositionLocalProvider(LocalBoardScroll provides BoardScroll(scroll, viewport)) {
                        Column(
                            Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { viewport.value = it.boundsInRoot() }
                                .verticalScroll(scroll).windowInsetsPadding(WindowInsets.navigationBars).padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            if (short && !beside) shownPreview(Modifier.fillMaxWidth().padding(bottom = 10.dp))
                            content()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorOnSwitch(title: String, on: Boolean, turn: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(if (on) t("In use. Changing anything here keeps it in use.") else t("Off: changing anything here turns it on."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
        Switch(on, turn)
    }
}

@Composable
private fun SectionTitle(title: String, about: String) {
    Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
    Text(about, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(bottom = 6.dp))
}

@Composable
private fun <T> Presets(presets: List<EditorPreset<T>>, use: (EditorPreset<T>) -> Unit) {
    SectionTitle(t("Start from"), t("A ready-made one to change from."))
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        presets.forEach { preset ->
            Surface(
                onClick = { use(preset) }, shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f), modifier = Modifier.width(150.dp),
            ) {
                Column(Modifier.padding(10.dp)) {
                    Text(preset.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(preset.about, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2)
                }
            }
        }
    }
}

/**
 * [content], the real bar or Now playing, under a layer that takes every tap for itself: a tap picks the part under
 * it, the smallest where parts hold others, and the part picked is outlined. Nothing in the preview is pressed.
 */
@Composable
private fun PartPicker(picked: Int?, pick: (Int?) -> Unit, keyedOn: Any, content: @Composable () -> Unit) {
    val parts = remember(keyedOn) { mutableStateMapOf<Int, Rect>() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val outline = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxWidth().onGloballyPositioned { origin = it.positionInRoot() }, contentAlignment = Alignment.Center) {
        CompositionLocalProvider(LocalEditorParts provides { index, rect -> parts[index] = rect }) { content() }
        Box(
            Modifier.matchParentSize()
                .pointerInput(Unit) {
                    detectTapGestures { at ->
                        val root = origin + at
                        pick(parts.entries.filter { it.value.contains(root) }.minByOrNull { it.value.width * it.value.height }?.key)
                    }
                }
                .drawWithContent {
                    drawContent()
                    val rect = picked?.let { parts[it] } ?: return@drawWithContent
                    drawRoundRect(outline, topLeft = rect.topLeft - origin, size = rect.size, cornerRadius = CornerRadius(8.dp.toPx()), style = Stroke(2.dp.toPx()))
                },
        )
    }
}

/** Now playing at the phone's own size, made small: the very layout, so every block sits where it will. */
@Composable
private fun NowPlayingPreview(state: AppState, settings: SettingsState, layout: CustomNowPlaying, picked: Int?, pick: (Int?) -> Unit) {
    val configuration = LocalConfiguration.current
    val width = configuration.screenWidthDp.dp
    val height = configuration.screenHeightDp.dp
    // Smaller on a short phone, so the options under it keep about 260 dp beside the bars and the top bar; on a
    // screen wider than tall it sits beside the options, so only the bars and the top bar take height from it.
    val taken = if (configuration.screenWidthDp > configuration.screenHeightDp) 230.dp else 520.dp
    val scale = ((height - taken) / height).coerceIn(.25f, .42f)
    val playback = previewPlayback(state)
    val track = playback.track ?: SAMPLE
    val lyrics by state.lyrics.collectAsStateWithLifecycle()
    val haptics = rememberHaptics(state)
    val screen = NowPlaying(
        state = state, track = track, playback = playback, queue = state.playerQueue(), settings = settings, lyrics = lyrics,
        hidden = settings.preferences.phone.hiddenPlayerButtons, haptics = haptics, onSpotify = false, showLyrics = false,
        toggleLyrics = {}, openQueue = {}, close = {}, shown = settings.preferences.phone.shownPlayerButtons,
    )
    Box(
        Modifier.size(width * scale, height * scale).clip(RoundedCornerShape(14.dp))
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(14.dp)),
    ) {
        PartPicker(picked, pick, layout) {
            Box(
                Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).requiredSize(width, height)
                    .graphicsLayer { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, 0f) },
            ) {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize()) {
                        if (!CustomNowPlayingBackground(layout, track)) {
                            if (drawsBlurredCover(settings.preferences, settings.preferences.phone.nowPlayingLayout, track.artworkUrl != null)) AmbientBackdrop(track.artworkUrl)
                        }
                        CustomNowPlayingLayout(screen, layout)
                    }
                }
            }
        }
    }
}

/** The page's scrolling under the preview, and where on screen it shows, for the board to scroll while a part is held. */
private class BoardScroll(val state: ScrollState, val viewport: State<Rect>)

private val LocalBoardScroll = staticCompositionLocalOf<BoardScroll?> { null }

/** A part as the board shows it. */
private class BoardChip(val index: Int, val label: String, val glyph: Glyph)

/** A row of parts parts can be dragged into: a place on the bar, the screen's column, or the tray. */
/** Lanes sharing a [group] stand side by side: the bar's places on one row, the screen's columns. */
private class BoardLane(val key: String, val title: String, val chips: List<BoardChip>, val vertical: Boolean = false, val group: Int? = null)

/**
 * The parts, by where they are: held, a part follows the finger and lands where it is let go -- before the part it is
 * let go over, or at the end -- in whichever lane it is over. Drawn small beside the finger while it moves; the part
 * itself waits, faded, where it was.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DragBoard(lanes: List<BoardLane>, picked: Int?, pick: (Int) -> Unit, drop: (Int, String, Int) -> Unit) {
    // Each chip's layout, live, so a place asked for is where the chip is now and never where it was a move ago.
    val chips = remember { mutableMapOf<Int, LayoutCoordinates>() }
    // Not clipped: a chip scrolled out of sight while held still says where it really is.
    fun rectOf(index: Int) = chips[index]?.takeIf { it.isAttached }?.let { Rect(it.positionInRoot(), it.size.toSize()) }
    val laneRects = remember { mutableStateMapOf<String, Rect>() }
    var held by remember { mutableStateOf<BoardChip?>(null) }
    var finger by remember { mutableStateOf(Offset.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val haptics = LocalHapticFeedback.current
    val over = held?.let { laneRects.entries.firstOrNull { it.value.contains(finger) }?.key }

    // The drag handlers outlive a recomposition (they are keyed on the chip), so they read the board as it is now.
    val lanesNow by rememberUpdatedState(lanes)
    val dropNow by rememberUpdatedState(drop)

    // Held near the top or the bottom of what shows, the page scrolls: the preview leaves too little room for the
    // screen's blocks and the tray to show at once. Faster the nearer the edge.
    val autoScroll = LocalBoardScroll.current
    val density = LocalDensity.current
    LaunchedEffect(held != null) {
        if (held == null || autoScroll == null) return@LaunchedEffect
        val widest = with(density) { 72.dp.toPx() }
        val fastest = with(density) { 14.dp.toPx() }
        // Not until the finger has moved off: a part picked up near an edge would otherwise set the page running.
        val start = finger
        val off = with(density) { 24.dp.toPx() }
        while ((finger - start).getDistance() < off) withFrameNanos { }
        while (true) {
            val view = autoScroll.viewport.value
            // A quarter of a short page at most (a phone on its side), so its middle still holds still.
            val edge = widest.coerceAtMost(view.height / 4).coerceAtLeast(1f)
            val into = when {
                finger.y > view.bottom - edge -> (finger.y - (view.bottom - edge)) / edge
                finger.y < view.top + edge -> -((view.top + edge) - finger.y) / edge
                else -> 0f
            }.coerceIn(-1f, 1f)
            if (into != 0f) autoScroll.state.scrollBy(into * fastest)
            withFrameNanos { }
        }
    }

    fun letGo() {
        val chip = held ?: return
        held = null
        val lane = lanesNow.firstOrNull { laneRects[it.key]?.contains(finger) == true } ?: return
        val others = lane.chips.filter { it.index != chip.index }.mapNotNull { c -> rectOf(c.index) }
        val at = others.count { r ->
            if (lane.vertical) r.center.y < finger.y
            else r.bottom < finger.y || (abs(r.center.y - finger.y) < r.height / 2 && r.center.x < finger.x)
        }
        dropNow(chip.index, lane.key, at)
    }

    Box(Modifier.fillMaxWidth().onGloballyPositioned { origin = it.positionInRoot() }) {
        // Neighbouring lanes of one group share a row.
        val runs = lanes.fold(mutableListOf<MutableList<BoardLane>>()) { runs, lane ->
            if (lane.group != null && runs.lastOrNull()?.last()?.group == lane.group) runs.last().add(lane) else runs.add(mutableListOf(lane))
            runs
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            runs.forEach { run ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            run.forEach { lane ->
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(lane.title, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val lit = over == lane.key
                val laneModifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    .onGloballyPositioned { laneRects[lane.key] = it.boundsInRoot() }
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (lane.key == TRAY) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .25f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f))
                    .border(BorderStroke(if (lit) 2.dp else 1.dp, if (lit) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant), RoundedCornerShape(12.dp))
                    .padding(8.dp)
                val chip: @Composable (BoardChip) -> Unit = { c ->
                    Chip(
                        c, picked == c.index, held?.index == c.index,
                        Modifier
                            .onGloballyPositioned { chips[c.index] = it }
                            .pointerInput(c.index, lane.key) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { at ->
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        held = c
                                        finger = rectOf(c.index)?.topLeft?.plus(at) ?: at
                                    },
                                    onDrag = { change, _ -> change.consume(); finger = rectOf(c.index)?.topLeft?.plus(change.position) ?: finger },
                                    onDragEnd = ::letGo,
                                    onDragCancel = { held = null },
                                )
                            }
                            .clickable { pick(c.index) },
                    )
                }
                if (lane.vertical) {
                    Column(laneModifier, verticalArrangement = Arrangement.spacedBy(6.dp)) { lane.chips.forEach { key(it.index) { chip(it) } } ; if (lane.chips.isEmpty()) EmptyLane() }
                } else {
                    FlowRow(laneModifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        lane.chips.forEach { key(it.index) { chip(it) } }
                        if (lane.chips.isEmpty()) EmptyLane()
                    }
                }
            }
            }
            }
            }
        }
        held?.let { chip ->
            val density = LocalDensity.current
            Box(Modifier.offset { (finger - origin - Offset(with(density) { 40.dp.toPx() }, with(density) { 36.dp.toPx() })).round() }) {
                Chip(chip, picked = true, faded = false, modifier = Modifier.graphicsLayer { scaleX = 1.08f; scaleY = 1.08f; shadowElevation = 12f })
            }
        }
    }
}

private fun Offset.round() = IntOffset(x.roundToInt(), y.roundToInt())

@Composable
private fun EmptyLane() = Text(t("Drop parts here"), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(8.dp))

@Composable
private fun Chip(chip: BoardChip, picked: Boolean, faded: Boolean, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        contentColor = if (picked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.alpha(if (faded) .35f else 1f),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Glyph.DRAG_INDICATOR.image, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(4.dp))
            Icon(chip.glyph.image, null, Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            // One line, cut short in a narrow column, rather than broken mid-word.
            Text(chip.label, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** What can be changed about [value], under its name. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Inspector(
    title: String, value: T, options: List<EditorOption<T>>, change: (String, (T) -> T) -> Unit, // as a change, so changes in one frame build on each other
    done: (() -> Unit)? = null, actions: @Composable () -> Unit = {},
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        actions()
        done?.let { SkinnedTextButton(it) { Text(t("Done"), fontSize = 12.sp) } }
    }
    if (options.none { it.shownFor(value) }) Text(t("Nothing to change about this one but where it goes."), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
    options.filter { it.shownFor(value) }.forEach { option ->
        Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            when (option) {
                is ChoiceOption -> {
                    OptionName(option.name)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        option.labels.forEachIndexed { i, label ->
                            SkinnedFilterChip(selected = option.chosen(value) == i, onClick = { change(option.key) { option.pick(it, i) } }, label = { Text(label, fontSize = 11.sp) })
                        }
                    }
                }
                is NumberOption -> {
                    val now = option.get(value)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OptionName(option.name, Modifier.weight(1f))
                        Text(if (now == null) "" else "$now ${option.unit}".trim(), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    option.auto?.let { auto ->
                        SkinnedFilterChip(selected = now == null, onClick = { change(option.key) { option.set(it, if (option.get(it) == null) option.fallback else null) } }, label = { Text(auto, fontSize = 11.sp) })
                    }
                    if (now != null) {
                        Slider(
                            now.toFloat(), { v -> change(option.key) { option.set(it, v.roundToInt()) } },
                            valueRange = option.range.first.toFloat()..option.range.last.toFloat(),
                        )
                    }
                }
                is ToggleOption -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        OptionName(option.name)
                        Text(option.about, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                    }
                    Switch(option.get(value), { on -> change(option.key) { option.set(it, on) } })
                }
                is ColourOption -> {
                    OptionName(option.name)
                    ColourChoice(option.get(value)) { argb -> change(option.key) { option.set(it, argb) } }
                }
            }
        }
    }
}

@Composable
private fun OptionName(name: String, modifier: Modifier = Modifier) = Text(name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = modifier.padding(bottom = 4.dp))

/** The swatches, and any colour at all behind the last. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColourChoice(current: Long, pick: (Long) -> Unit) {
    var any by remember { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        EDITOR_SWATCHES.forEach { argb ->
            val chosen = argb == current
            Box(
                Modifier.size(30.dp).clip(CircleShape).background(Color(argb))
                    .border(if (chosen) 3.dp else 1.dp, if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    .clickable { pick(argb) },
            )
        }
        SkinnedFilterChip(selected = any, onClick = { any = !any }, label = { Text(t("Any colour"), fontSize = 11.sp) })
    }
    if (any) AccentPicker(current, pick)
}

private fun barGlyph(element: BarElement): Glyph = when (element) {
    BarElement.COVER -> Glyph.ALBUM
    BarElement.TITLE -> Glyph.TEXT_FIELDS
    BarElement.LIKE -> Glyph.FAVORITE_BORDER
    BarElement.SHUFFLE -> Glyph.SHUFFLE
    BarElement.PREVIOUS -> Glyph.SKIP_PREVIOUS
    BarElement.PLAY -> Glyph.PLAY_ARROW
    BarElement.NEXT -> Glyph.SKIP_NEXT
    BarElement.REPEAT -> Glyph.REPEAT
    BarElement.TIME -> Glyph.HISTORY
    BarElement.VOLUME -> Glyph.VOLUME_UP
    BarElement.LYRICS -> Glyph.LYRICS
    BarElement.QUEUE -> Glyph.QUEUE_MUSIC
    BarElement.DEVICES -> Glyph.DEVICES
    BarElement.VISUALISER -> Glyph.GRAPHIC_EQ
    BarElement.SPEED -> Glyph.SPEED
    BarElement.SLEEP -> Glyph.BEDTIME
    BarElement.SEEK -> Glyph.TUNE
    BarElement.STOP -> Glyph.STOP
    BarElement.ADD -> Glyph.PLAYLIST_ADD
    BarElement.MENU -> Glyph.MORE_VERT
    BarElement.CLOCK -> Glyph.HISTORY
    BarElement.BACK_10 -> Glyph.REPLAY_10
    BarElement.FORWARD_10 -> Glyph.FORWARD_10
    BarElement.HOME -> Glyph.HOME
    BarElement.SPACER -> Glyph.VIEW_COLUMN
    BarElement.DIVIDER -> Glyph.MORE_VERT
}

private fun blockGlyph(block: NowPlayingBlock): Glyph = when (block) {
    NowPlayingBlock.COVER -> Glyph.ALBUM
    NowPlayingBlock.TITLE -> Glyph.TEXT_FIELDS
    NowPlayingBlock.SEEKBAR -> Glyph.TUNE
    NowPlayingBlock.CONTROLS -> Glyph.PLAY_CIRCLE
    NowPlayingBlock.TOOLS -> Glyph.MORE_VERT
    NowPlayingBlock.LYRICS -> Glyph.LYRICS
    NowPlayingBlock.UP_NEXT -> Glyph.SKIP_NEXT
    NowPlayingBlock.VISUALISER -> Glyph.GRAPHIC_EQ
    NowPlayingBlock.ARTIST -> Glyph.PERSON_ADD
    NowPlayingBlock.INFO -> Glyph.LIBRARY_MUSIC
    NowPlayingBlock.QUEUE -> Glyph.QUEUE_MUSIC
    NowPlayingBlock.VOLUME -> Glyph.VOLUME_UP
    NowPlayingBlock.LIKE -> Glyph.FAVORITE_BORDER
    NowPlayingBlock.SPACER -> Glyph.VIEW_COLUMN
}
