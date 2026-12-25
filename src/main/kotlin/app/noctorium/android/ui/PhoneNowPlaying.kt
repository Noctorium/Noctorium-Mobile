package app.noctorium.android.ui

import app.noctorium.language.t
import app.noctorium.settings.ButtonShape
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import app.noctorium.settings.VisualiserStyle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.clickable
import app.noctorium.connect.ConnectState
import app.noctorium.core.AppState
import app.noctorium.radio.isRadio
import app.noctorium.core.Destination
import app.noctorium.domain.Track
import app.noctorium.lyrics.LyricsUiState
import app.noctorium.playback.PlaybackState
import app.noctorium.playback.QueueState
import app.noctorium.playback.RepeatMode
import app.noctorium.settings.NoctoriumPreferences
import app.noctorium.settings.NowPlayingBackdrop
import app.noctorium.settings.VisualiserPlace
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.fillMaxHeight
import app.noctorium.settings.PhoneNowPlayingLayout
import app.noctorium.settings.PlayerButton
import app.noctorium.settings.nowPlayingBackdrop
import app.noctorium.settings.ProgressBarStyle
import app.noctorium.settings.SeekBar
import app.noctorium.settings.SettingsState
import app.noctorium.settings.ThemeSkin
import app.noctorium.settings.TimeDisplay
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import coil.compose.AsyncImage
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * One track, filling the screen.
 *
 * The desktop shows this beside everything else; a phone has no beside. So it comes up over the whole
 * interface and goes away again, which is also why the only way out is the chevron rather than a tab —
 * leaving by tapping something else would lose the track you were looking at.
 *
 * How it is arranged is the listener's choice of [PhoneNowPlayingLayout]. Every layout is made of the same
 * parts below -- the bar along the top, the track, the seek bar, the controls and the tools -- so each has
 * every button the others have, and a button added to one is added to all of them.
 */
@Composable
internal fun NowPlayingScreen(state: AppState, openConnect: () -> Unit = {}, close: () -> Unit) {
    // What the player shows: this phone's song, or the driven device's while this phone is its remote control.
    // A queue kept from the last session shows its song here too, paused, until play picks it up.
    val playback = state.playerPlayback()
    val queue = state.playerQueue()
    val connect = state.connectNow()
    val lyrics by state.lyrics.collectAsStateWithLifecycle()
    val settings by state.settings.collectAsStateWithLifecycle()
    val track = playback.track ?: return
    val layout = settings.preferences.phone.nowPlayingLayout

    val hidden = settings.preferences.phone.hiddenPlayerButtons
    var lyricsAsked by remember { mutableStateOf(lyricsFromBar.value.also { lyricsFromBar.value = false }) }
    val showLyrics = lyricsShown(layout, lyricsAsked, button = showsPlayerButton(hidden, PlayerButton.LYRICS))
    val haptics = rememberHaptics(state)
    // The queue, opened over the song from its button and closed again by back or its own close, so a look
    // at what is next never costs the screen it was looked at from.
    var queueOpen by remember { mutableStateOf(false) }
    var queueSheetOpen by remember { mutableStateOf(false) }
    var soundOpen by remember { mutableStateOf(false) }

    // Lyrics are fetched only when asked for. Eight providers get queried, and doing that for a track
    // nobody is reading along to is somebody's data spent on nothing.
    LaunchedEffect(track.queueKey, showLyrics) {
        if (showLyrics) state.loadLyrics(track)
    }

    val screen = NowPlaying(
        state = state,
        track = track,
        playback = playback,
        queue = queue,
        settings = settings,
        lyrics = lyrics,
        hidden = hidden,
        shown = settings.preferences.phone.shownPlayerButtons,
        haptics = haptics,
        // Not while the song is another device's, which plays it however that device does.
        onSpotify = connect.target == null && playsOnSpotify(track, settings.spotify),
        showLyrics = showLyrics,
        toggleLyrics = { lyricsAsked = !lyricsAsked },
        openQueue = { queueOpen = true },
        close = close,
        openQueueSheet = { queueSheetOpen = true },
        connect = connect,
        openConnect = openConnect,
        openSound = { soundOpen = true },
    )
    val custom = settings.preferences.customNowPlaying.takeIf { it.on }?.normalised()
    val laidOut: @Composable () -> Unit = {
        if (custom != null) CustomNowPlayingLayout(screen, custom)
        else when (layout) {
            PhoneNowPlayingLayout.CLASSIC -> ClassicNowPlaying(screen, old = false)
            PhoneNowPlayingLayout.OLD_CLASSIC -> ClassicNowPlaying(screen, old = true)
            PhoneNowPlayingLayout.FULL_COVER -> FullCoverNowPlaying(screen)
            PhoneNowPlayingLayout.RECORD -> RecordNowPlaying(screen)
            PhoneNowPlayingLayout.COVER_FLOW -> CoverFlowNowPlaying(screen)
            PhoneNowPlayingLayout.SING_ALONG -> SingAlongNowPlaying(screen)
            PhoneNowPlayingLayout.BIG_TYPE -> BigTypeNowPlaying(screen)
            PhoneNowPlayingLayout.PLAYLIST -> PlaylistNowPlaying(screen)
        }
    }
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
      Box(Modifier.fillMaxSize()) {
        if (LocalSkin.current == ThemeSkin.STANDARD) {
            // The cover blurred behind it all, or the page as it is -- with its light, on a Glow theme.
            val backdrop = settings.preferences.nowPlayingBackdrop
            // A Now playing of one's own may have a background of its own as well.
            if (custom == null || !CustomNowPlayingBackground(custom, track)) when {
                backdrop.moving -> PhoneMovingBackdrop(track, backdrop, state, settings.preferences.visualiser)
                drawsBlurredCover(settings.preferences, layout, track.artworkUrl != null) -> AmbientBackdrop(track.artworkUrl)
                else -> PageGlowLayer()
            }
            // Behind everything: the sound large and soft across the foot of the screen.
            if (settings.preferences.visualiserPlace == VisualiserPlace.BEHIND) {
                Visualiser(state, settings.preferences.visualiser, Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(.55f).alpha(.3f))
            }
            laidOut()
        } else {
            /*
             * The Windows themes put Now playing in a window, standing on the desktop -- 98's teal, Noctorium
             * 98's night sky or XP's hill -- or on the wash of the cover when the backdrop is on, with the
             * desktop's taskbar under it. The window's close button and its minimise both send it back down
             * to the bar, which is where a minimised window went, and so does its button on the taskbar; the
             * start button goes Home. The buttons the bar along the top had are on the window's toolbar.
             */
            if (settings.preferences.nowPlayingBackdrop != NowPlayingBackdrop.PLAIN) AmbientBackdrop(track.artworkUrl) else SkinDesktop()
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars))) {
                SkinWindow(
                    title = t("Now Playing"),
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                    close = close,
                    minimise = close,
                    toolbar = { NowPlayingToolbar(screen) },
                ) {
                    // Cut to the window, as a window's contents were: the cover flow's outer covers would
                    // otherwise spill over its frame onto the desktop.
                    Box(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
                        CompositionLocalProvider(LocalInSkinWindow provides true) { laidOut() }
                    }
                }
                TaskbarStrip {
                    StartButton(pressed = false, named = true, description = t("Home")) {
                        state.navigate(Destination.HOME)
                        close()
                    }
                    Spacer(Modifier.width(6.dp))
                    TaskbarButton(chosen = true, description = t("Now Playing"), modifier = Modifier.weight(1f), onClick = close) { ink ->
                        WindowIcon(16.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(t("Now Playing"), color = ink, fontSize = 12.sp, maxLines = 1, modifier = Modifier.weight(1f))
                    }
                    // The tray holds only the clock here, so it goes with it.
                    if (settings.preferences.taskbarClock) {
                        Spacer(Modifier.width(6.dp))
                        Tray { ink -> TrayClock(ink, state) }
                    }
                }
            }
        }
        QueueOverNowPlaying(queueOpen, state) { queueOpen = false }
        QueueSheetOverNowPlaying(queueSheetOpen, playback, state) { queueSheetOpen = false }
        SoundOverNowPlaying(soundOpen, state, settings.preferences.visualiser) { soundOpen = false }
      }
    }
}

