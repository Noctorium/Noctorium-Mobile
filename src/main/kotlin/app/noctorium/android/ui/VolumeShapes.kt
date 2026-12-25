package app.noctorium.android.ui

import app.noctorium.language.t
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.settings.VolumeColours
import app.noctorium.settings.VolumeLook
import app.noctorium.settings.VolumeShape
import app.noctorium.settings.VolumeStyle
import app.noctorium.settings.studioColour
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * The volume in each of its shapes and styles, drawn. The same file draws it on the desktop and on the phone: only how
 * it is opened, and what stands round it, is each one's own.
 */

/** How many bars the steps are, and where on its circle the dial begins and how far round it goes, in degrees. */
private const val BARS = 10
private const val DIAL_FROM = 135f
private const val DIAL_ROUND = 270f

/**
 * The volume as [look] says, from 0 to 1: dragged, tapped, or moved by its own arrow keys, and read out as a slider is.
 * [change] is told while it is dragged.
 */
@Composable
internal fun VolumeFace(
    look: VolumeLook,
    colours: VolumeColours,
    volume: Float,
    muted: Boolean,
    change: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val level = if (muted) 0f else volume.coerceIn(0f, 1f)
    val style = look.style
    when (look.shape) {
        VolumeShape.CARD -> Face(look, level, muted, enabled, change, { at, size -> along(at.x, size.width) }, modifier.fillMaxWidth().height(30.dp)) {
            lying(colours, style, level, 6.dp.toPx(), knob = true)
        }
        VolumeShape.PILL -> Face(look, level, muted, enabled, change, { at, size -> along(at.x, size.width) }, modifier.fillMaxWidth().height(40.dp)) {
            pill(colours, style, level)
        }
        VolumeShape.VERTICAL -> Face(look, level, muted, enabled, change, { at, size -> 1f - along(at.y, size.height) }, modifier.width(64.dp).height(156.dp)) {
            standing(colours, style, level)
        }
        VolumeShape.STEPS -> Face(look, level, muted, enabled, change, { at, size -> ceil(along(at.x, size.width) * BARS) / BARS }, modifier.fillMaxWidth().height(62.dp)) {
            steps(colours, style, level)
        }
        VolumeShape.DIAL -> Face(look, level, muted, enabled, change, ::turned, modifier.size(148.dp), jumps = false) {
            dial(colours, style, level)
        }
        VolumeShape.NUMBER -> Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            StepButton("−", t("Quieter"), colours, style, enabled && level > 0f) { change(look.stepped(level, -1)) }
            Face(look, level, muted, enabled, change, { at, size -> along(at.x, size.width) }, Modifier.weight(1f).height(64.dp), drag = false) {}
            StepButton("+", t("Louder"), colours, style, enabled && level < 1f) { change(look.stepped(level, 1)) }
        }
    }
}

/** The colour of the level itself: the style's, or a fader's green, amber and red. */
private fun litAt(colours: VolumeColours, style: VolumeStyle, level: Float): Color =
    Color(if (style == VolumeStyle.STUDIO) studioColour(level) else colours.lit)

private fun along(at: Float, length: Int): Float = if (length <= 0) 0f else (at / length).coerceIn(0f, 1f)

/** Where on the dial [at] is: its angle round the middle, the gap at the foot belonging to whichever end is nearer. */
internal fun turned(at: Offset, size: IntSize): Float {
    val angle = atan2(at.y - size.height / 2f, at.x - size.width / 2f) * 180f / PI.toFloat()
    val round = ((angle - DIAL_FROM) % 360f + 360f) % 360f
    return when {
        round <= DIAL_ROUND -> round / DIAL_ROUND
        round < DIAL_ROUND + (360f - DIAL_ROUND) / 2f -> 1f
        else -> 0f
    }
}

