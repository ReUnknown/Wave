package app.wave.music.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.unit.dp
import app.wave.music.platform.PrismaLook

/** The switch Wave uses: Material's, or with Droplets UI on, a bead of water in a glass track. */
@Composable
fun WaveSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    if (PrismaLook.droplets) DropletSwitch(checked, onCheckedChange, modifier)
    else Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = modifier)
}

/**
 * Droplets UI's switch, after Liquid Glass UI's: a 137×60 track with an 81×51 pill knob (scaled to
 * 28dp tall), the knob on a spring (ω 15, ζ 0.7). While it travels the knob swells into a clear
 * lens 1.55× its size (press spring ω 16, ζ 0.6) you can see the track through, then settles back
 * to white. Drag it and it follows your finger (ω 40, critically damped); a flick faster than
 * 0.11 px/ms over 80 ms throws it; a tap toggles. The track fills with the song's color.
 */
@Composable
fun DropletSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val pos = remember { androidx.compose.animation.core.Animatable(if (checked) 1f else 0f) }
    var dragging by remember { androidx.compose.runtime.mutableStateOf(false) }
    val latest = androidx.compose.runtime.rememberUpdatedState(checked)
    val change = androidx.compose.runtime.rememberUpdatedState(onCheckedChange)
    androidx.compose.runtime.LaunchedEffect(checked) {
        if (!dragging) pos.animateTo(if (checked) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 225f))
    }
    val travelling = dragging || kotlin.math.abs(pos.value - (if (checked) 1f else 0f)) > 0.08f
    val press by animateFloatAsState(if (travelling) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 256f), label = "knobPress")
    val density = androidx.compose.ui.platform.LocalDensity.current
    val h = 28.dp
    val w = h * (137f / 60f)
    val knobW = h * (81f / 60f)
    val knobH = h * (51f / 60f)
    val pad = (h - knobH) / 2f
    val travelPx = with(density) { (w - knobW - pad * 2f).toPx() }
    Canvas(
        modifier
            .size(w, h)
            .androidx_semantics_switch(checked) { change.value(!latest.value) }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val start = pos.value
                    var moved = false
                    val samples = ArrayDeque<Pair<Long, Float>>()
                    samples.addLast(down.uptimeMillis to down.position.x)
                    dragging = true
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        val dx = ch.position.x - down.position.x
                        if (kotlin.math.abs(dx) > viewConfiguration.touchSlop) moved = true
                        if (moved) {
                            ch.consume()
                            scope.launch { pos.animateTo((start + dx / travelPx).coerceIn(0f, 1f), spring(dampingRatio = 1f, stiffness = 1600f)) }
                        }
                        samples.addLast(ch.uptimeMillis to ch.position.x)
                        while (samples.size > 2 && ch.uptimeMillis - samples.first().first > 80) samples.removeFirst()
                    }
                    dragging = false
                    val now = latest.value
                    val next = if (!moved) !now else {
                        val (t0, x0) = samples.first(); val (t1, x1) = samples.last()
                        val v = if (t1 > t0) (x1 - x0) / (t1 - t0) else 0f
                        when { v > 0.11f -> true; v < -0.11f -> false; else -> pos.value > 0.5f }
                    }
                    if (next != now) change.value(next)
                    scope.launch { pos.animateTo(if (next) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 225f)) }
                }
            },
    ) {
        val t = pos.value
        val r = size.height / 2f
        // Track: the dark (or light) glass surface, filling with the song's color as the knob crosses.
        drawRoundRect(c.onSurface.copy(alpha = 0.14f), cornerRadius = CornerRadius(r))
        drawRoundRect(c.primary.copy(alpha = t.coerceIn(0f, 1f)), cornerRadius = CornerRadius(r))
        drawRoundRect(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.10f), 0.5f to Color.Transparent), cornerRadius = CornerRadius(r))
        // Knob: a white pill at rest; swelling into a clear lens while it moves.
        val scale = 1f + 0.55f * press
        val kw = knobW.toPx() * scale
        val kh = knobH.toPx() * scale
        val cx = pad.toPx() + knobW.toPx() / 2f + travelPx * t
        val cy = size.height / 2f
        val tl = Offset(cx - kw / 2f, cy - kh / 2f)
        val ks = Size(kw, kh)
        val kr = CornerRadius(kh / 2f)
        val frost = 1f - press
        // Soft shadow under it (opacity 0.12), fading as it turns to glass.
        drawRoundRect(Color.Black.copy(alpha = 0.12f + 0.06f * frost), tl + Offset(0f, 2.dp.toPx()), ks, kr)
        drawRoundRect(Color.White.copy(alpha = 0.10f + 0.90f * frost), tl, ks, kr)
        // As a lens: the bevel darkens a touch, light gathers on top, and a hairline cool rim.
        if (press > 0.01f) {
            drawRoundRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.30f * press), 0.45f to Color.Transparent, 0.8f to Color.Transparent, 1f to Color(1f, 0.92f, 0.86f, 0.22f * press), startY = tl.y, endY = tl.y + kh), tl, ks, kr)
            drawRoundRect(Color.Black.copy(alpha = 0.10f * press), tl + Offset(3.dp.toPx(), 3.dp.toPx()), Size(kw - 6.dp.toPx(), kh - 6.dp.toPx()), CornerRadius(kh / 2f - 3.dp.toPx()), style = Stroke(5.dp.toPx()))
            drawRoundRect(
                Brush.verticalGradient(0f to Color(0.75f, 0.9f, 1f, 0.75f * press), 0.5f to Color.White.copy(alpha = 0.12f * press), 1f to Color(0.75f, 0.9f, 1f, 0.35f * press), startY = tl.y, endY = tl.y + kh),
                tl, ks, kr, style = Stroke(1.dp.toPx()),
            )
        }
    }
}

