package app.wave.music.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wave.music.data.Updater
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/** Wave 2.0's launch, waiting to be shown over everything (set by the home screen once it's out). */
object Wave2Launch {
    var release by mutableStateOf<Updater.Release?>(null)
}

private val Night = Color(0xFF050916)
private val Blue = Color(0xFF3F6DFF)
private val Violet = Color(0xFF8B5CF6)
private val Cyan = Color(0xFF22D3EE)
private val Pink = Color(0xFFFF5DA2)
private val Ice = Color(0xFFB9CCFF)

private class Feature(val icon: ImageVector, val title: String, val line: String)

private val features = listOf(
    Feature(Icons.Rounded.AutoAwesome, "A whole new look", "Frosted glass, new home and player"),
    Feature(Icons.Rounded.DownloadForOffline, "Downloads", "Your music with no connection"),
    Feature(Icons.Rounded.Lyrics, "New lyrics", "Full screen, in time with the song"),
    Feature(Icons.Rounded.Dashboard, "Make it yours", "Pick and order your home rows"),
    Feature(Icons.Rounded.LightMode, "Light mode", "Plus high contrast and bigger text"),
    Feature(Icons.Rounded.Translate, "Five languages", "Español, Français, Deutsch and more"),
)

/** 0 before [start], 1 after [end], eased in between. */
private fun stage(t: Float, start: Float, end: Float): Float = ((t - start) / (end - start)).coerceIn(0f, 1f)
private fun easeOut(x: Float) = 1f - (1f - x).pow(3)
/** Overshoots a little, then settles: for things that land. */
private fun backOut(x: Float): Float { val c = 1.9f; val y = x - 1f; return 1f + (c + 1f) * y * y * y + c * y * y }

/**
 * Once, when Wave 2.0 comes out: a full-screen launch. The logo draws itself, "2.0" lands with a
 * shockwave, what's new floats in on frosted tiles, and one button downloads and installs it.
 */