@Composable
private fun Face(
    look: VolumeLook,
    level: Float,
    muted: Boolean,
    enabled: Boolean,
    change: (Float) -> Unit,
    read: (Offset, IntSize) -> Float,
    modifier: Modifier,
    /** Whether a drag may go straight from one end to the other, which on a dial is a slip across the gap. */
    jumps: Boolean = true,
    drag: Boolean = true,
    draw: DrawScope.() -> Unit,
) {
    val tell by rememberUpdatedState(change)
    val now by rememberUpdatedState(level)
    Box(
        modifier
            .semantics {
                contentDescription = t("Volume")
                stateDescription = if (muted) t("Muted") else "${(level * 100).roundToInt()}%"
                progressBarRangeInfo = ProgressBarRangeInfo(level, 0f..1f)
                if (enabled) setProgress { asked -> tell(asked.coerceIn(0f, 1f)); true }
            }
            .onKeyEvent { event ->
                val by = when (event.key) {
                    Key.DirectionUp, Key.DirectionRight -> 1
                    Key.DirectionDown, Key.DirectionLeft -> -1
                    else -> 0
                }
                if (!enabled || by == 0) false else {
                    if (event.type == KeyEventType.KeyDown) tell(look.stepped(now, by))
                    true
                }
            }
            .focusable(enabled)
            .then(
                if (!enabled || !drag) Modifier else Modifier.pointerInput(look.shape) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        var last = read(down.position, size)
                        tell(last)
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val next = read(change.position, size)
                            change.consume()
                            if (!jumps && abs(next - last) > .5f) continue
                            if (next != last) tell(next)
                            last = next
                        }
                    }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize(), draw)
        if (look.shape == VolumeShape.DIAL || look.shape == VolumeShape.NUMBER) {
            val big = look.shape == VolumeShape.NUMBER
            if (big || look.percentage) {
                Text(
                    if (muted) t("Muted") else "${(level * 100).roundToInt()}" + if (big) "%" else "",
                    color = LocalVolumeInk.current,
                    fontSize = if (big && !muted) 44.sp else 26.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = if (look.style == VolumeStyle.TERMINAL) FontFamily.Monospace else LocalTextStyle.current.fontFamily,
                    maxLines = 1,
                )
            }
        }
    }
}

/** What is written on the pop-out, for the figures drawn inside a shape. */
internal val LocalVolumeInk = androidx.compose.runtime.staticCompositionLocalOf { Color.White }

@Composable
private fun StepButton(mark: String, says: String, colours: VolumeColours, style: VolumeStyle, enabled: Boolean, press: () -> Unit) {
    val tell by rememberUpdatedState(press)
    androidx.compose.material3.Surface(
        onClick = { tell() },
        enabled = enabled,
        shape = androidx.compose.foundation.shape.RoundedCornerShape(if (style == VolumeStyle.RETRO || style == VolumeStyle.TERMINAL) 0.dp else 14.dp),
        color = Color(colours.track),
        modifier = Modifier.size(44.dp).semantics { contentDescription = says },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(mark, color = Color(colours.text).copy(alpha = if (enabled) 1f else .4f), fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

// --- The drawing ---

/** A line lying across, filled to [level]. */
private fun DrawScope.lying(colours: VolumeColours, style: VolumeStyle, level: Float, thick: Float, knob: Boolean) {
    val middle = size.height / 2f
    val pad = 9.dp.toPx()
    val width = size.width - pad * 2
    val lit = litAt(colours, style, level)
    val square = style == VolumeStyle.RETRO || style == VolumeStyle.TERMINAL
    val corner = if (square) CornerRadius.Zero else CornerRadius(thick / 2f)
    drawRoundRect(Color(colours.track), Offset(pad, middle - thick / 2f), Size(width, thick), corner)
    if (style == VolumeStyle.RETRO) bevel(Offset(pad, middle - thick / 2f), Size(width, thick), sunken = true)
    val reach = width * level
    if (style == VolumeStyle.NEON && reach > 0f) glowLine(lit, Offset(pad, middle), Offset(pad + reach, middle), thick)
    if (reach > 0f) drawRoundRect(lit, Offset(pad, middle - thick / 2f), Size(reach, thick), corner)
    if (knob) handle(colours, style, Offset(pad + reach, middle), standing = false)
}

private fun DrawScope.standing(colours: VolumeColours, style: VolumeStyle, level: Float) {
    val middle = size.width / 2f
    val pad = 12.dp.toPx()
    val height = size.height - pad * 2
    val thick = (if (style == VolumeStyle.GLASS) 22.dp else 8.dp).toPx()
    val square = style == VolumeStyle.RETRO || style == VolumeStyle.TERMINAL
    val corner = if (square) CornerRadius.Zero else CornerRadius(thick / 2f)
    val top = Offset(middle - thick / 2f, pad)
    drawRoundRect(Color(colours.track), top, Size(thick, height), corner)
    if (style == VolumeStyle.RETRO) bevel(top, Size(thick, height), sunken = true)
    if (style == VolumeStyle.STUDIO || style == VolumeStyle.RETRO) {
        // A desk's scale beside the fader: eleven lines, longer at the ends and the middle.
        for (i in 0..10) {
            val y = pad + height * i / 10f
            val reach = (if (i % 5 == 0) 11.dp else 7.dp).toPx()
            drawLine(Color(colours.quiet), Offset(middle + thick, y), Offset(middle + thick + reach, y), 1.dp.toPx())
        }
    }
    val lit = litAt(colours, style, level)
    val reach = height * level
    if (style == VolumeStyle.NEON && reach > 0f) glowLine(lit, Offset(middle, pad + height - reach), Offset(middle, pad + height), thick)
    if (reach > 0f) drawRoundRect(lit, Offset(middle - thick / 2f, pad + height - reach), Size(thick, reach), corner)
    if (style == VolumeStyle.GLASS) sheen(top, Size(thick, height), thick / 2f)
    handle(colours, style, Offset(middle, pad + height - reach), standing = true)
}

private fun DrawScope.pill(colours: VolumeColours, style: VolumeStyle, level: Float) {
    val square = style == VolumeStyle.RETRO || style == VolumeStyle.TERMINAL
    val radius = if (square) 0f else size.height / 2f
    val corner = CornerRadius(radius)
    drawRoundRect(Color(colours.track), Offset.Zero, size, corner)
    val lit = litAt(colours, style, level)
    val reach = size.width * level
    if (reach > 0f) {
        // Cut to the pill, so the fill's end is straight and its start is the pill's own.
        val outline = androidx.compose.ui.graphics.Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, corner)) }
        drawContext.canvas.save()
        drawContext.canvas.clipPath(outline)
        if (style == VolumeStyle.TERMINAL) {
            val cell = size.width / 24f
            var x = 0f
            while (x + cell * .5f <= reach) { drawRect(lit, Offset(x + 1f, 4.dp.toPx()), Size(cell - 2f, size.height - 8.dp.toPx())); x += cell }
        } else {
            drawRect(lit, Offset.Zero, Size(reach, size.height))
        }
        drawContext.canvas.restore()
    }
    when (style) {
        VolumeStyle.RETRO -> bevel(Offset.Zero, size, sunken = true)
        VolumeStyle.GLASS -> sheen(Offset.Zero, size, radius)
        VolumeStyle.NEON -> drawRoundRect(lit, Offset.Zero, size, corner, Stroke(1.5.dp.toPx()))
        else -> Unit
    }
}

