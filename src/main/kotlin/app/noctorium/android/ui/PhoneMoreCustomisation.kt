package app.noctorium.android.ui

import app.noctorium.language.t
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.noctorium.core.AppState
import app.noctorium.domain.Track
import app.noctorium.motion.Mote
import app.noctorium.motion.MoteKind
import app.noctorium.motion.Motion
import app.noctorium.settings.FontChoice
import app.noctorium.settings.LayoutDensity
import app.noctorium.settings.NowPlayingBackdrop
import app.noctorium.settings.PageMotion
import app.noctorium.settings.SettingsState
import app.noctorium.settings.ThemeSkin
import app.noctorium.settings.UiSoundPack
import app.noctorium.settings.UiSoundsLook
import app.noctorium.settings.VisualiserStyle
import app.noctorium.sound.UiSound
import app.noctorium.sound.UiSounds
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.math.min
import kotlin.math.sin

/*
 * 0.56's ways to make Noctorium one's own, as the phone has them: the built-in typefaces, the moving background,
 * density, the order of the tabs, the moving now playing backdrops and the buttons' sounds, with their settings at
 * the foot of this file. The seasons are core's own, and need only their switch.
 */

/** How close together rows and cards sit. See [LayoutDensity]. */
internal val LocalDensityLook = staticCompositionLocalOf { LayoutDensity.COMFORTABLE }

/** What a button asks to sound like; nothing unless the shell says otherwise. See [AppState.sound]. */
internal val LocalUiSound = staticCompositionLocalOf<(UiSound) -> Unit> { {} }

// --- The typefaces ---

private val families = ConcurrentHashMap<FontChoice, FontFamily>()

/**
 * One of the built-in typefaces, from core's own files: copied once out of the app into its cache, which is
 * where Android's `java.io.tmpdir` points, since a typeface is read from a file. The platform's own where that fails.
 */
internal fun FontChoice.builtInFamily(): FontFamily = families.getOrPut(this) {
    runCatching {
        val dir = File(System.getProperty("java.io.tmpdir") ?: error("no cache"), "noctorium-fonts").apply { mkdirs() }
        fun file(path: String): File = File(dir, path.substringAfterLast('/')).also { out ->
            if (out.length() > 0L) return@also
            val part = File(dir, out.name + ".part")
            FontChoice::class.java.classLoader!!.getResourceAsStream(path)!!.use { input -> part.outputStream().use(input::copyTo) }
            part.renameTo(out)
        }
        FontFamily(listOfNotNull(Font(file(regularFile!!), FontWeight.Normal), boldFile?.let { Font(file(it), FontWeight.Bold) }))
    }.getOrDefault(FontFamily.Default)
}

// --- The moving background ---

/** About thirty pictures a second: enough for something this slow, and half the work. */
private const val MOTION_FRAME_MS = 33L

/** A time that runs while motion is allowed, and stands at nought when it is not: one still picture. */
@Composable
private fun rememberMotionTime(): State<Long> {
    val time = remember { mutableLongStateOf(0L) }
    val moving = LocalMotion.current
    LaunchedEffect(moving) {
        if (!moving) return@LaunchedEffect
        val start = withFrameMillis { it } - time.longValue
        while (true) {
            withFrameMillis { time.longValue = it - start }
            delay(MOTION_FRAME_MS)
        }
    }
    return time
}

/** How loud the music is just now, 0 to 1, while [listening]; collecting it is what has the player measure. */
@Composable
private fun rememberBeat(listening: Boolean, state: AppState?): State<Float> {
    if (!listening || state == null || !LocalMotion.current) return remember { mutableFloatStateOf(0f) }
    val frame by state.audioAnalysis.collectAsStateWithLifecycle()
    return remember { mutableFloatStateOf(0f) }.also { beat ->
        beat.floatValue = (frame?.rms?.maxOrNull() ?: frame?.bands?.take(4)?.average()?.toFloat() ?: 0f).coerceIn(0f, 1f)
    }
}

private fun Color.argb(): Long = toArgb().toLong() and 0xFFFFFFFFL

