package app.wave.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import dev.chrisbanes.haze.hazeEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import app.wave.music.platform.PrismaLook

/** The lens settings, from Liquid Glass UI's hero optics, in pixels. */
class LensOptics(
    val width: Float,
    val height: Float,
    val radius: Float,
    val bevel: Float,
    val refraction: Float,
    val dispersion: Float = 0.12f,
    val rim: Float = 0.55f,
    val topReflection: Float = 0.3f,
    val innerShading: Float = 0.04f,
    val caustic: Float = 0.08f,
    val dark: Boolean = true,
    val pixel: Float = 1f,
    val pulse: Float = 0f,
)

/**
 * A refraction shader over this layer's own content (the blurred backdrop the glass draws), or
 * null where the platform can't run one (Android before 13). Ported from Liquid Glass UI's WebGL
 * shader: a rounded-rect bevel that bends what's behind toward the middle (refraction grows as
 * edge^1.6), splits the colors a little at the rim (dispersion), shades the bevel, reflects light
 * across the top, and draws a thin cool rim lit from above plus a warm caustic along the bottom.
 */
expect fun liquidLensEffect(o: LensOptics): RenderEffect?

/** Whether the real lens can run here; elsewhere Droplets falls back to drawn rims. */
expect val liquidLensSupported: Boolean

/** The shader both platforms compile (AGSL on Android, SkSL on computers: the same language). */
internal const val LIQUID_LENS_SKSL = """
uniform shader content;
uniform float2 size;
uniform float radius;
uniform float bevel;
uniform float refraction;
uniform float dispersion;
uniform float rim;
uniform float topRefl;
uniform float inner;
uniform float caustic;
uniform float dark;
uniform float px;
uniform float pulse;

float sdf(float2 p) {
    float2 c = size * 0.5;
    float2 q = abs(p - c) - (c - float2(radius));
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
}

float2 inside(float2 p) { return clamp(p, float2(0.5), size - float2(0.5)); }

half4 main(float2 p) {
    float d = sdf(p);
    if (d > 0.0) return content.eval(p);
    float e = 0.75;
    float2 g = float2(sdf(p + float2(e, 0.0)) - sdf(p - float2(e, 0.0)), sdf(p + float2(0.0, e)) - sdf(p - float2(0.0, e)));
    float2 n = g / max(length(g), 0.0001);
    // 1 at the rim, 0 once past the bevel; the bevel's curve is edge^(1/1.4).
    float edge = pow(1.0 - clamp(-d / bevel, 0.0, 1.0), 1.0 / 1.4);
    float k = pow(edge, 1.6) * refraction;
    float sp = dispersion * 0.35;
    float4 mid = float4(content.eval(inside(p - n * k)));
    float r = float(content.eval(inside(p - n * k * (1.0 + sp))).r);
    float b = float(content.eval(inside(p - n * k * (1.0 - sp))).b);
    float3 col = float3(r, mid.g, b);
    float a = mid.a;
    // Over dark things (black, brown, a dark video) a bright rim and top light glare, so in dark
    // mode they fade with how dark what's behind is.
    float lum = dot(col, float3(0.299, 0.587, 0.114)) / max(a, 0.001);
    float calm = mix(1.0, mix(0.3, 1.0, smoothstep(0.05, 0.4, lum)), dark);
    // Shading inside the bevel, so it reads as thick glass.
    col *= 1.0 - inner * edge;
    // Light across the top.
    float ty = p.y / size.y;
    col += float3(topRefl * 0.14 * calm * smoothstep(0.6, -0.05, ty) * (0.35 + 0.65 * edge)) * a;
    // A warm caustic where light gathers in the bottom of the bevel.
    col += float3(1.0, 0.92, 0.86) * caustic * smoothstep(0.72, 0.98, ty) * edge;
    // The rim: a hairline, lit from above (leaning left), cool-tinted. It brightens a touch on the beat.
    float w = max(px * 1.1, 1.0);
    float rimMask = smoothstep(w * 1.8, 0.0, -d);
    float lit = clamp(dot(n, normalize(float2(-0.4, -1.0))) * 0.5 + 0.5, 0.0, 1.0);
    float fres = pow(edge, 6.0) * 0.02;
    float3 tint = mix(float3(1.0), float3(0.12, 0.6, 1.2), 0.85);
    float rimA = rim * (0.25 + 0.75 * lit) * rimMask * mix(0.7, 1.0, dark) * calm * (1.0 + pulse * 0.45);
    // Dark: a cool, light rim. Light: a white rim would vanish, so it's darker below, white on top.
    float3 rimCol = mix(mix(col * 0.72, float3(1.0), lit * lit), tint * 0.6 + float3(0.4), dark);
    col = mix(col, rimCol, clamp(rimA * 0.45, 0.0, 1.0)) + float3(fres * calm);
    a = max(a, rimA * 0.5);
    return half4(min(col, float3(a)), a);
}
"""