private fun DrawScope.steps(colours: VolumeColours, style: VolumeStyle, level: Float) {
    val gap = 4.dp.toPx()
    val wide = (size.width - gap * (BARS - 1)) / BARS
    val on = (level * BARS).roundToInt()
    val square = style == VolumeStyle.RETRO || style == VolumeStyle.TERMINAL
    for (i in 0 until BARS) {
        val tall = size.height * (.22f + .78f * (i + 1) / BARS)
        val at = Offset(i * (wide + gap), size.height - tall)
        val lit = if (style == VolumeStyle.STUDIO) Color(studioColour((i + 1f) / BARS)) else Color(colours.lit)
        val corner = if (square) CornerRadius.Zero else CornerRadius(wide / 3f)
        if (i < on && style == VolumeStyle.NEON) drawRoundRect(lit.copy(alpha = .25f), at - Offset(3f, 3f), Size(wide + 6f, tall + 6f), corner)
        drawRoundRect(if (i < on) lit else Color(colours.track), at, Size(wide, tall), corner)
        if (style == VolumeStyle.RETRO) bevel(at, Size(wide, tall), sunken = i >= on)
        if (style == VolumeStyle.GLASS) sheen(at, Size(wide, tall), wide / 3f)
    }
}

private fun DrawScope.dial(colours: VolumeColours, style: VolumeStyle, level: Float) {
    val thick = 10.dp.toPx()
    val inset = thick / 2f + 6.dp.toPx()
    val box = Size(size.width - inset * 2, size.height - inset * 2)
    val cap = if (style == VolumeStyle.RETRO || style == VolumeStyle.TERMINAL) StrokeCap.Butt else StrokeCap.Round
    val middle = Offset(size.width / 2f, size.height / 2f)
    val lit = litAt(colours, style, level)
    drawArc(Color(colours.track), DIAL_FROM, DIAL_ROUND, false, Offset(inset, inset), box, style = Stroke(thick, cap = cap))
    if (level > 0f) {
        if (style == VolumeStyle.NEON) {
            listOf(2.6f to .12f, 1.8f to .2f).forEach { (wider, alpha) ->
                drawArc(lit.copy(alpha = alpha), DIAL_FROM, DIAL_ROUND * level, false, Offset(inset, inset), box, style = Stroke(thick * wider, cap = cap))
            }
        }
        drawArc(lit, DIAL_FROM, DIAL_ROUND * level, false, Offset(inset, inset), box, style = Stroke(thick, cap = cap))
    }
    // The knob inside, and its mark.
    val knob = box.width / 2f - thick * 1.5f
    when (style) {
        VolumeStyle.STUDIO -> drawCircle(Brush.linearGradient(listOf(Color(0xFF5B6167), Color(0xFF23262A)), Offset.Zero, Offset(size.width, size.height)), knob, middle)
        VolumeStyle.RETRO -> {
            drawCircle(Color(0xFFDFDFDF), knob, middle - Offset(1.5f, 1.5f))
            drawCircle(Color(0xFF808080), knob, middle + Offset(1.5f, 1.5f))
            drawCircle(Color(colours.face), knob - 1.5f, middle)
        }
        VolumeStyle.GLASS -> {
            drawCircle(Color.White.copy(alpha = .10f), knob, middle)
            drawCircle(Color.White.copy(alpha = .35f), knob, middle, style = Stroke(1.dp.toPx()))
        }
        else -> drawCircle(Color(colours.track), knob, middle)
    }
    val angle = (DIAL_FROM + DIAL_ROUND * level) * PI.toFloat() / 180f
    val mark = middle + Offset(cos(angle), sin(angle)) * (knob - 6.dp.toPx())
    drawCircle(lit, 3.5.dp.toPx(), mark)
}

