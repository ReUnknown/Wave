package app.wave.music.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animate
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.ui.backhandler.PredictiveBackHandler
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Canvas
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.VectorConverter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Wave's motion language: one set of curves and springs, so everything moves like one app. */
object WaveMotion {
    /** M3 emphasized curves: things arriving decelerate, things leaving accelerate. */
    val EmphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val EmphasizedAccelerate = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Containers growing out of (and back into) the thing you tapped. */
    @OptIn(ExperimentalSharedTransitionApi::class)
    val ContainerTransform = BoundsTransform { _, _ -> tween(360, easing = Emphasized) }

    /** Small, physical feedback: presses, toggles, icons. */
    fun <T> bouncy() = if (app.wave.music.platform.PrismaLook.reduceMotion) spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
        else spring<T>(dampingRatio = 0.6f, stiffness = Spring.StiffnessMedium)
    fun <T> settle() = spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
}

/** The shared-transition scope that home sets up, so screens can grow out of what you tapped. */
@OptIn(ExperimentalSharedTransitionApi::class)
val LocalSharedTransition = compositionLocalOf<SharedTransitionScope?> { null }

/**
 * Makes this the same "container" as every other element using [key]: when one leaves and the
 * other arrives, the bounds morph between them instead of one just appearing.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
fun Modifier.sharedContainer(
    key: String,
    visibility: AnimatedVisibilityScope?,
    shape: Shape,
    /** The big side (a full screen): shows the top of itself while small, like art unfolding. */
    fromTop: Boolean = false,
): Modifier = composed {
    val shared = LocalSharedTransition.current
    if (shared == null || visibility == null) return@composed this
    with(shared) {
        this@composed.sharedBounds(
            rememberSharedContentState(key),
            visibility,
            boundsTransform = WaveMotion.ContainerTransform,
            resizeMode = if (fromTop) {
                SharedTransitionScope.ResizeMode.scaleToBounds(androidx.compose.ui.layout.ContentScale.FillWidth, androidx.compose.ui.Alignment.TopCenter)
            } else {
                SharedTransitionScope.ResizeMode.scaleToBounds()
            },
            // The big side appears right away and only fades at the very end of shrinking back;
            // the small side does the opposite. So the container always has something in it.
            enter = if (fromTop) fadeIn(tween(110)) else fadeIn(tween(140, delayMillis = 210)),
            exit = if (fromTop) fadeOut(tween(140, delayMillis = 210)) else fadeOut(tween(90)),
            clipInOverlayDuringTransition = OverlayClip(shape),
        )
    }
}

/**
 * Follows the system back gesture before it commits, Android's predictive back: returns the
 * gesture's progress (0..1) to shape the screen with, and runs [onBack] when you let go.
 * If you cancel, the screen springs back.
 */
@Composable
fun predictiveBack(enabled: Boolean = true, resetAfter: Boolean = false, onBack: () -> Unit): () -> Float {
    var progress by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val peeking = LocalPeeking.current
    PredictiveBackHandler(enabled) { events ->
        try {
            events.collect {
                // The screen underneath is about to show: make sure it's drawn.
                peeking?.value = true
                progress = it.progress
            }
            onBack()
            // A screen that stays around after Back (the video, shrunk to the dock) starts straight
            // again next time, instead of where the swipe left it.
            if (resetAfter) progress = 0f
        } catch (e: CancellationException) {
            scope.launch { animate(progress, 0f, animationSpec = WaveMotion.settle()) { v, _ -> progress = v } }
            throw e
        } finally {
            peeking?.value = false
        }
    }
    return { progress }
}

/**
 * True while a back swipe or drag-to-close is uncovering the screen underneath. Screens that are
 * fully covered stop drawing, but must draw again the moment they might be seen.
 */
val LocalPeeking = compositionLocalOf<MutableState<Boolean>?> { null }

/**
 * Whether something has fully covered a screen for a moment (past its opening animation), so the
 * screen underneath can skip drawing. Turns false the instant [covering] does, so the screen is
 * back before anything slides away from in front of it.
 */
@Composable
fun rememberCovered(covering: Boolean, settleMs: Long = 450): Boolean {
    var settled by remember { mutableStateOf(false) }
    LaunchedEffect(covering) {
        settled = false
        if (covering) {
            kotlinx.coroutines.delay(settleMs)
            settled = true
        }
    }
    return covering && settled
}

/** A page being swiped back: shrinks a little, rounds its corners and leans toward the edge. */
fun Modifier.backGesture(progress: () -> Float): Modifier = graphicsLayer {
    // Follows the swipe: the screen shrinks a little toward the far edge, slides with your finger
    // and rounds off, so what's underneath shows around it. Letting go carries on from right here.
    val p = WaveMotion.EmphasizedDecelerate.transform(progress().coerceIn(0f, 1f))
    val scale = 1f - 0.08f * p
    scaleX = scale
    scaleY = scale
    translationX = p * 56.dp.toPx()
    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f)
    shape = RoundedCornerShape(36.dp.toPx() * p)
    clip = p > 0f
    shadowElevation = 16.dp.toPx() * p
}