/**
 * Droplets UI: the glass bends what's behind it at its edges, like Liquid Glass UI. On platforms
 * without the shader it draws the rim instead ([dropletRim]). [refraction] in dp.
 */
fun Modifier.liquidGlass(
    shape: Shape,
    accent: Color? = null,
    gloss: Boolean = false,
    refraction: Float = 18f,
): Modifier {
    if (!PrismaLook.droplets) return this
    if (!liquidLensSupported) return dropletRim(shape, accent, gloss)
    return graphicsLayer {
        if (size.width < 2f || size.height < 2f) return@graphicsLayer
        val outline = shape.createOutline(size, androidx.compose.ui.unit.LayoutDirection.Ltr, this)
        val radius = ((outline as? Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 0f).coerceAtMost(minOf(size.width, size.height) / 2f)
        val bevel = minOf(16.dp.toPx(), minOf(size.width, size.height) * 0.32f)
        renderEffect = liquidLensEffect(
            LensOptics(
                size.width, size.height, radius, bevel,
                refraction = refraction.dp.toPx() * (bevel / 16.dp.toPx()).coerceIn(0.4f, 1f),
                topReflection = if (gloss) 0.32f else 0.2f,
                dark = !PrismaLook.lightUi,
                pixel = density,
                pulse = PrismaLook.pulse,
            ),
        )
        clip = true
        this.shape = shape
    }
}

/**
 * Droplets: a small glass button's body, the Shuffle / Repeat look: a light, see-through tint over
 * whatever blur is behind, with a faint glass edge and soft sheen. Over pictures (covers, videos)
 * a soft dark layer goes under it first so the icon still reads. Put it first inside the
 * button's Box and pass the button Color.Transparent.
 */
@androidx.compose.runtime.Composable
fun androidx.compose.foundation.layout.BoxScope.DropletFill(shape: Shape, fill: Color, accent: Color? = null) {
    val overImage = fill.red < 0.1f && fill.green < 0.1f && fill.blue < 0.1f && fill.alpha >= 0.2f
    val haze = LocalDropletHaze.current
    androidx.compose.foundation.layout.Box(
        Modifier.matchParentSize()
            .then(
                if (overImage) Modifier.dropletFrost(shape, haze)
                else if (haze != null && PrismaLook.blur > 0) Modifier.clip(shape).hazeEffect(haze) { blurRadius = 22.dp; tints = listOf(dev.chrisbanes.haze.HazeTint(fill)); noiseFactor = 0f }
                else Modifier.background(fill, shape),
            )
            .dropletRim(shape, accent, depth = true),
    )
}

/** Droplets: the fill a small glass button gets, the same as Shuffle and Repeat. */
val dropletButtonFill: Color get() = if (PrismaLook.lightUi) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.08f)


/**
 * Droplets: the blur behind small glass buttons, where the screen has one to offer (the player's
 * cover, an album's photo). Without it, buttons get a frosted tint instead.
 */
val LocalDropletHaze = androidx.compose.runtime.staticCompositionLocalOf<dev.chrisbanes.haze.HazeState?> { null }

/** Droplets: a dark, frosted button body over a picture: the picture blurred behind it if possible. */
fun Modifier.dropletFrost(shape: Shape, haze: dev.chrisbanes.haze.HazeState?): Modifier =
    if (haze != null && PrismaLook.blur > 0) clip(shape).hazeEffect(haze) {
        blurRadius = 20.dp
        tints = listOf(dev.chrisbanes.haze.HazeTint(Color.Black.copy(alpha = 0.22f)), dev.chrisbanes.haze.HazeTint(Color.White.copy(alpha = 0.08f)))
        noiseFactor = 0f
    }
    else background(Color.Black.copy(alpha = 0.2f), shape).background(Color.White.copy(alpha = 0.1f), shape)
