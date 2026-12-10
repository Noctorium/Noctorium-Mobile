package app.noctorium.android.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import app.noctorium.settings.SeekBar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * The seek bars and visualisers that came in 0.50, drawn. The same file on the desktop and on the phone.
 */

// --- Seek bars ---

/** Fading in from the page to the accent, brightest at the head. */
internal fun DrawScope.drawGradientSeek(head: Float, centreY: Float, showHead: Boolean, track: Color, filled: Color) {
    val thick = SeekBar.GRADIENT_DP.dp.toPx()
    val corner = CornerRadius(thick / 2f)
    val top = centreY - thick / 2f
    drawRoundRect(track.copy(alpha = track.alpha * .6f), Offset(0f, top), Size(size.width, thick), corner)
    if (head > 0f) {
        val wide = head.coerceAtLeast(thick)
        drawRoundRect(Brush.horizontalGradient(listOf(filled.copy(alpha = .12f), filled), 0f, wide), Offset(0f, top), Size(wide, thick), corner)
    }
    if (showHead) drawCircle(filled, thick * .95f, Offset(head, centreY))
}

/** Small dots for what is to come, and a line for what has played. */
internal fun DrawScope.drawDottedSeek(head: Float, centreY: Float, showHead: Boolean, track: Color, filled: Color) {
    val pitch = SeekBar.DOTTED_PITCH_DP.dp.toPx()
    val radius = SeekBar.DOTTED_RADIUS_DP.dp.toPx()
    val dots = track.copy(alpha = (track.alpha * 1.8f).coerceAtMost(1f))
    var x = pitch / 2f
    while (x < size.width) {
        if (x > head) drawCircle(dots, radius, Offset(x, centreY))
        x += pitch
    }
    if (head > 0f) drawLine(filled, Offset(0f, centreY), Offset(head, centreY), SeekBar.DOTTED_LINE_DP.dp.toPx(), StrokeCap.Round)
    if (showHead) drawCircle(filled, SeekBar.DOT_RADIUS_DP.dp.toPx(), Offset(head, centreY))
}

/** A tall pill, with a notch to hold it by. */
internal fun DrawScope.drawThickSeek(head: Float, centreY: Float, showHead: Boolean, track: Color, filled: Color, card: Color) {
    val thick = SeekBar.THICK_DP.dp.toPx().coerceAtMost(size.height)
    val corner = CornerRadius(thick / 2f)
    val top = centreY - thick / 2f
    drawRoundRect(track, Offset(0f, top), Size(size.width, thick), corner)
    val wide = head.coerceIn(0f, size.width)
    if (wide > 0f) drawRoundRect(filled, Offset(0f, top), Size(wide.coerceAtLeast(thick), thick), corner)
    if (showHead) {
        val notch = SeekBar.THICK_NOTCH_DP.dp.toPx()
        val x = (wide.coerceAtLeast(thick) - thick / 2f - notch / 2f).coerceAtLeast(notch)
        drawRoundRect(card, Offset(x, centreY - thick * .28f), Size(notch, thick * .56f), CornerRadius(notch / 2f))
    }
}

/** Two reels with the tape between them: the left winds down as the song plays and the right fills. */
internal fun DrawScope.drawCassetteSeek(fraction: Float, centreY: Float, showHead: Boolean, track: Color, filled: Color, card: Color) {
    val at = fraction.coerceIn(0f, 1f)
    val most = SeekBar.CASSETTE_REEL_DP.dp.toPx().coerceAtMost(size.height / 2f)
    val scale = most / SeekBar.CASSETTE_REEL_DP
    val left = Offset(most, centreY)
    val right = Offset(size.width - most, centreY)
    val tape = SeekBar.CASSETTE_TAPE_DP.dp.toPx()
    val y = centreY + most - tape
    drawLine(track, Offset(left.x, y), Offset(right.x, y), tape)
    val head = left.x + (right.x - left.x) * at
    if (at > 0f) drawLine(filled, Offset(left.x, y), Offset(head, y), tape)
    if (showHead) drawCircle(filled, tape * 2f, Offset(head, y))
    listOf(left to 1f - at, right to at).forEach { (middle, share) ->
        drawCircle(if (middle == right) filled.copy(alpha = .75f) else track.copy(alpha = (track.alpha * 2f).coerceAtMost(1f)), SeekBar.reelRadius(share) * scale, middle)
        val hub = SeekBar.CASSETTE_HUB_DP * scale
        drawCircle(card, hub, middle)
        // The spokes turn with the song's place rather than with time, so a paused reel is a still one.
        for (spoke in 0 until 3) {
            val turn = at * 40f + spoke * 2f * PI.toFloat() / 3f
            drawLine(filled, middle, middle + Offset(cos(turn), sin(turn)) * (hub * .85f), tape * .75f)
        }
    }
}

// --- Visualisers: [bars] from the bass up, each from 0 to 1, as VisualiserMotion moves them ---

/** Every other bar: half as many, for looks that need room between them. */
internal fun FloatArray.thinned(): FloatArray = FloatArray((size + 1) / 2) { this[it * 2] }