/** Read as a switch by accessibility services, and toggled by them too. */
private fun Modifier.androidx_semantics_switch(checked: Boolean, onToggle: () -> Unit): Modifier =
    semantics {
        role = Role.Switch
        toggleableState = androidx.compose.ui.state.ToggleableState(checked)
        onClick { onToggle(); true }
    }

/** Wave's slider: Material's, or with Droplets UI on, Liquid Glass UI's lens slider. */
@Composable
fun WaveSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    if (!PrismaLook.droplets) {
        androidx.compose.material3.Slider(value = value, onValueChange = onValueChange, modifier = modifier, valueRange = valueRange, steps = steps, onValueChangeFinished = onValueChangeFinished)
        return
    }
    DropletSlider(value, onValueChange, modifier, valueRange, steps, onValueChangeFinished)
}

/**
 * Droplets UI's slider, after Liquid Glass UI's RangeSlider: a thin glass track filling with the
 * song's color, and a pill knob (132×68 at rest) that swells into a clear lens while you hold it
 * (press ω 16, ζ 0.6). It squashes and stretches with how fast you drag:
 * s = clamp(speed × 3e-5 × 3, ±0.04), smoothed; width × (1 + |s|), height × (1 − 0.45|s|).
 */
@Composable
fun DropletSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val c = MaterialTheme.colorScheme
    val change = androidx.compose.runtime.rememberUpdatedState(onValueChange)
    val finished = androidx.compose.runtime.rememberUpdatedState(onValueChangeFinished)
    var held by remember { androidx.compose.runtime.mutableStateOf(false) }
    var stretch by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val press by animateFloatAsState(if (held) 1f else 0f, spring(dampingRatio = 0.6f, stiffness = 256f), label = "sliderPress")
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val frac by animateFloatAsState(((value - valueRange.start) / span).coerceIn(0f, 1f), spring(dampingRatio = 0.8f, stiffness = 900f), label = "sliderFrac")
    val knobW = 38.dp
    val knobH = knobW * (68f / 132f)
    fun snap(f: Float): Float {
        val v = valueRange.start + f.coerceIn(0f, 1f) * span
        if (steps <= 0) return v
        val n = steps + 1
        return valueRange.start + kotlin.math.round((v - valueRange.start) / span * n) / n * span
    }
    Canvas(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .pointerInput(valueRange, steps) {
                val half = knobW.toPx() / 2f
                fun fracAt(x: Float) = ((x - half) / (size.width - half * 2f)).coerceIn(0f, 1f)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    held = true
                    change.value(snap(fracAt(down.position.x)))
                    var lastX = down.position.x
                    var lastT = down.uptimeMillis
                    while (true) {
                        val ev = awaitPointerEvent()
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        ch.consume()
                        val dt = (ch.uptimeMillis - lastT).coerceAtLeast(1L)
                        val speed = (ch.position.x - lastX) / dt * 1000f
                        val s = (speed * 3e-5f * 3f).coerceIn(-0.04f, 0.04f)
                        stretch += (s - stretch) * (dt * 18f / 1000f).coerceAtMost(1f)
                        lastX = ch.position.x; lastT = ch.uptimeMillis
                        change.value(snap(fracAt(ch.position.x)))
                    }
                    held = false
                    stretch = 0f
                    finished.value?.invoke()
                }
            },
    ) {
        val trackH = 8.dp.toPx()
        val half = knobW.toPx() / 2f
        val cy = size.height / 2f
        val left = half
        val right = size.width - half
        val x = left + (right - left) * frac
        drawRoundRect(c.onSurface.copy(alpha = 0.14f), Offset(0f, cy - trackH / 2f), Size(size.width, trackH), CornerRadius(trackH / 2f))
        drawRoundRect(c.primary, Offset(0f, cy - trackH / 2f), Size(x, trackH), CornerRadius(trackH / 2f))
        if (steps > 0) for (i in 0..steps + 1) {
            val tx = left + (right - left) * i / (steps + 1)
            drawCircle(if (tx <= x) c.onPrimary.copy(alpha = 0.5f) else c.onSurface.copy(alpha = 0.3f), 1.5.dp.toPx(), Offset(tx, cy))
        }
        val scale = 1f + 0.55f * press
        val s = kotlin.math.abs(stretch) * 10f
        val kw = knobW.toPx() * scale * (1f + s)
        val kh = knobH.toPx() * scale * (1f - s * 0.45f)
        val tl = Offset(x - kw / 2f, cy - kh / 2f)
        val ks = Size(kw, kh)
        val kr = CornerRadius(kh / 2f)
        val frost = 1f - press
        drawRoundRect(Color.Black.copy(alpha = 0.12f + 0.06f * frost), tl + Offset(0f, 2.dp.toPx()), ks, kr)
        drawRoundRect(Color.White.copy(alpha = 0.10f + 0.90f * frost), tl, ks, kr)
        if (press > 0.01f) {
            drawRoundRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.30f * press), 0.45f to Color.Transparent, 0.8f to Color.Transparent, 1f to Color(1f, 0.92f, 0.86f, 0.22f * press), startY = tl.y, endY = tl.y + kh), tl, ks, kr)
            drawRoundRect(
                Brush.verticalGradient(0f to Color(0.75f, 0.9f, 1f, 0.75f * press), 0.5f to Color.White.copy(alpha = 0.12f * press), 1f to Color(0.75f, 0.9f, 1f, 0.35f * press), startY = tl.y, endY = tl.y + kh),
                tl, ks, kr, style = Stroke(1.dp.toPx()),
            )
        }
    }
}