@Composable
fun Wave2LaunchScreen(release: Updater.Release, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val intro = remember { Animatable(0f) }
    val exit = remember { Animatable(0f) }
    var leaving by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { intro.animateTo(1f, tween(3400, easing = LinearEasing)) }
    fun leave() {
        if (leaving) return
        leaving = true
        scope.launch { exit.animateTo(1f, tween(420)); onDismiss() }
    }
    androidx.compose.ui.backhandler.BackHandler { leave() }

    val loop = rememberInfiniteTransition(label = "launch")
    val drift by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "drift")
    val bob by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "bob")
    val glow by loop.animateFloat(0.55f, 1f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "glow")
    val t = intro.value

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = 1f - exit.value
                val s = 1f + exit.value * 0.06f
                scaleX = s; scaleY = s
            }
            .pointerInput(Unit) { detectTapGestures { } }
            .background(Night.copy(alpha = easeOut(stage(t, 0f, 0.1f)))),
    ) {
        val tall = maxHeight > 700.dp
        // Aurora: slow, soft blobs of color drifting behind everything. Each blob is drawn once into
        // its own layer and only moved, so it costs next to nothing per frame.
        val auroraIn = { easeOut(stage(intro.value, 0.04f, 0.35f)) }
        fun p() = drift * 2f * PI.toFloat()
        Aurora(Blue, 0.55f, maxWidth * 1.8f, { 0.25f + 0.12f * sin(p()) }, { 0.22f + 0.05f * sin(p() * 2 + 1f) }, auroraIn)
        Aurora(Violet, 0.45f, maxWidth * 1.7f, { 0.85f + 0.10f * sin(p() + 2f) }, { 0.45f + 0.08f * sin(p() + 0.5f) }, auroraIn)
        Aurora(Cyan, 0.28f, maxWidth * 1.4f, { 0.15f + 0.10f * sin(p() + 4f) }, { 0.78f + 0.05f * sin(p() * 2) }, auroraIn)
        Aurora(Pink, 0.22f, maxWidth * 1.2f, { 0.75f + 0.08f * sin(p() + 3f) }, { 0.95f + 0.04f * sin(p() + 1.5f) }, auroraIn)
        // Little sparks rising, twinkling.
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = stage(t, 0.4f, 0.7f) }) {
            repeat(26) { i ->
                val seed = (i * 7919 % 1000) / 1000f
                val speed = 0.6f + (i % 5) * 0.18f
                val y = (1f - ((drift * speed * 3f + seed) % 1f)) * size.height
                val x = (((i * 0.6180339f) % 1f) * size.width) + sin((drift * 6f + seed) * 2f * PI.toFloat()) * 12f
                val twinkle = 0.25f + 0.75f * ((sin((drift * 18f + seed * 9f) * 2f * PI.toFloat()) + 1f) / 2f)
                drawCircle(Color.White.copy(alpha = 0.55f * twinkle), (1.2f + (i % 3)) * density, Offset(x, y))
            }
        }

        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Not now, tucked in the corner once everything's in.
            Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.CenterEnd) {
                Box(
                    Modifier
                        .graphicsLayer { alpha = stage(t, 0.85f, 1f) }
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { leave() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Close, "Not now", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(20.dp)) }
            }

            Spacer(Modifier.weight(if (tall) 0.6f else 0.2f))

            // The hero: logo drawing itself, a shockwave, and "2.0" landing.
            Box(Modifier.fillMaxWidth().height(if (tall) 250.dp else 200.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height * 0.30f)
                    val wave = stage(t, 0.36f, 0.62f)
                    if (wave in 0.001f..0.999f) {
                        val r = 30.dp.toPx() + easeOut(wave) * size.width * 0.75f
                        drawCircle(Ice.copy(alpha = 0.5f * (1f - wave)), r, center, style = Stroke(3.dp.toPx() * (1f - wave) + 0.5f))
                        drawCircle(Violet.copy(alpha = 0.3f * (1f - wave)), r * 0.7f, center, style = Stroke(2.dp.toPx() * (1f - wave) + 0.5f))
                    }
                    val halo = stage(t, 0.25f, 0.45f) * glow
                    drawCircle(Brush.radialGradient(listOf(Blue.copy(alpha = 0.55f * halo), Color.Transparent), center, 90.dp.toPx()), 90.dp.toPx(), center)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DrawnWaveMark(stage(t, 0.02f, 0.30f), stage(t, 0.10f, 0.38f), Modifier.size(if (tall) 76.dp else 60.dp))
                    val land = stage(t, 0.36f, 0.56f)
                    Text(
                        "2.0",
                        Modifier.graphicsLayer {
                            val s = 0.5f + 0.5f * backOut(land)
                            scaleX = s; scaleY = s
                            alpha = easeOut(stage(t, 0.36f, 0.44f))
                            translationY = (1f - easeOut(land)) * 40.dp.toPx()
                        },
                        style = TextStyle(
                            brush = Brush.linearGradient(listOf(Color.White, Ice, Violet.copy(alpha = 0.9f).compositeOverWhite())),
                            fontSize = if (tall) 104.sp else 84.sp,
                            fontWeight = FontWeight.Black,
                            letterSpacing = (-3).sp,
                        ),
                    )
                    Text(
                        "WAVE 2.0 IS HERE",
                        Modifier.graphicsLayer {
                            val a = easeOut(stage(t, 0.52f, 0.66f))
                            alpha = a
                            translationY = (1f - a) * 12.dp.toPx()
                        },
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 4.sp,
                    )
                }
            }

            Spacer(Modifier.weight(if (tall) 0.5f else 0.2f))

            // What's new, on frosted tiles that float in one by one, then bob gently.
            Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                features.chunked(2).forEachIndexed { row, pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEachIndexed { col, f ->
                            val i = row * 2 + col
                            val inP = stage(t, 0.58f + i * 0.045f, 0.74f + i * 0.045f)
                            FeatureTile(
                                f,
                                Modifier.weight(1f).graphicsLayer {
                                    val e = easeOut(inP)
                                    alpha = e
                                    val s = 0.88f + 0.12f * backOut(inP)
                                    scaleX = s; scaleY = s
                                    translationY = (1f - e) * 48.dp.toPx() + sin((bob + i * 0.17f) * 2f * PI.toFloat()) * 3.dp.toPx() * e
                                },
                                compact = !tall,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.weight(if (tall) 0.6f else 0.3f))

            // The button: shimmering, filling up as it downloads, then Install.
            val cta = easeOut(stage(t, 0.82f, 1f))
            Column(
                Modifier.widthIn(max = 460.dp).graphicsLayer { alpha = cta; translationY = (1f - cta) * 30.dp.toPx() },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LaunchButton(release, shimmer = { drift })
                Text(
                    "Your account, likes and settings come along. Love this look? 2.0 keeps it as its Legacy style.",
                    Modifier.padding(top = 12.dp, start = 8.dp, end = 8.dp),
                    color = Color.White.copy(alpha = 0.6f),
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    textAlign = TextAlign.Center,
                )
                Text(
                    "Not now",
                    Modifier
                        .padding(top = 6.dp)
                        .clip(CircleShape)
                        .clickable(remember { MutableInteractionSource() }, null) { leave() }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private fun Color.compositeOverWhite(): Color = Color(
    red = red * alpha + (1f - alpha), green = green * alpha + (1f - alpha), blue = blue * alpha + (1f - alpha),
)

/** One aurora blob of [diameter], centered at ([fx], [fy]) as fractions of the screen. */
@Composable
private fun androidx.compose.foundation.layout.BoxWithConstraintsScope.Aurora(color: Color, strength: Float, diameter: androidx.compose.ui.unit.Dp, fx: () -> Float, fy: () -> Float, fade: () -> Float) {
    val w = maxWidth
    val h = maxHeight
    Box(
        Modifier
            .size(diameter)
            .graphicsLayer {
                translationX = (w * fx() - diameter / 2).toPx()
                translationY = (h * fy() - diameter / 2).toPx()
                alpha = fade()
            }
            .background(Brush.radialGradient(listOf(color.copy(alpha = strength), Color.Transparent))),
    )
}

/** Wave's logo, its two waves drawing themselves left to right. */
@Composable
private fun DrawnWaveMark(first: Float, second: Float, modifier: Modifier) {
    Canvas(modifier) {
        val s = size.width / 60f
        fun wave(y: Float) = Path().apply {
            moveTo((26 - 24) * s, (y - 26) * s)
            quadraticTo((40 - 24) * s, (y - 38) * s, (53 - 24) * s, (y - 26) * s)
            quadraticTo((66 - 24) * s, (y - 14) * s, (80 - 24) * s, (y - 26) * s)
        }
        val stroke = Stroke(width = 6.5f * s, cap = StrokeCap.Round)
        val brush = Brush.horizontalGradient(listOf(Color.White, Ice))
        listOf(wave(44f) to first, wave(62f) to second).forEach { (path, p) ->
            if (p <= 0f) return@forEach
            val e = easeOut(p)
            val measure = PathMeasure().apply { setPath(path, false) }
            val part = Path()
            measure.getSegment(0f, measure.length * e, part, true)
            drawPath(part, brush, style = stroke)
        }
    }
}

@Composable
private fun FeatureTile(f: Feature, modifier: Modifier, compact: Boolean) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.11f), Color.White.copy(alpha = 0.05f))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.04f))), shape)
            .padding(horizontal = 14.dp, vertical = if (compact) 10.dp else 14.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
    ) {
        Box(
            Modifier.size(if (compact) 30.dp else 34.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Blue.copy(alpha = 0.9f), Violet.copy(alpha = 0.9f)))),
            contentAlignment = Alignment.Center,
        ) { Icon(f.icon, null, tint = Color.White, modifier = Modifier.size(if (compact) 17.dp else 19.dp)) }
        Text(f.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        if (!compact) Text(f.line, color = Color.White.copy(alpha = 0.62f), fontSize = 12.sp, lineHeight = 15.sp, maxLines = 2)
    }
}