/**
 * Whether the now playing screen draws the cover, blurred, behind [layout]: as core's [nowPlayingBackdrop] has it,
 * which is never with the ambient backdrop switched off, and on a Glow theme only when the blurred cover was asked
 * for on the desktop -- that theme's own light is its backdrop otherwise -- and never behind the full cover, which is
 * its own backdrop, nor with no cover to blur. Where it does not, the page shows, glow and all.
 */
internal fun drawsBlurredCover(preferences: NoctoriumPreferences, layout: PhoneNowPlayingLayout, hasCover: Boolean): Boolean =
    hasCover && layout != PhoneNowPlayingLayout.FULL_COVER && preferences.nowPlayingBackdrop != NowPlayingBackdrop.PLAIN && !preferences.nowPlayingBackdrop.moving

/**
 * Whether [layout] shows the lyrics, [asked] being whether they have been asked for -- by the lyrics button, or the
 * Playlist layout's tab -- and [button] whether the lyrics button is on the screen at all.
 *
 * A hidden lyrics button closes the lyrics too, or they would be open with no way of closing them. Sing along is the
 * one layout that opens on the lyrics, and there the button puts the cover in their place. The Playlist layout has a
 * tab for them beside the queue's, which opens and closes them whether or not the button is there.
 */
internal fun lyricsShown(layout: PhoneNowPlayingLayout, asked: Boolean, button: Boolean): Boolean = when (layout) {
    PhoneNowPlayingLayout.SING_ALONG -> !(asked && button)
    PhoneNowPlayingLayout.PLAYLIST -> asked
    else -> asked && button
}

/**
 * The queue over the song, from the queue button: the Queue tab's own screen, sliding up over Now playing and
 * back down again, so what is next can be looked at and changed without losing the song's screen. Back closes
 * it before it closes Now playing.
 */
@Composable
private fun QueueOverNowPlaying(open: Boolean, state: AppState, close: () -> Unit) {
    BackHandler(enabled = open, onBack = close)
    val moving = LocalMotion.current
    AnimatedVisibility(
        visible = open,
        enter = if (moving) slideInVertically(tween(MotionTiming.STANDARD, easing = FastOutSlowInEasing)) { it } else EnterTransition.None,
        exit = if (moving) slideOutVertically(tween(MotionTiming.STANDARD, easing = FastOutSlowInEasing)) { it } else ExitTransition.None,
    ) {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            // Nothing floats over it here -- no player bar, no tabs -- so the list needs no room kept for them.
            CompositionLocalProvider(LocalChromeInsets provides ChromeInsets()) {
                Box(Modifier.fillMaxSize().pageGlow().windowInsetsPadding(WindowInsets.navigationBars)) {
                    QueueScreen(state, overNowPlaying = true, close = close)
                }
            }
        }
    }
}

