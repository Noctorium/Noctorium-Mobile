package app.noctorium.android.ui

import app.noctorium.language.t
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.noctorium.core.AppState
import app.noctorium.playback.AudioAnalysis
import app.noctorium.playback.AudioAnalysisKind
import app.noctorium.playback.Visualiser
import app.noctorium.playback.VisualiserMotion
import app.noctorium.settings.ThemeSkin
import app.noctorium.settings.VisualiserStyle
import app.noctorium.settings.WindowsXpColours

/**
 * The visualiser: the sound itself, as bars from the bass up or as each channel's level, from what the player
 * measures of what it plays ([AppState.audioAnalysis]) -- never a pattern standing in for it.
 *
 * Collected only while this is on the screen and the app is in front, which is what tells the player to measure
 * at all: a visualiser nobody can see costs nothing. Where the player can see less than [style] wants it draws
 * less ([VisualiserStyle.shownWith]): bars become a level meter where only levels can be had, and either becomes
 * nothing while a song plays in Spotify's own app, where nothing can.
 *
 * Bars rise at once and fall away smoothly, with a cap held at each one's last peak for a moment, the way a
 * hardware spectrum's lights did; with animations off they simply stand where each frame puts them.
 */
@Composable
internal fun Visualiser(state: AppState, style: VisualiserStyle, modifier: Modifier = Modifier) {
    if (style == VisualiserStyle.OFF) return
    // The battery saver on, it is not measured either, and stands as it would in silence.
    val saving = LocalBatterySaver.current
    val frame by remember(saving) { if (saving) MutableStateFlow(null) else state.audioAnalysis }.collectAsStateWithLifecycle()
    val available = frame?.kind?.takeIf { it != AudioAnalysisKind.NONE } ?: state.audioAnalysisKind
    val shown = style.shownWith(available)
    if (shown == VisualiserStyle.OFF) return
    val falling = rememberFalling(frame, shown)
    VisualiserDrawing(shown, falling, modifier.semantics { contentDescription = t("Visualiser") })
}

/** One look of the visualiser, from [levels] as they stand: for the screen above, and the pictures in Settings. */
@Composable
internal fun VisualiserDrawing(style: VisualiserStyle, levels: VisualiserLevels, modifier: Modifier = Modifier) {
    val skin = LocalSkin.current
    val accent = MaterialTheme.colorScheme.primary
    val faint = MaterialTheme.colorScheme.onSurface.copy(alpha = .1f)
    val win98 = Win98
    Canvas(modifier) {
        when (style) {
            VisualiserStyle.BARS -> drawBars(levels, skin, accent, faint, win98)
            VisualiserStyle.LEVEL_METER -> drawMeter(levels, skin, accent, faint, win98)
            VisualiserStyle.WAVE -> drawSoundWave(levels.bars, accent)
            VisualiserStyle.MIRROR -> drawSoundMirror(levels.bars, accent, faint)
            VisualiserStyle.DOTS -> drawSoundDots(levels.bars, accent, faint)
            VisualiserStyle.RING -> drawSoundRing(levels.bars, accent, faint)
            VisualiserStyle.OFF -> Unit
        }
        levels.touch()
    }
}

/** The heights being drawn, and the caps held over them: what one frame of the visualiser is drawn from. */
internal class VisualiserLevels(
    val bars: FloatArray,
    val caps: FloatArray,
    val rms: FloatArray,
    val peaks: FloatArray,
    /** Read where the drawing is, so a frame redraws the canvas without composing anything. */
    private val tick: () -> Long = { 0L },
) {
    fun touch() = tick()

    /** Whether everything has fallen to nothing, so there is nothing left to move. */
    fun isSilent(): Boolean =
        bars.all { it <= 0f } && caps.all { it <= 0f } && rms.all { it <= 0f } && peaks.all { it <= 0f }

    companion object {
        /** A still frame from [analysis] in [bars] bars, for a picture: the bars and the levels as it says, the caps on them. */
        fun of(analysis: AudioAnalysis, bars: Int = VisualiserMotion.DEFAULT_BARS): VisualiserLevels {
            val motion = VisualiserMotion(bars).apply { step(analysis, 0f, moving = false) }
            return VisualiserLevels(motion.bars, motion.caps, motion.rms, motion.peaks)
        }
    }
}

/**
 * The levels as they move, by Noctorium's shared [VisualiserMotion]: eased up, falling under gravity, caps held a moment
 * at each peak. Many thin bars in the ordinary look, the ten blocks of a player of the time under 98 and XP. Runs at the
 * screen's own rate between the thirty or so frames a second the player measures.
 */
@Composable
private fun rememberFalling(frame: AudioAnalysis?, style: VisualiserStyle): VisualiserLevels {
    val moving = LocalMotion.current
    val skin = LocalSkin.current
    val latest by rememberUpdatedState(frame)
    var tick by remember { mutableLongStateOf(0L) }
    val motion = remember(skin) { VisualiserMotion(if (skin == ThemeSkin.STANDARD) VisualiserMotion.DEFAULT_BARS else Visualiser.BAND_COUNT) }
    val levels = remember(motion) { VisualiserLevels(motion.bars, motion.caps, motion.rms, motion.peaks, tick = { tick }) }
    LaunchedEffect(moving, style, motion) {
        var last = 0L
        while (true) {
            // Still once everything has fallen and nothing is playing: no frames are drawn until the sound returns.
            if (latest == null && motion.silent) {
                snapshotFlow { latest }.first { it != null }
                last = 0L
            }
            withFrameNanos { now ->
                motion.step(latest, if (last == 0L) 0f else (now - last) / 1e9f, moving)
                last = now
                tick = now
            }
        }
    }
    return levels
}
/**
 * The bars, one for each of the ten bands, from the bass on the left. In the ordinary themes they are rounded
 * columns in the accent, deepening towards their foot, with a thin cap held over each; under 98 and XP they are
 * the lit blocks of the media players of the time, in a well sunk into the window -- the selection's colour under
 * 98, and Luna's green under XP.
 */