/** [motion] behind what this is on, swelling with the beat while [withBeat]; nothing for None or a Windows skin. */
@Composable
internal fun Modifier.pageMotion(motion: PageMotion, withBeat: Boolean, state: AppState?): Modifier {
    if (motion == PageMotion.NONE || LocalSkin.current != ThemeSkin.STANDARD) return this
    val time by rememberMotionTime()
    val beat by rememberBeat(withBeat, state)
    val accent = MaterialTheme.colorScheme.primary.argb()
    val base = LocalCoverColour.current ?: MaterialTheme.colorScheme.tertiary.argb()
    return clipToBounds().drawBehind { drawMotes(Motion.motes(motion, time, beat = beat, accent = accent, base = base)) }
}

internal fun DrawScope.drawMotes(motes: List<Mote>) {
    val side = min(size.width, size.height)
    for (mote in motes) {
        val colour = Color(mote.colour).copy(alpha = mote.alpha)
        val centre = Offset(mote.x * size.width, mote.y * size.height)
        val radius = mote.radius * side
        when (mote.kind) {
            MoteKind.GLOW -> drawCircle(Brush.radialGradient(listOf(colour, colour.copy(alpha = 0f)), centre, radius), radius, centre)
            MoteKind.DOT -> drawCircle(colour, radius, centre)
            MoteKind.STREAK -> drawLine(colour, centre, centre + Offset(-mote.length * side * .15f, mote.length * side), radius * 2, StrokeCap.Round)
        }
    }
}

// --- The moving now playing backdrops ---

/** The four backdrops that move, as on the desktop. See [NowPlayingBackdrop.moving]. */
@Composable
internal fun PhoneMovingBackdrop(track: Track, backdrop: NowPlayingBackdrop, state: AppState, visualiser: VisualiserStyle) {
    val background = MaterialTheme.colorScheme.background
    val cover = LocalCoverColour.current?.let { Color(it) } ?: MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxSize().background(background).clipToBounds()) {
        when (backdrop) {
            NowPlayingBackdrop.VISUALISER -> {
                PageGlowLayer()
                Visualiser(
                    state,
                    if (visualiser == VisualiserStyle.OFF) VisualiserStyle.BARS else visualiser,
                    Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 80.dp).graphicsLayer { alpha = .18f },
                )
            }
            NowPlayingBackdrop.PARTICLES -> {
                Box(Modifier.fillMaxSize().pageMotion(PageMotion.DRIFT, false, state))
                Box(Modifier.fillMaxSize().pageMotion(PageMotion.STARS, true, state))
            }
            NowPlayingBackdrop.DRIFT -> {
                val time by rememberMotionTime()
                AsyncImage(
                    model = track.artworkUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize().graphicsLayer {
                        val t = time / 1000f
                        val zoom = 1.3f + .12f * sin(t * .05f)
                        scaleX = zoom
                        scaleY = zoom
                        translationX = size.width * .06f * sin(t * .031f)
                        translationY = size.height * .05f * sin(t * .043f + 1f)
                        alpha = .55f
                    }.then(if (android.os.Build.VERSION.SDK_INT >= 31) Modifier.blur(40.dp) else Modifier),
                )
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(background.copy(alpha = .45f), background.copy(alpha = .7f), background.copy(alpha = .9f)))))
            }
            NowPlayingBackdrop.AURA -> {
                val time by rememberMotionTime()
                val beat by rememberBeat(true, state)
                Box(Modifier.fillMaxSize().drawBehind {
                    val breathe = .5f + .5f * sin(time / 1000f * .8f)
                    val radius = size.maxDimension * (.45f + .08f * breathe + .2f * beat)
                    val centre = Offset(size.width / 2, size.height * .38f)
                    drawCircle(Brush.radialGradient(listOf(cover.copy(alpha = .5f), cover.copy(alpha = .16f), Color.Transparent), centre, radius), radius, centre)
                })
            }
            else -> Unit
        }
    }
}

// --- The buttons' sounds ---

/**
 * Plays the buttons' sounds, made by [UiSounds], as sonification so they follow the phone's own sound settings and
 * never duck the music. On a thread of their own; one static track is kept for each sound of the pack in use.
 */