/**
 * The queue from a swipe up: the song shrinks to a small player along the top, and the queue comes up under it as a
 * sheet. A swipe down on the small player or the sheet's handle, or on the list once it is at its first song, puts it
 * away again, and so does back.
 */
@Composable
private fun QueueSheetOverNowPlaying(open: Boolean, playback: PlaybackState, state: AppState, close: () -> Unit) {
    BackHandler(enabled = open, onBack = close)
    val moving = LocalMotion.current
    AnimatedVisibility(
        visible = open,
        enter = if (moving) slideInVertically(tween(MotionTiming.STANDARD, easing = FastOutSlowInEasing)) { it } else EnterTransition.None,
        exit = if (moving) slideOutVertically(tween(MotionTiming.STANDARD, easing = FastOutSlowInEasing)) { it } else ExitTransition.None,
    ) {
        val shut = rememberUpdatedState(close)
        val pullToClose = with(androidx.compose.ui.platform.LocalDensity.current) { 96.dp.toPx() }
        // What the list could not scroll, pulling down at its top, closes the sheet once it adds up.
        val pull = remember {
            object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                var pulled = 0f
                override fun onPostScroll(
                    consumed: androidx.compose.ui.geometry.Offset,
                    available: androidx.compose.ui.geometry.Offset,
                    source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
                ): androidx.compose.ui.geometry.Offset {
                    if (source != androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput) return androidx.compose.ui.geometry.Offset.Zero
                    if (available.y <= 0f) { pulled = 0f; return androidx.compose.ui.geometry.Offset.Zero }
                    pulled += available.y
                    if (pulled > pullToClose) {
                        pulled = Float.NEGATIVE_INFINITY // once per pull
                        shut.value()
                    }
                    return available
                }

                override suspend fun onPostFling(consumed: androidx.compose.ui.unit.Velocity, available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
                    pulled = 0f
                    return androidx.compose.ui.unit.Velocity.Zero
                }
            }
        }
        val swipeDownCloses = Modifier.pointerInput(Unit) {
            var dragged = 0f
            detectVerticalDragGestures(onDragStart = { dragged = 0f }) { change, amount ->
                dragged += amount
                if (dragged > 48.dp.toPx()) {
                    change.consume()
                    dragged = Float.NEGATIVE_INFINITY
                    shut.value()
                }
            }
        }
        val track = playback.track
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
                if (track != null) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable(onClickLabel = t("Back to the song")) { shut.value() }
                            .then(swipeDownCloses)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Artwork(track.artworkUrl, 52.dp, corner = 6.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(track.title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                track.artistLine,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        PlayPauseButton(playback, state, size = 32.dp)
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                ) {
                    Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clickable(onClickLabel = t("Back to the song")) { shut.value() }
                                .then(swipeDownCloses)
                                .padding(top = 12.dp, bottom = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier
                                    .size(width = 36.dp, height = 4.dp)
                                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .5f), RoundedCornerShape(2.dp)),
                            )
                        }
                        CompositionLocalProvider(LocalChromeInsets provides ChromeInsets()) {
                            Box(Modifier.fillMaxSize().nestedScroll(pull)) {
                                QueueScreen(state, overNowPlaying = true, sheet = true, close = close)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Whether the now playing screen is inside a Windows skin's window, which has the bar along the top's work. */
private val LocalInSkinWindow = staticCompositionLocalOf { false }

/**
 * The bar along the top's buttons as a Windows toolbar under the window's title bar: what the window is
 * showing, then Connect, the sleep timer and the lyrics.
 */
@Composable
private fun NowPlayingToolbar(screen: NowPlaying) {
    val connect = screen.connect
    val sleepTimer by screen.state.sleepTimer.collectAsStateWithLifecycle()
    val hidden = screen.hidden
    Row(Modifier.fillMaxWidth().height(46.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (screen.showLyrics) t("Lyrics") else screen.track.provider.displayName,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        ToolsInOrder(TOP_TOOLS) { button ->
            when (button) {
                PlayerButton.DEVICES -> if (showsPlayerButton(hidden, PlayerButton.DEVICES, inUse = connect.target != null)) {
                    DevicesButton(screen.state, screen.haptics, screen.openConnect)
                }
                PlayerButton.SPEED -> Unit
                PlayerButton.SLEEP_TIMER -> if (showsPlayerButton(hidden, PlayerButton.SLEEP_TIMER, inUse = sleepTimer != null)) {
                    SleepTimerButton(screen.state, screen.haptics)
                }
                PlayerButton.LYRICS -> {
                    VisualiserButton(screen)
                    if (showsPlayerButton(hidden, PlayerButton.LYRICS)) {
                        IconButton(screen.toggleLyrics) {
                            Text(if (screen.showLyrics) "♪" else "Aa", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                else -> if (showsPlayerButton(hidden, PlayerButton.QUEUE)) {
                    IconButton(screen.openQueue) { Icon(Glyph.QUEUE_MUSIC.image, t("Queue")) }
                }
            }
        }
    }
}

/**
 * Everything the parts of the now playing screen are drawn from, gathered once for whichever layout is
 * drawing them, so no part reads the state a second time and disagrees with its neighbour.
 */
@Stable
internal class NowPlaying(
    val state: AppState,
    val track: Track,
    val playback: PlaybackState,
    val queue: QueueState,
    val settings: SettingsState,
    val lyrics: LyricsUiState,
    val hidden: Set<PlayerButton>,
    val haptics: Haptics,
    /** The song is playing in the account's own Spotify app rather than on this phone. */
    val onSpotify: Boolean,
    val showLyrics: Boolean,
    val toggleLyrics: () -> Unit,
    /** Opens the queue over the song. */
    val openQueue: () -> Unit,
    val close: () -> Unit,
    /** Opens the queue as a sheet under a small player, as a swipe up does. */
    val openQueueSheet: () -> Unit = openQueue,
    /** The opt-in buttons asked for, such as Stop: see [PlayerButton.optIn]. */
    val shown: Set<PlayerButton> = emptySet(),
    /** The devices, and which this phone is driving or is driven by: see [ConnectLine]. */
    val connect: ConnectState = ConnectState(),
    /** Opens the Connect tab, from the devices button's picker and from the line saying where the song is playing. */
    val openConnect: () -> Unit = {},
    /** Opens the visualiser over the song. */
    val openSound: () -> Unit = {},
) {
    /** Whether the song is another device's, this phone being its remote control. */
    val remote: Boolean get() = connect.target != null

    /** Back or forward by the double tap's step, from where the song is now, and never past either end. */
    fun jump(forward: Boolean) {
        val step = settings.preferences.phone.seekStepSeconds * 1_000L
        haptics.tick()
        state.seekTo(
            (playback.positionMs + if (forward) step else -step)
                .coerceIn(0L, playback.durationMs.coerceAtLeast(0L)),
        )
    }
}

/**
 * The cover, then the track, the seek bar and the controls.
 *
 * The default has the speed beside the sleep timer and the lyrics along the top, the like, the menu and the volume
 * spread under the controls, and no queue button: the queue is a swipe up from the foot. The [old] default, kept for
 * anyone who wants it, has the speed under the controls and the queue as a button along the top.
 */
@Composable
private fun ClassicNowPlaying(screen: NowPlaying, old: Boolean) {
    NowPlayingColumn(if (old) Modifier else Modifier.swipeUpForQueue(screen)) {
        NowPlayingTopBar(screen, speedOnTop = !old, queueButton = old)

        /*
         * fillMaxWidth is what makes the centring mean anything.
         *
         * A Column child is as wide as its content unless told otherwise, so this Box was exactly as
         * wide as the 300dp cover inside it and had nothing to centre it in. The Column then laid the
         * Box out at its default Start, and the cover sat hard against the left margin while the
         * title, the seek bar and the controls all ran the full width.
         */
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (screen.showLyrics) {
                LyricsPane(screen.lyrics, screen.playback.positionMs, screen.track, screen.state)
            } else {
                Box(Modifier.size(300.dp).seekOnDoubleTap(screen)) {
                    Artwork(
                        screen.track.artworkUrl,
                        300.dp,
                        // A percentage of the side, not a fixed radius, so Circle really is one.
                        corner = 300.dp * screen.settings.preferences.phone.artworkShape.cornerPercent / 100,
                    )
                }
            }
        }

        TrackHeading(screen)
        Spacer(Modifier.height(14.dp))
        NowPlayingSeekbar(screen)
        TransportRow(screen)
        ToolsRow(screen, speed = old, spread = !old)
        if (!old) UpNextHandle(screen)
    }
}

/**
 * The foot of the screen: a handle, which a swipe up -- or a tap -- opens into the queue.
 * Not there when the queue button is put away in the player's buttons, which is the listener saying no queue here.
 */
@Composable
private fun UpNextHandle(screen: NowPlaying) {
    if (!showsPlayerButton(screen.hidden, PlayerButton.QUEUE) || LocalInSkinWindow.current) return
    val open = rememberUpdatedState(screen.openQueueSheet)
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = t("Open the queue")) { open.value() }
            // Room round the bar for a thumb, now the bar is all there is.
            .padding(top = 12.dp, bottom = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(width = 36.dp, height = 4.dp)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = .5f), RoundedCornerShape(2.dp)),
        )
    }
}

/**
 * A swipe up anywhere on the player opens the queue. What scrolls or drags itself -- the lyrics, the seek bar --
 * takes its own swipes first, so this only gets the ones nothing under the finger wanted.
 */
@Composable
internal fun Modifier.swipeUpForQueue(screen: NowPlaying): Modifier {
    if (!showsPlayerButton(screen.hidden, PlayerButton.QUEUE) || LocalInSkinWindow.current) return this
    var dragged by remember { mutableStateOf(0f) }
    val open = rememberUpdatedState(screen.openQueueSheet)
    return pointerInput(Unit) {
        detectVerticalDragGestures(
            onDragStart = { dragged = 0f },
            onVerticalDrag = { change, amount ->
                dragged += amount
                if (dragged < -48.dp.toPx()) {
                    change.consume()
                    dragged = Float.POSITIVE_INFINITY // once per swipe
                    open.value()
                }
            },
        )
    }
}

/** The column every layout but the full cover is laid out in: clear of the system bars, with a margin each side. */
@Composable
internal fun NowPlayingColumn(modifier: Modifier = Modifier, horizontal: Dp = 24.dp, content: @Composable ColumnScope.() -> Unit) {
    // In a skin's window the window has taken the system bars already, and its frame is the margin.
    if (LocalInSkinWindow.current) {
        Column(modifier.fillMaxSize().padding(start = 16.dp, end = 16.dp, top = 8.dp), content = content)
        return
    }
    Column(
        modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars))
            .padding(horizontal = horizontal),
        content = content,
    )
}