private fun DrawScope.drawBars(levels: VisualiserLevels, skin: ThemeSkin, accent: Color, faint: Color, win98: Win98Paint) {
    levels.touch()
    val count = levels.bars.size
    if (skin != ThemeSkin.STANDARD) {
        val xp = skin == ThemeSkin.WINDOWS_XP
        val inner = drawWell(xp, win98)
        val gap = 2.dp.toPx()
        val width = (inner.size.width - gap * (count + 1)) / count
        val block = 3.dp.toPx()
        val blockGap = 1.dp.toPx()
        val rows = ((inner.size.height - gap * 2 + blockGap) / (block + blockGap)).toInt().coerceAtLeast(1)
        val lit = if (xp) Color(WindowsXpColours.PROGRESS) else win98.Selection
        val unlit = if (xp) Color(WindowsXpColours.PROGRESS).copy(alpha = .12f) else win98.Selection.copy(alpha = .1f)
        for (band in 0 until count) {
            val x = inner.topLeft.x + gap + band * (width + gap)
            val on = (levels.bars[band] * rows).toInt()
            val cap = (levels.caps[band] * rows).toInt()
            for (row in 0 until rows) {
                val y = inner.topLeft.y + inner.size.height - gap - (row + 1) * (block + blockGap) + blockGap
                val colour = when {
                    row < on -> lit
                    row == cap && cap > 0 -> lit.copy(alpha = .7f)
                    else -> unlit
                }
                drawRect(colour, Offset(x, y), Size(width, block))
            }
        }
        return
    }
    drawSoundBars(levels.bars, levels.caps, accent, faint)
}

/**
 * The level meter: a row for each channel, left over right, lit as far as its RMS -- what the ear hears as
 * loudness -- with a mark at its peak, the way a mixing desk shows them. The last fifth, the part near full scale,
 * is drawn warmer.
 */
private fun DrawScope.drawMeter(levels: VisualiserLevels, skin: ThemeSkin, accent: Color, faint: Color, win98: Win98Paint) {
    levels.touch()
    val skinned = skin != ThemeSkin.STANDARD
    val xp = skin == ThemeSkin.WINDOWS_XP
    val area = if (skinned) drawWell(xp, win98) else WellArea(Offset.Zero, size)
    val gap = (if (skinned) 3.dp else 4.dp).toPx()
    val rows = 2
    val height = ((area.size.height - gap * (rows + 1)) / rows).coerceAtMost(10.dp.toPx())
    val top = area.topLeft.y + (area.size.height - (height * rows + gap * (rows - 1))) / 2f
    val warm = Color(0xFFE5484D)
    val lit = when {
        xp -> Color(WindowsXpColours.PROGRESS)
        skinned -> win98.Selection
        else -> accent
    }
    for (row in 0 until rows) {
        val y = top + row * (height + gap)
        val left = area.topLeft.x + gap
        val width = area.size.width - gap * 2
        val rms = levels.rms[row].coerceIn(0f, 1f)
        val peak = levels.peaks[row].coerceIn(0f, 1f)
        val corner = if (skinned) CornerRadius.Zero else CornerRadius(height / 2f, height / 2f)
        drawRoundRect(if (skinned) lit.copy(alpha = .1f) else faint, Offset(left, y), Size(width, height), corner)
        if (rms > 0f) {
            drawRoundRect(
                Brush.horizontalGradient(0f to lit, .78f to lit, 1f to warm, startX = left, endX = left + width),
                Offset(left, y),
                Size(width * rms, height),
                corner,
            )
        }
        if (peak > .01f) drawRect(if (peak > .9f) warm else lit, Offset(left + width * peak - 1.5.dp.toPx(), y), Size(1.5.dp.toPx(), height))
    }
}

/** Where a skin's well leaves room to draw. */
private class WellArea(val topLeft: Offset, val size: Size)

/** The well a skin's visualiser sits in: sunk into 98's face, or a pale Luna field. What is inside it is returned. */
private fun DrawScope.drawWell(xp: Boolean, win98: Win98Paint): WellArea {
    if (xp) {
        drawRoundRect(Color.White, cornerRadius = CornerRadius(2.dp.toPx()))
        drawRoundRect(Color(0xFF7F9DB9), cornerRadius = CornerRadius(2.dp.toPx()), style = androidx.compose.ui.graphics.drawscope.Stroke(1f))
        return WellArea(Offset(1f, 1f), Size(size.width - 2f, size.height - 2f))
    }
    drawRect(win98.Window)
    drawEdge98(Edge98.SUNKEN, win98)
    return WellArea(Offset(2f, 2f), Size(size.width - 4f, size.height - 4f))
}

/** A spectrum to draw the visualiser's pictures in Settings from: music, roughly, with its weight in the bass. */
internal val SAMPLE_ANALYSIS = AudioAnalysis(
    bands = listOf(.62f, .84f, .78f, .66f, .71f, .58f, .52f, .44f, .33f, .2f),
    peaks = listOf(.88f, .84f),
    rms = listOf(.7f, .66f),
)