/** Thin rounded bars from the bass up, brighter as they rise, each a dot at rest, with a small cap held over it. */
internal fun DrawScope.drawSoundBars(bars: FloatArray, caps: FloatArray, colour: Color, quiet: Color) {
    if (bars.isEmpty()) return
    val pitch = size.width / bars.size
    val wide = (pitch * .6f).coerceAtLeast(1f)
    val capHigh = (wide * .5f).coerceIn(1.5.dp.toPx(), 3.dp.toPx())
    val usable = (size.height - capHigh * 2.5f).coerceAtLeast(1f)
    val round = CornerRadius(wide / 2f)
    bars.forEachIndexed { i, raw ->
        val bar = raw.coerceIn(0f, 1f)
        val x = i * pitch + (pitch - wide) / 2f
        val tall = (usable * bar).coerceAtLeast(wide)
        val top = size.height - tall
        if (bar <= .01f) drawRoundRect(quiet, Offset(x, top), Size(wide, tall), round)
        else drawRoundRect(
            Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(colour, Color.White, .3f * bar), colour.copy(alpha = .6f)), startY = top, endY = size.height),
            Offset(x, top), Size(wide, tall), round, alpha = .55f + .45f * bar,
        )
        val cap = caps.getOrElse(i) { 0f }.coerceIn(0f, 1f)
        if (cap > bar + .02f) drawRoundRect(colour.copy(alpha = .85f), Offset(x, size.height - usable * cap - capHigh * 2f), Size(wide, capHigh), CornerRadius(capHigh / 2f))
    }
}

/** One smooth line over the bars, glowing, filled beneath and fading towards the foot. */
internal fun DrawScope.drawSoundWave(bands: FloatArray, colour: Color) {
    if (bands.size < 2) return
    val line = 2.5.dp.toPx()
    val usable = size.height - line * 3
    val points = bands.mapIndexed { i, band -> Offset(size.width * i / (bands.size - 1), size.height - line - usable * band.coerceIn(0f, 1f)) }
    val path = Path().apply {
        moveTo(points[0].x, points[0].y)
        for (i in 1 until points.size) {
            val from = points[i - 1]
            val to = points[i]
            val middle = (from.x + to.x) / 2f
            cubicTo(middle, from.y, middle, to.y, to.x, to.y)
        }
    }
    val under = Path().apply { addPath(path); lineTo(size.width, size.height); lineTo(0f, size.height); close() }
    drawPath(under, Brush.verticalGradient(listOf(colour.copy(alpha = .45f), colour.copy(alpha = 0f))))
    drawPath(path, colour.copy(alpha = .25f), style = Stroke(line * 3f, cap = StrokeCap.Round))
    drawPath(path, colour, style = Stroke(line, cap = StrokeCap.Round))
}

/** Bars up and down from a middle line, the bass at the centre and the treble out to both sides. */
internal fun DrawScope.drawSoundMirror(bands: FloatArray, colour: Color, quiet: Color) {
    if (bands.isEmpty()) return
    val half = bands.thinned()
    val all = half.reversedArray() + half
    val pitch = size.width / all.size
    val wide = (pitch * .6f).coerceAtLeast(1f)
    val middle = size.height / 2f
    drawLine(quiet, Offset(0f, middle), Offset(size.width, middle), 1.dp.toPx())
    all.forEachIndexed { i, raw ->
        val band = raw.coerceIn(0f, 1f)
        val tall = (size.height * .96f * band).coerceAtLeast(wide)
        drawRoundRect(
            Brush.verticalGradient(listOf(colour.copy(alpha = .5f), androidx.compose.ui.graphics.lerp(colour, Color.White, .3f * band), colour.copy(alpha = .5f)), startY = middle - tall / 2f, endY = middle + tall / 2f),
            Offset(i * pitch + (pitch - wide) / 2f, middle - tall / 2f), Size(wide, tall), CornerRadius(wide / 2f), alpha = .55f + .45f * band,
        )
    }
}

/** Columns of dots, lit as high as the sound reaches, the topmost brightest. */
internal fun DrawScope.drawSoundDots(bands: FloatArray, colour: Color, quiet: Color) {
    if (bands.isEmpty()) return
    val columns = bands.thinned()
    val across = size.width / columns.size
    val pitch = min(across, 9.dp.toPx()).coerceAtLeast(2f)
    val rows = (size.height / pitch).toInt().coerceAtLeast(3)
    val step = size.height / rows
    val radius = min(across, step) * .34f
    columns.forEachIndexed { i, band ->
        val lit = (band.coerceIn(0f, 1f) * rows).roundToInt()
        for (row in 0 until rows) {
            val on = row < lit
            drawCircle(if (on) colour.copy(alpha = .35f + .65f * (row + 1) / lit) else quiet, radius, Offset(across * (i + .5f), size.height - step * (row + .5f)))
        }
    }
}

/** The bars round a circle, out and back so the two ends meet, as rays from a faint ring. */
internal fun DrawScope.drawSoundRing(bands: FloatArray, colour: Color, quiet: Color) {
    if (bands.isEmpty()) return
    val round = bands + bands.reversedArray()
    val most = min(size.width, size.height) / 2f
    val inner = most * .55f
    val middle = Offset(size.width / 2f, size.height / 2f)
    drawCircle(quiet, inner, middle, style = Stroke(1.dp.toPx()))
    val thick = (2f * PI.toFloat() * inner / round.size * .5f).coerceIn(1f, 4.dp.toPx())
    round.forEachIndexed { ray, raw ->
        val band = raw.coerceIn(0f, 1f)
        val turn = 2f * PI.toFloat() * ray / round.size - PI.toFloat() / 2f
        val way = Offset(cos(turn), sin(turn))
        val reach = inner + thick + (most - inner - thick * 2) * band
        drawLine(colour.copy(alpha = .45f + .55f * band), middle + way * (inner + thick), middle + way * reach, thick, StrokeCap.Round)
    }
}