/** What the slider is held by, at [at]. */
private fun DrawScope.handle(colours: VolumeColours, style: VolumeStyle, at: Offset, standing: Boolean) {
    val lit = Color(colours.lit)
    when (style) {
        VolumeStyle.STUDIO, VolumeStyle.RETRO -> {
            val long = 30.dp.toPx()
            val short = 14.dp.toPx()
            val box = if (standing) Size(long, short) else Size(short, long.coerceAtMost(size.height))
            val top = at - Offset(box.width / 2f, box.height / 2f)
            if (style == VolumeStyle.STUDIO) {
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFE6E9EC), Color(0xFF8B9198)), top.y, top.y + box.height), top, box, CornerRadius(3.dp.toPx()))
                val a = if (standing) Offset(top.x + 3f, at.y) else Offset(at.x, top.y + 3f)
                val b = if (standing) Offset(top.x + box.width - 3f, at.y) else Offset(at.x, top.y + box.height - 3f)
                drawLine(Color(0xFF23262A), a, b, 2.dp.toPx())
            } else {
                drawRect(Color(colours.face), top, box)
                bevel(top, box, sunken = false)
            }
        }
        VolumeStyle.GLASS -> {
            drawCircle(Color.White.copy(alpha = .9f), 10.dp.toPx(), at)
            drawCircle(Color.Black.copy(alpha = .18f), 10.dp.toPx(), at, style = Stroke(1.dp.toPx()))
        }
        VolumeStyle.NEON -> {
            drawCircle(lit.copy(alpha = .25f), 13.dp.toPx(), at)
            drawCircle(Color.White, 6.dp.toPx(), at)
        }
        VolumeStyle.TERMINAL -> drawRect(Color(colours.text), at - Offset(4.dp.toPx(), 9.dp.toPx()), Size(8.dp.toPx(), 18.dp.toPx()))
        VolumeStyle.PAPER -> {
            drawCircle(Color(colours.face), 8.dp.toPx(), at)
            drawCircle(lit, 8.dp.toPx(), at, style = Stroke(2.dp.toPx()))
        }
        else -> drawCircle(lit, 8.dp.toPx(), at)
    }
}

private fun DrawScope.glowLine(colour: Color, from: Offset, to: Offset, thick: Float) {
    listOf(4.5f to .08f, 3f to .14f, 1.9f to .22f).forEach { (wider, alpha) -> drawLine(colour.copy(alpha = alpha), from, to, thick * wider, StrokeCap.Round) }
}

/** Light from above on glass: a pale top and a bright rim. */
private fun DrawScope.sheen(at: Offset, box: Size, radius: Float) {
    val corner = CornerRadius(radius)
    drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = .32f), Color.Transparent), at.y, at.y + box.height * .6f), at, box, corner)
    drawRoundRect(Color.White.copy(alpha = .35f), at, box, corner, Stroke(1.dp.toPx()))
}

/** A nineties edge, raised or sunken. */
private fun DrawScope.bevel(at: Offset, box: Size, sunken: Boolean) {
    val line = 1.5.dp.toPx()
    val light = Color(if (sunken) 0xFF808080 else 0xFFFFFFFF)
    val dark = Color(if (sunken) 0xFFFFFFFF else 0xFF404040)
    drawRect(light, at, Size(box.width, line))
    drawRect(light, at, Size(line, box.height))
    drawRect(dark, Offset(at.x, at.y + box.height - line), Size(box.width, line))
    drawRect(dark, Offset(at.x + box.width - line, at.y), Size(line, box.height))
}
