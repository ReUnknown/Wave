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