/** Get Wave 2.0 → Downloading (the button fills up) → Install, pulsing to be tapped. */
@Composable
private fun LaunchButton(release: Updater.Release, shimmer: () -> Float) {
    val scope = rememberCoroutineScope()
    val update by Updater.state.collectAsState()
    val state = update
    val downloading = state is Updater.State.Downloading && state.release.version == release.version
    val ready = state is Updater.State.Ready && state.release.version == release.version
    val progress = if (downloading) (state as Updater.State.Downloading).progress else if (ready) 1f else 0f
    val label = when {
        downloading -> "Downloading ${(progress * 100).toInt()}%"
        ready -> "Install Wave 2.0"
        else -> "Get Wave 2.0"
    }
    val pulse = rememberInfiniteTransition(label = "pulse")
    val beat by pulse.animateFloat(1f, if (ready) 1.04f else 1f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "beat")
    val shape = CircleShape
    Box(
        Modifier
            .fillMaxWidth()
            .height(60.dp)
            .graphicsLayer { scaleX = beat; scaleY = beat }
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(Blue, Violet, Pink.copy(alpha = 0.9f))))
            .drawWithContent {
                // Downloading: the button lightens from left to right as it fills.
                if (downloading) drawRect(Color.Black.copy(alpha = 0.28f), Offset(size.width * progress, 0f), size.copy(width = size.width * (1f - progress)))
                // A band of light sweeping across, now and then.
                val band = size.width * 0.35f
                val x = ((shimmer() * 5f) % 1f) * (size.width + band * 2) - band
                drawRect(
                    Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent), Offset(x - band / 2, 0f), Offset(x + band / 2, size.height)),
                )
                drawContent()
            }
            .clickable(enabled = !downloading) {
                if (ready) Updater.install((state as Updater.State.Ready).file) else scope.launch { Updater.download(release) }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
    }
}