internal object PhoneUiSounds {
    private val player = Executors.newSingleThreadExecutor { Thread(it, "noctorium-ui-sounds").apply { isDaemon = true } }
    private val tracks = HashMap<UiSound, AudioTrack>()
    private var kept: Pair<UiSoundPack, Int>? = null

    fun play(look: UiSoundsLook, sound: UiSound) {
        if (look.pack == UiSoundPack.NONE || look.volume == 0) return
        player.execute {
            runCatching {
                if (kept != look.pack to look.volume) {
                    tracks.values.forEach { runCatching { it.release() } }
                    tracks.clear()
                    kept = look.pack to look.volume
                }
                val track = tracks.getOrPut(sound) {
                    val pcm = UiSounds.pcm16(UiSounds.clip(look.pack, sound), look.volume)
                    AudioTrack.Builder()
                        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                        .setAudioFormat(AudioFormat.Builder().setSampleRate(UiSounds.SAMPLE_RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                        .setTransferMode(AudioTrack.MODE_STATIC)
                        .setBufferSizeInBytes(pcm.size)
                        .build()
                        .apply { write(pcm, 0, pcm.size) }
                }
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
                track.reloadStaticData()
                track.play()
            }
        }
    }
}

/** Plays the sounds [state] asks for, and the one at start-up if it is on. */
@Composable
internal fun UiSoundsEffect(state: AppState) {
    LaunchedEffect(state) {
        val look = state.settings.value.preferences.uiSounds
        if (look.startup) PhoneUiSounds.play(look, UiSound.STARTUP)
        state.uiSounds.collect { PhoneUiSounds.play(state.settings.value.preferences.uiSounds, it) }
    }
}

// --- The settings ---

/** The moving background, and the seasons, on the Theme page. */
@Composable
internal fun MovingBackgroundCard(settings: SettingsState, state: AppState) {
    val preferences = settings.preferences
    SettingsCardShell {
        CardHeading(Glyph.WAVES.image, t("Moving scenery"))
        Spacer(Modifier.height(10.dp))
        SettingAnchor(SettingIds.PAGE_MOTION) {
            ChoiceRow(t("Behind the pages")) {
                PageMotion.entries.forEach { motion ->
                    SkinnedFilterChip(
                        selected = preferences.pageMotion == motion,
                        onClick = { state.setPageMotion(motion) },
                        label = { Text(motion.displayName, fontSize = 11.sp) },
                    )
                }
            }
            Note(preferences.pageMotion.description)
        }
        if (preferences.pageMotion != PageMotion.NONE) {
            SettingAnchor(SettingIds.MOTION_BEAT) {
                Toggle(t("Move with the beat"), t("It swells a little with the music."), preferences.motionWithBeat, onChange = state::setMotionWithBeat)
            }
        }
        SettingAnchor(SettingIds.SEASONS) {
            val now = state.seasonNow()
            Toggle(
                t("Seasonal themes"),
                now?.let { (season, until) -> t("Now: {0}, until {1}.", season.displayName, app.noctorium.language.dateFormat("d MMMM").format(until)) }
                    ?: t("Snow in winter, orange and purple at Halloween; your own theme comes back after."),
                preferences.seasons,
                onChange = state::setSeasons,
            )
        }
    }
}

/** Density and the queue's covers, on the Text and layout page. */
@Composable
internal fun DensityCard(settings: SettingsState, state: AppState) {
    val preferences = settings.preferences
    SettingsCardShell {
        CardHeading(Glyph.TEXT_FIELDS.image, t("Density"))
        Spacer(Modifier.height(10.dp))
        SettingAnchor(SettingIds.DENSITY) {
            ChoiceRow(t("How close together")) {
                LayoutDensity.entries.forEach { density ->
                    SkinnedFilterChip(
                        selected = preferences.density == density,
                        onClick = { state.setDensity(density) },
                        label = { Text(density.displayName, fontSize = 11.sp) },
                    )
                }
            }
            Note(preferences.density.description)
        }
        SettingAnchor(SettingIds.QUEUE_COVERS) {
            Toggle(t("Covers in the queue"), t("Each song in the queue with its cover. Off: a plain list."), preferences.queueCovers, onChange = state::setQueueCovers)
        }
    }
}

/** The buttons' sounds, on the Text and layout page. */
@Composable
internal fun UiSoundsCard(settings: SettingsState, state: AppState) {
    val look = settings.preferences.uiSounds
    SettingsCardShell(anchor = SettingIds.UI_SOUNDS) {
        CardHeading(Glyph.MUSIC_NOTE.image, t("Button sounds"))
        Spacer(Modifier.height(10.dp))
        ChoiceRow(t("Sounds")) {
            UiSoundPack.entries.forEach { pack ->
                SkinnedFilterChip(
                    selected = look.pack == pack,
                    onClick = {
                        state.updateUiSounds { copy(pack = pack) }
                        PhoneUiSounds.play(look.copy(pack = pack), UiSound.CLICK)
                    },
                    label = { Text(pack.displayName, fontSize = 11.sp) },
                )
            }
        }
        Note(look.pack.description)
        if (look.pack != UiSoundPack.NONE) {
            Amount(t("Volume"), look.volume, 0..100) { volume -> state.updateUiSounds { copy(volume = volume) } }
            Toggle(t("A sound at start-up"), t("A short one each time Noctorium opens."), look.startup) { on -> state.updateUiSounds { copy(startup = on) } }
        }
    }
}

/** The tabs in the listener's own order, with up and down for each; on the Tabs page. */
@Composable
internal fun TabOrderCard(settings: SettingsState, state: AppState) {
    val preferences = settings.preferences
    val ordered = orderedTabs(preferences.sidebar.order)
    SettingsCardShell(anchor = SettingIds.TAB_ORDER) {
        CardHeading(Glyph.TAB.image, t("Order of the tabs"))
        Note(t("Settings stays at the end."))
        ordered.forEachIndexed { index, destination ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(tabName(destination), fontSize = 13.sp, modifier = Modifier.weight(1f))
                IconButton({ state.updateSidebar { copy(order = movedTab(ordered, destination, -1)) } }, enabled = index > 0) {
                    Icon(Glyph.KEYBOARD_ARROW_UP.image, t("Move {0} up", tabName(destination)), Modifier.size(20.dp))
                }
                IconButton({ state.updateSidebar { copy(order = movedTab(ordered, destination, 1)) } }, enabled = index < ordered.lastIndex) {
                    Icon(Glyph.KEYBOARD_ARROW_DOWN.image, t("Move {0} down", tabName(destination)), Modifier.size(20.dp))
                }
            }
        }
    }
}

/** The moving backdrops behind now playing, beside the ambient backdrop's switch. */
@Composable
internal fun NowPlayingMotionCard(settings: SettingsState, state: AppState) {
    val preferences = settings.preferences
    val chosen = preferences.desktop.nowPlaying.backdrop.takeIf { it.moving }
    SettingsCardShell(anchor = SettingIds.NP_MOTION) {
        CardHeading(Glyph.WAVES.image, t("Scenery behind now playing"))
        Spacer(Modifier.height(10.dp))
        ChoiceRow(t("Behind now playing")) {
            SkinnedFilterChip(
                selected = chosen == null,
                onClick = { state.setNowPlayingBackdrop(if (preferences.ambientBackdrop) NowPlayingBackdrop.WASH else NowPlayingBackdrop.PLAIN) },
                label = { Text(t("Still"), fontSize = 11.sp) },
            )
            NowPlayingBackdrop.entries.filter { it.moving }.forEach { backdrop ->
                SkinnedFilterChip(
                    selected = chosen == backdrop,
                    onClick = { state.setNowPlayingBackdrop(backdrop) },
                    label = { Text(backdrop.displayName, fontSize = 11.sp) },
                )
            }
        }
        Note(chosen?.description ?: t("The ambient backdrop or the page, as above."))
    }
}

@Composable
private fun Note(text: String) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, modifier = Modifier.padding(bottom = 10.dp))
}