/**
 * Shows [content] while [visible], with no motion of its own: for things whose coming and going
 * is a shared container morph (see [sharedContainer]).
 */
@Composable
fun MorphVisibility(visible: Boolean, content: @Composable AnimatedVisibilityScope.() -> Unit) {
    AnimatedVisibility(visible, enter = EnterTransition.None, exit = ExitTransition.None, content = content)
}

/**
 * Clickable with a physical press: it squishes a little under your finger and springs back.
 * Clips to [shape] and paints [color] behind the content.
 */
fun Modifier.pressable(
    shape: Shape,
    color: Color = Color.Transparent,
    enabled: Boolean = true,
    pressedScale: Float = 0.92f,
    /** Off for things with their own shape inside (tiles with a caption): no clip, no ripple box. */
    clipAndRipple: Boolean = true,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    if (!app.wave.music.platform.PrismaLook.droplets) {
        val scale by animateFloatAsState(if (pressed) pressedScale else 1f, WaveMotion.bouncy(), label = "press")
        return@composed this
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(if (clipAndRipple) Modifier.clip(shape).background(color, shape) else Modifier)
            .clickable(interactionSource = source, indication = if (clipAndRipple) ripple() else null, enabled = enabled, onClick = onClick)
    }
    // Droplets UI, after Liquid Glass UI: pressing swells the glass instead of shrinking it, the two
    // axes on different springs so it wobbles as it grows (x: ω 17, ζ 0.42; y: ω 12, ζ 0.34), and
    // it follows your finger through a rubber band, up to 10dp, springing home on release
    // (ω 16, ζ 0.6). Stiffness is ω².
    var held by remember { mutableStateOf(false) }
    var width by remember { mutableFloatStateOf(1f) }
    val pull = remember { androidx.compose.animation.core.Animatable(androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Offset.VectorConverter) }
    val scope = rememberCoroutineScope()
    val density = androidx.compose.ui.platform.LocalDensity.current
    val maxPull = with(density) { 10.dp.toPx() }
    // Wide buttons swell less, so a long bar doesn't balloon: about 8dp across, at most 8%.
    val grow = (with(density) { 8.dp.toPx() } / width).coerceIn(0.025f, 0.08f)
    // Like water: pressing swells it (the two axes on different springs, so it wobbles), letting go
    // flicks it into a squash that jiggles back like a drop settling, and dragging stretches it
    // toward your finger and thins it the other way.
    val sx = remember { androidx.compose.animation.core.Animatable(1f) }
    val sy = remember { androidx.compose.animation.core.Animatable(1f) }
    fun rubber(d: Float) = maxPull * kotlin.math.tanh(d / (maxPull * 3f))
    // Ripples: each press drops a ring that spreads out from your finger, like a drop on water.
    val ripples = remember { androidx.compose.runtime.mutableStateListOf<Pair<androidx.compose.ui.geometry.Offset, androidx.compose.animation.core.Animatable<Float, androidx.compose.animation.core.AnimationVector1D>>>() }
    val accent = androidx.compose.material3.MaterialTheme.colorScheme.primary
    val frostHaze = LocalDropletHaze.current
    val ringInk = if (color.alpha > 0.5f) Color.White else androidx.compose.ui.graphics.lerp(accent, Color.White, 0.35f)
    this
        .onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
        .pointerInput(enabled) {
            if (!enabled) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                held = true
                scope.launch { sx.animateTo(1f + grow, spring(dampingRatio = 0.55f, stiffness = 320f)) }
                scope.launch { sy.animateTo(1f + grow * 0.8f, spring(dampingRatio = 0.5f, stiffness = 220f)) }
                if (!app.wave.music.platform.PrismaLook.calm) {
                    // A drop and its echo: a second, fainter ring a moment behind the first.
                    for (lag in listOf(0L, 140L)) {
                        val drop = down.position to androidx.compose.animation.core.Animatable(-lag / 900f)
                        ripples += drop
                        if (ripples.size > 6) ripples.removeAt(0)
                        scope.launch {
                            drop.second.animateTo(1f, tween(900 + lag.toInt(), easing = androidx.compose.animation.core.LinearOutSlowInEasing))
                            ripples.remove(drop)
                        }
                    }
                }
                val start = down.position
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                    if (!ch.pressed) break
                    val d = ch.position - start
                    scope.launch { pull.snapTo(androidx.compose.ui.geometry.Offset(rubber(d.x), rubber(d.y))) }
                }
                held = false
                // Let go: it squashes, then jiggles back (low damping, so it settles like a drop).
                val kick = grow * 5f
                scope.launch { sx.animateTo(1f, spring(dampingRatio = 0.42f, stiffness = 300f), initialVelocity = kick) }
                scope.launch { sy.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 240f), initialVelocity = -kick * 1.1f) }
                scope.launch { pull.animateTo(androidx.compose.ui.geometry.Offset.Zero, spring(dampingRatio = 0.45f, stiffness = 256f)) }
            }
        }
        .graphicsLayer {
            // Pulled toward your finger, it stretches that way and thins the other way.
            val px = kotlin.math.abs(pull.value.x) / maxPull
            val py = kotlin.math.abs(pull.value.y) / maxPull
            scaleX = sx.value * (1f + 0.04f * px - 0.025f * py)
            scaleY = sy.value * (1f + 0.04f * py - 0.025f * px)
            translationX = pull.value.x
            translationY = pull.value.y
        }
        .then(
            if (!clipAndRipple) Modifier
            // A dark see-through button over a picture: the Shuffle / Repeat glass look instead.
            else if (color.red < 0.1f && color.green < 0.1f && color.blue < 0.1f && color.alpha in 0.2f..0.5f)
                Modifier.dropletFrost(shape, frostHaze)
            else if (frostHaze != null && color.alpha in 0.02f..0.3f && app.wave.music.platform.PrismaLook.blur > 0)
                Modifier.clip(shape).hazeEffect(frostHaze) { blurRadius = 22.dp; tints = listOf(dev.chrisbanes.haze.HazeTint(color)); noiseFactor = 0f }
            else Modifier.clip(shape).background(color, shape),
        )
        .then(
            if (!clipAndRipple) Modifier else Modifier.drawWithContent {
                drawContent()
                ripples.forEachIndexed { k, (at, p) ->
                    val t = p.value
                    if (t <= 0f) return@forEachIndexed
                    val echo = if (k % 2 == 1) 0.55f else 1f
                    val far = kotlin.math.hypot(size.width, size.height)
                    val r = far * (0.06f + 0.94f * t)
                    val fade = (1f - t) * (1f - t) * echo
                    // A soft crest in the song's color with a thin bright line inside it.
                    drawCircle(ringInk.copy(alpha = 0.16f * fade), r + 2.dp.toPx(), at, style = androidx.compose.ui.graphics.drawscope.Stroke((8.dp.toPx() * (1f - t)).coerceAtLeast(1f)))
                    drawCircle(Color.White.copy(alpha = 0.18f * fade), r - 1.dp.toPx(), at, style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
                }
            },
        )
        // The glass light (rim, sheen, bevel shading) drawn over the fill only, not the icon.
        .then(if (clipAndRipple && color.alpha > 0.02f) Modifier.dropletRim(shape, gloss = color.alpha > 0.5f && !(color.red < 0.1f && color.green < 0.1f && color.blue < 0.1f), depth = color.alpha < 0.5f) else Modifier)
        .clickable(interactionSource = source, indication = null, enabled = enabled, onClick = onClick)
}