/** The way down, what the screen is showing, and the buttons about the listening rather than the song. */
@Composable
internal fun NowPlayingTopBar(screen: NowPlaying, speedOnTop: Boolean = false, queueButton: Boolean = true) {
    // A skin's window has these on its title bar and its toolbar instead.
    if (LocalInSkinWindow.current) return
    val connect = screen.connect
    val sleepTimer by screen.state.sleepTimer.collectAsStateWithLifecycle()
    val hidden = screen.hidden
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(screen.close) { Icon(Glyph.EXPAND_MORE.image, t("Close")) }
        Spacer(Modifier.weight(1f))
        Text(
            if (screen.showLyrics) t("Lyrics") else t("Now playing"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
        )
        Spacer(Modifier.weight(1f))
        ToolsInOrder(TOP_TOOLS) { button ->
            when (button) {
                PlayerButton.DEVICES -> if (showsPlayerButton(hidden, PlayerButton.DEVICES, inUse = connect.target != null)) {
                    DevicesButton(screen.state, screen.haptics, screen.openConnect)
                }
                PlayerButton.SPEED -> if (speedOnTop) SpeedButtonFor(screen)
                PlayerButton.SLEEP_TIMER -> if (showsPlayerButton(hidden, PlayerButton.SLEEP_TIMER, inUse = sleepTimer != null)) {
                    SleepTimerButton(screen.state, screen.haptics)
                }
                PlayerButton.LYRICS -> {
                    VisualiserButton(screen)
                    if (showsPlayerButton(hidden, PlayerButton.LYRICS)) {
                        IconButton(screen.toggleLyrics) {
                            Text(if (screen.showLyrics) "♪" else "Aa", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                else -> if (queueButton && showsPlayerButton(hidden, PlayerButton.QUEUE)) {
                    IconButton(screen.openQueue) { Icon(Glyph.QUEUE_MUSIC.image, t("Queue")) }
                }
            }
        }
    }
}

/** The visualiser, large over the song, from its button: not for a song in Spotify's app, where nothing can be heard. */
@Composable
private fun VisualiserButton(screen: NowPlaying) {
    if (!screen.onSpotify && !screen.remote && screen.settings.preferences.visualiserPlace == VisualiserPlace.BUTTON) IconButton(screen.openSound) { Icon(Glyph.GRAPHIC_EQ.image, t("Visualiser")) }
}

/** The visualiser filling the screen, in the style chosen in Settings or Bars where that is off; a tap or back closes it. */
@Composable
private fun SoundOverNowPlaying(open: Boolean, state: AppState, style: VisualiserStyle, close: () -> Unit) {
    DisposableEffect(open) {
        state.setVisualiserOpen(open)
        onDispose { state.setVisualiserOpen(false) }
    }
    if (!open) return
    BackHandler(onBack = close)
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f)).clickable(onClick = close),
        contentAlignment = Alignment.Center,
    ) {
        Visualiser(state, style.orBars(), Modifier.fillMaxWidth(0.86f).aspectRatio(1f))
    }
}

/**
 * The speed button, where it belongs: not for a song Spotify is playing, which plays at Spotify's own speed whatever
 * is set here, and put away only while the speed is normal, so a song is never quietly playing fast with no button to
 * say so. Nor for another device's song: the speed is this phone's, and goes with the music nowhere.
 */
@Composable
private fun SpeedButtonFor(screen: NowPlaying, modifier: Modifier = Modifier) {
    val speed = screen.settings.preferences.playbackSpeed
    if (!screen.onSpotify && !screen.remote && showsPlayerButton(screen.hidden, PlayerButton.SPEED, inUse = speed != 1f)) {
        SpeedButton(speed, screen.state, modifier)
    }
}

/**
 * Double tapping the left or right of whatever this is on jumps back or forward.
 *
 * The alternative on a phone is dragging a seek bar three hundred pixels wide across a whole track, which
 * cannot express ten seconds. The current position is read through rememberUpdatedState rather than
 * captured: the gesture handler is built once and would otherwise seek relative to wherever the track was
 * when this screen opened.
 */
@Composable
internal fun Modifier.seekOnDoubleTap(screen: NowPlaying): Modifier {
    val live by rememberUpdatedState(screen)
    return pointerInput(Unit) {
        detectTapGestures(onDoubleTap = { at -> live.jump(forward = at.x > size.width / 2) })
    }
}

/**
 * The title over the artist, and under them where the song is playing when it is not here, the artist to
 * follow, and what went wrong. [title] false leaves the first two to a layout that sets them itself, and
 * [centred] lines everything up under a cover in the middle.
 */
@Composable
internal fun TrackHeading(
    screen: NowPlaying,
    title: Boolean = true,
    centred: Boolean = false,
    titleSize: TextUnit = 22.sp,
    /** Lines it up this way instead, for Now playing's editor; [centred] is the layouts' own say. */
    alignment: Alignment.Horizontal? = null,
    maxLines: Int = 2,
    /** The artist to follow: off where the editor's layout has a block of its own for it. */
    follow: Boolean = true,
) {
    val track = screen.track
    val lined = alignment ?: if (centred) Alignment.CenterHorizontally else Alignment.Start
    Column(
        if (lined != Alignment.Start) Modifier.fillMaxWidth() else Modifier,
        horizontalAlignment = lined,
    ) {
        if (title) {
            Text(
                track.title,
                fontSize = titleSize,
                fontWeight = FontWeight.Bold,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
                textAlign = when (lined) { Alignment.CenterHorizontally -> TextAlign.Center; Alignment.End -> TextAlign.End; else -> TextAlign.Start },
            )
            Text(
                track.artistLine.ifBlank { t("Unknown artist") },
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.opensArtistOf(track, screen.state),
            )
        }
        if (screen.onSpotify) OnSpotifyLine(spotifyDeviceName(screen.settings.spotify), Modifier.padding(top = 4.dp))
        ConnectLine(screen.connect, screen.openConnect, Modifier.padding(top = 4.dp))
        if (follow) PhoneFollowArtistChip(track, screen.state, Modifier.padding(top = 4.dp))
        screen.playback.errorMessage?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
    }
}

/** The seek bar the listener chose, and its two times. */
@Composable
internal fun NowPlayingSeekbar(screen: NowPlaying) {
    // Under the cover: a slim band of the sound between the cover and the seek bar, in every layout.
    if (screen.settings.preferences.visualiserPlace == VisualiserPlace.UNDER_COVER && !screen.onSpotify && !screen.remote) {
        Visualiser(screen.state, screen.settings.preferences.visualiser, Modifier.fillMaxWidth().height(36.dp).padding(bottom = 6.dp))
    }
    Seekbar(
        screen.playback.positionMs,
        screen.playback.durationMs,
        screen.settings.preferences.timeDisplay,
        screen.settings.preferences.progressBarStyle,
        screen.playback.isPlaying,
        screen.state::seekTo,
        seed = screen.track.queueKey,
        live = screen.track.isRadio,
    )
}

/** Shuffle, previous, play, next and repeat. */
@Composable
internal fun TransportRow(
    screen: NowPlaying,
    /** Shuffle and repeat either side; without them the rest close up round play. */
    sideButtons: Boolean = true,
    scale: Float = 1f,
) {
    val state = screen.state
    val queue = screen.queue
    val hidden = if (sideButtons) screen.hidden else screen.hidden + PlayerButton.SHUFFLE + PlayerButton.REPEAT
    val side = if (sideButtons) 48.dp else 0.dp
    // A hidden shuffle or repeat leaves its place empty rather than closing up, so play stays in the
    // middle of the screen under the thumb that knows where it is.
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showsPlayerButton(hidden, PlayerButton.SHUFFLE)) {
            IconButton(state::toggleShuffle, Modifier.litWash(queue.shuffleEnabled)) {
                Icon(
                    Glyph.SHUFFLE.image,
                    t("Shuffle"),
                    tint = if (queue.shuffleEnabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        } else {
            Spacer(Modifier.size(side))
        }
        IconButton(state::previous) { Icon(Glyph.SKIP_PREVIOUS.image, t("Previous"), Modifier.size(34.dp * scale)) }
        ShapedPlay { PlayPauseButton(screen.playback, state, size = (if (LocalButtonShape.current == ButtonShape.SQUARE) 38.dp else 44.dp) * scale) }
        // Stop, once it has been asked for: beside play, which it is the other half of.
        if (showsPlayerButton(hidden, PlayerButton.STOP, shown = screen.shown)) StopButton(state, size = 30.dp * scale)
        IconButton(state::next, enabled = queue.hasNext) { Icon(Glyph.SKIP_NEXT.image, t("Next"), Modifier.size(34.dp * scale)) }
        if (showsPlayerButton(hidden, PlayerButton.REPEAT)) {
            IconButton(state::cycleRepeat, Modifier.litWash(queue.repeatMode != RepeatMode.OFF)) {
                Icon(
                    if (queue.repeatMode == RepeatMode.ONE) Glyph.REPEAT_ONE.image else Glyph.REPEAT.image,
                    t("Repeat"),
                    tint = if (queue.repeatMode == RepeatMode.OFF) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
        } else {
            Spacer(Modifier.size(side))
        }
    }
}

/** Play on a square of the accent, for whoever asked for one; as it always was otherwise. */
@Composable
private fun ShapedPlay(play: @Composable () -> Unit) {
    if (LocalButtonShape.current != ButtonShape.SQUARE) return play()
    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) {
        Box(Modifier.padding(6.dp)) { play() }
    }
}

/** The speed, the like and the song's menu, and the volume. */
@Composable
internal fun ToolsRow(screen: NowPlaying, speed: Boolean = true, spread: Boolean = false) {
    val likes by screen.state.likes.collectAsStateWithLifecycle()
    val state = screen.state
    val track = screen.track
    val hidden = screen.hidden
    // The like and the menu are about this track, so they stay under the middle of it. Volume is
    // not about the track at all, and sitting in that group it read as a third thing of the same
    // kind; out at the edge, under the end of the seek bar, it is plainly its own. The speed is not
    // about the track either, and takes the other edge.
    Box(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        if (speed) SpeedButtonFor(screen, Modifier.align(Alignment.CenterStart))
        val like: @Composable (Modifier) -> Unit = { modifier ->
            if (likes.supports(track) && showsPlayerButton(hidden, PlayerButton.LIKE)) {
                val liked = likes.isLiked(track)
                // The heart pops as it fills, so a like is seen to land and not only to change colour.
                IconButton({ state.toggleLike(track) }, modifier.popOn(liked, pop = liked), enabled = !likes.isBusy(track)) {
                    Icon(
                        if (liked) Glyph.FAVORITE.image else Glyph.FAVORITE_BORDER.image,
                        if (liked) t("Remove from likes") else t("Like"),
                        tint = if (liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (spread) {
            // With the speed gone up top: the menu and the queue take one edge, the like and the volume the other.
            Row(Modifier.align(Alignment.CenterStart), verticalAlignment = Alignment.CenterVertically) {
                TrackMenuButton(track, state)
                if (showsPlayerButton(hidden, PlayerButton.QUEUE)) {
                    IconButton(screen.openQueue) { Icon(Glyph.QUEUE_MUSIC.image, t("Queue"), tint = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically) {
                like(Modifier)
                if (showsPlayerButton(hidden, PlayerButton.VOLUME)) VolumeButton(screen.playback, state)
            }
        } else {
            Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically) {
                like(Modifier)
                TrackMenuButton(track, state)
            }
        }
        if (!spread && showsPlayerButton(hidden, PlayerButton.VOLUME)) {
            VolumeButton(screen.playback, state, Modifier.align(Alignment.CenterEnd))
        }
    }
}

/**
 * Where a song playing in the account's own Spotify app is playing: on Spotify, and on which of its devices
 * when Spotify has said. Without it, the screen would look like this phone's player while the sound came
 * out of a speaker in another room.
 */
@Composable
internal fun OnSpotifyLine(device: String?, modifier: Modifier = Modifier) {
    val green = app.noctorium.domain.ProviderType.SPOTIFY.badgeColour()
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(Glyph.SPEAKER.image, null, Modifier.size(15.dp), tint = green)
        Spacer(Modifier.width(5.dp))
        Text(
            listOfNotNull(t("On Spotify"), device).joinToString(" · "),
            color = green,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Where the song is when it is not simply this phone's, in the accent, under the artist: "Playing on Desk" while
 * this phone is that device's remote control, "Controlled from Desk" while that device is driving this one.
 * Tapping it opens the Connect tab. Nothing at all otherwise.
 */
@Composable
internal fun ConnectLine(connect: ConnectState, open: () -> Unit, modifier: Modifier = Modifier) {
    val text = connectStrip(connect) ?: return
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier.clickable(onClickLabel = t("Open Connect"), onClick = open),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon((connect.target?.kind?.glyph() ?: Glyph.DEVICES).image, null, Modifier.size(15.dp), tint = accent)
        Spacer(Modifier.width(5.dp))
        Text(text, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * The speed, from the full screen: a dial at normal speed, and the speed itself otherwise, so a song is never
 * quietly playing fast. The menu offers the usual steps; Settings has the slider for anything between.
 */
@Composable
internal fun SpeedButton(speed: Float, state: AppState, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton({ open = true }) {
            if (speed == 1f) {
                Icon(Glyph.SPEED.image, t("Speed: normal"), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(speedLabel(speed), color = MaterialTheme.colorScheme.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SPEED_STEPS.forEach { step ->
                DropdownMenuItem(
                    text = { Text(speedLabel(step)) },
                    trailingIcon = {
                        if (abs(step - speed) < 0.001f) Icon(Glyph.CHECK.image, t("Chosen"), tint = MaterialTheme.colorScheme.primary)
                    },
                    onClick = { state.setPlaybackSpeed(step); open = false },
                )
            }
        }
    }
}

/**
 * The bar, and the two numbers either side of it.
 *
 * While a finger is down the bar follows the finger rather than the player, or every frame of the drag
 * would be fought by the position ticker underneath it.
 */
@Composable
internal fun Seekbar(
    positionMs: Long,
    durationMs: Long,
    display: TimeDisplay,
    style: ProgressBarStyle,
    playing: Boolean,
    seekTo: (Long) -> Unit,
    /** The song's key, which its row of Bars is made from. Blank draws an even row. */
    seed: String = "",
    /** A radio station: no length to show, so how long it has been listened to, and LIVE where the length would be. */
    live: Boolean = false,
    /** Both times together after the bar, in one row, as a toolbar has them -- for a seek bar set among buttons. */
    timesAfter: Boolean = false,
) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val fraction = dragging ?: playbackFraction(positionMs, durationMs)
    val bar: @Composable () -> Unit = {
        if (style.isDrawn) {
            DrawnSeekbar(
                style = style,
                fraction = fraction,
                canSeek = durationMs > 0,
                moving = playing && dragging == null,
                seed = seed,
                durationMs = durationMs,
                onScrub = { dragging = it },
                onScrubFinished = {
                    dragging?.let { if (durationMs > 0) seekTo((it * durationMs).toLong()) }
                    dragging = null
                },
            )
        } else {
        SkinnedSlider(
            value = fraction,
            onValueChange = { dragging = it },
            onValueChangeFinished = {
                dragging?.let { if (durationMs > 0) seekTo((it * durationMs).toLong()) }
                dragging = null
            },
            enabled = durationMs > 0,
        )
        }
    }
    if (timesAfter) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { bar() }
            Text(
                if (live) t("LIVE") else "${formatDuration((fraction * durationMs).toLong())} / ${trailingTimeFor((fraction * durationMs).toLong(), durationMs, display)}",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, modifier = Modifier.padding(start = 8.dp),
            )
        }
        return
    }
    Column {
        bar()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                formatDuration(if (live) positionMs.coerceAtLeast(0) else (fraction * durationMs).toLong()),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
            )
            Text(
                if (live) t("LIVE") else trailingTimeFor((fraction * durationMs).toLong(), durationMs, display),
                color = if (live) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                fontWeight = if (live) FontWeight.Bold else null,
            )
        }
    }
}


/**
 * The seek bars that are drawn rather than handed to Material's slider.
 *
 * A thumb is not a mouse pointer, so the touch area is 36dp tall whatever the bar inside it is: the
 * Capsule is ten of those and the hairline is three, and neither would be reliably hittable at its own
 * height. Tapping seeks straight there, which is what everybody tries first on a phone.
 */
@Composable
internal fun DrawnSeekbar(
    style: ProgressBarStyle,
    fraction: Float,
    canSeek: Boolean,
    moving: Boolean,
    seed: String,
    durationMs: Long,
    onScrub: (Float) -> Unit,
    onScrubFinished: () -> Unit,
    /** How tall it is to a finger. Less only where a bar has no room, as the Toolbar's slider has not. */
    touchHeight: Dp = 36.dp,
) {
    var widthPx by remember { mutableIntStateOf(1) }
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = SeekBar.TRACK_ALPHA)
    val filled = MaterialTheme.colorScheme.primary
    val pale = MaterialTheme.colorScheme.background.luminance() > .5f
    val win98 = Win98
    val skin = LocalSkin.current
    val face = MaterialTheme.colorScheme.surfaceContainerHighest
    val shapes = rememberSeekBarShapes(style, seed, durationMs, widthPx)

    // The neon spark breathes while the music plays, and holds its breath while it is paused or while
    // nothing is to move at all. Read in the drawing rather than here, so a breath redraws the bar and
    // does not recompose it.
    val pulse: State<Float> = if (style == ProgressBarStyle.NEON && moving && LocalMotion.current) {
        rememberInfiniteTransition(label = "neon").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(NEON_BREATH_MS, easing = FastOutSlowInEasing),
                androidx.compose.animation.core.RepeatMode.Reverse,
            ),
            label = "neonPulse",
        )
    } else {
        remember { mutableFloatStateOf(.5f) }
    }

    // The wave travels one wavelength per cycle, and fades to flat rather than stopping when the music
    // does -- a wave frozen mid-crest looks like something broken rather than like a paused song.
    val travel = rememberInfiniteTransition(label = "wave")
    val phase by travel.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween((SeekBar.WAVE_SECONDS_PER_CYCLE * 1000).toInt(), easing = LinearEasing),
        ),
        label = "wavePhase",
    )
    val amplitude by animateFloatAsState(
        if (style == ProgressBarStyle.WAVE && moving) 1f else 0f,
        tween(450),
        label = "waveAmplitude",
    )

    Box(
        Modifier
            .fillMaxWidth()
            .height(touchHeight)
            .onSizeChanged { widthPx = it.width.coerceAtLeast(1) }
            .pointerInput(canSeek, widthPx) {
                if (!canSeek) return@pointerInput
                detectTapGestures { offset ->
                    onScrub((offset.x / widthPx).coerceIn(0f, 1f))
                    onScrubFinished()
                }
            }
            .pointerInput(canSeek, widthPx) {
                if (!canSeek) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset -> onScrub((offset.x / widthPx).coerceIn(0f, 1f)) },
                    onDragEnd = { onScrubFinished() },
                    onDragCancel = { onScrubFinished() },
                    onHorizontalDrag = { change, _ ->
                        onScrub((change.position.x / widthPx).coerceIn(0f, 1f))
                        change.consume()
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxWidth().height(style.drawnHeight())) {
            drawSeekBar(style, fraction, canSeek, track, filled, phase, amplitude, shapes, pulse.value, pale, win98, skin, face)
        }
    }
}

/** One breath of the neon spark, in and out again. Slower than the wave: a glow, not a flicker. */
private const val NEON_BREATH_MS = 1_300

/**
 * The artwork, blurred and dimmed, behind the track it belongs to.
 *
 * The desktop's ambient backdrop, which on a phone matters more: the screen is almost entirely this one
 * view, and a flat black rectangle behind a square of cover art is a lot of nothing. Blur needs API 31, so
 * below that it is scale and a heavy scrim — still ambient, just softer by a different means.
 *
 * The scrim is not optional at either version. Text over an unmuted photograph is unreadable about a third
 * of the time, and which third depends on the album.
 */
@Composable
internal fun AmbientBackdrop(artworkUrl: String?) {
    if (artworkUrl == null) return
    val background = MaterialTheme.colorScheme.background
    Box(Modifier.fillMaxSize()) {
        AsyncImage(
            model = artworkUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = .5f,
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (android.os.Build.VERSION.SDK_INT >= 31) Modifier.blur(48.dp) else Modifier,
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            background.copy(alpha = .72f),
                            background.copy(alpha = .88f),
                            background,
                        ),
                    ),
                ),
        )
    }
}