/**
 * Droplets UI's surface tension: a highlight that moves between items like a drop of water. Its
 * leading edge springs ahead and its trailing edge follows, so it stretches; while stretched the
 * middle pinches into a thin neck. When it lands it splashes, a ring spreading out like a drop
 * hitting water, and it wobbles a little before it settles round.
 */
class Goo internal constructor(
    internal val lead: androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    internal val tail: androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
    internal val splash: androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>,
)

@Composable
fun rememberGoo(selected: Int): Goo {
    val goo = remember {
        Goo(
            androidx.compose.animation.core.Animatable(selected.toFloat()),
            androidx.compose.animation.core.Animatable(selected.toFloat()),
            androidx.compose.animation.core.Animatable(1f),
        )
    }
    androidx.compose.runtime.LaunchedEffect(selected) {
        if (app.wave.music.platform.PrismaLook.previewMotion) { goo.lead.snapTo(selected.toFloat()); goo.tail.snapTo(selected + 0.55f); goo.splash.snapTo(0.3f); return@LaunchedEffect }
        if (goo.lead.value == selected.toFloat() && goo.tail.value == selected.toFloat()) return@LaunchedEffect
        if (app.wave.music.platform.PrismaLook.calm) {
            goo.lead.snapTo(selected.toFloat()); goo.tail.snapTo(selected.toFloat()); return@LaunchedEffect
        }
        kotlinx.coroutines.coroutineScope {
            launch { goo.lead.animateTo(selected.toFloat(), spring(dampingRatio = 0.7f, stiffness = 420f)) }
            launch { goo.tail.animateTo(selected.toFloat(), spring(dampingRatio = 0.82f, stiffness = 190f)) }
            // The splash starts as the front edge arrives.
            launch {
                kotlinx.coroutines.delay(120)
                goo.splash.snapTo(0f)
                goo.splash.animateTo(1f, androidx.compose.animation.core.tween(760, easing = androidx.compose.animation.core.LinearOutSlowInEasing))
            }
        }
    }
    return goo
}

fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGoo(goo: Goo, bounds: List<androidx.compose.ui.geometry.Rect>, selected: Int, color: Color, corner: Float) {
    if (bounds.isEmpty() || bounds.any { it.width <= 0f }) return
    val n = bounds.size
    fun at(f: Float): androidx.compose.ui.geometry.Rect {
        val i = kotlin.math.floor(f).toInt().coerceIn(0, n - 1)
        val j = (i + 1).coerceAtMost(n - 1)
        val t = (f - i).coerceIn(0f, 1f)
        return androidx.compose.ui.geometry.lerp(bounds[i], bounds[j], t)
    }
    val lo = minOf(goo.lead.value, goo.tail.value)
    val hi = maxOf(goo.lead.value, goo.tail.value)
    val target = bounds[selected.coerceIn(0, n - 1)]
    // Landing wobble: a few soft, fading squashes, wide-and-flat then tall-and-thin.
    val sp = goo.splash.value
    val wob = if (sp < 1f) kotlin.math.sin(sp * 3f * kotlin.math.PI.toFloat()) * (1f - sp) * (1f - sp) * 0.06f else 0f
    var left = at(lo).left
    var right = at(hi).right
    val grow = (right - left) * wob / 2f
    left -= grow; right += grow
    val h = target.height * (1f - wob)
    val top = target.top + (target.height - h) / 2f
    val capW = target.width
    val span = right - left
    val s = ((span - capW) / capW.coerceAtLeast(1f)).coerceIn(0f, 1f)
    val r = CornerRadius(minOf(corner, h / 2f))
    if (s < 0.05f) {
        drawRoundRect(color, Offset(left, top), Size(span, h), r)
    } else {
        // Two drops joined by a neck that thins as they pull apart.
        val cw = (capW * (1f - 0.3f * s)).coerceAtMost(span / 2f)
        val ch = h * (1f - 0.1f * s)
        val cy = top + (h - ch) / 2f
        drawRoundRect(color, Offset(left, cy), Size(cw, ch), CornerRadius(minOf(r.x, ch / 2f)))
        drawRoundRect(color, Offset(right - cw, cy), Size(cw, ch), CornerRadius(minOf(r.x, ch / 2f)))
        val neck = h * (1f - 0.55f * s)
        drawRoundRect(color, Offset(left + cw * 0.5f, top + (h - neck) / 2f), Size(span - cw, neck), CornerRadius(neck / 2f))
    }
    // The same soft sheen as the other glass.
    drawRoundRect(
        Brush.verticalGradient(0f to Color.White.copy(alpha = 0.14f), 0.5f to Color.Transparent, startY = top, endY = top + h),
        Offset(left, top), Size(span, h), r,
    )
    // The splash: a ring spreading from where it landed, like tapping the water.
    if (sp < 1f) {
        val c = target.center
        val fade = (1f - sp) * (1f - sp)
        val rr = target.height * 0.45f + sp * target.width * 0.75f
        drawCircle(color.copy(alpha = 0.30f * fade), rr, c, style = androidx.compose.ui.graphics.drawscope.Stroke((3.dp.toPx() * (1f - sp)).coerceAtLeast(0.8f)))
        drawCircle(Color.White.copy(alpha = 0.10f * fade), rr * 0.72f, c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
    }
}