/**
 * Play ⇄ pause that morphs: the two pause bars slide together into the play triangle
 * (each bar becomes one half of it), instead of one icon swapping for the other.
 */
@Composable
fun PlayPauseIcon(playing: Boolean, tint: Color, modifier: Modifier = Modifier, size: Dp = 24.dp) {
    // 0 = pause bars, 1 = play triangle.
    val t by animateFloatAsState(if (playing) 0f else 1f, WaveMotion.bouncy(), label = "playPause")
    Canvas(modifier.size(size)) {
        val k = this.size.minDimension / 24f
        fun lerp(a: Float, b: Float) = a + (b - a) * t
        fun pt(pause: Offset, play: Offset) = Offset(lerp(pause.x, play.x) * k, lerp(pause.y, play.y) * k)
        // Both halves go in one path and overlap a little where they meet, so there's never a
        // hairline seam (in the button's color) down the middle of the triangle.
        val path = Path()
        fun quad(a: Offset, b: Offset, c: Offset, d: Offset) {
            path.moveTo(a.x, a.y)
            path.lineTo(b.x, b.y)
            path.lineTo(c.x, c.y)
            path.lineTo(d.x, d.y)
            path.close()
        }
        // Left bar → left half of the triangle (reaching slightly past the middle).
        quad(
            pt(Offset(6f, 5f), Offset(8f, 5f)),
            pt(Offset(10f, 5f), Offset(14.2f, 8.95f)),
            pt(Offset(10f, 19f), Offset(14.2f, 15.05f)),
            pt(Offset(6f, 19f), Offset(8f, 19f)),
        )
        // Right bar → right half (the point).
        quad(
            pt(Offset(14f, 5f), Offset(13.5f, 8.5f)),
            pt(Offset(18f, 5f), Offset(19f, 12f)),
            pt(Offset(18f, 19f), Offset(19f, 12f)),
            pt(Offset(14f, 19f), Offset(13.5f, 15.5f)),
        )
        drawPath(path, tint)
    }
}
