package app.wave.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import app.wave.music.platform.PrismaLook
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Prisma's frosted glass, following Customize › Blur: full, light (less blur, a little more
 * tint), or off (a solid [solid] fill, fading out too when [progressive]).
 */
fun Modifier.glass(
    state: HazeState?,
    radius: Dp,
    background: Color,
    tints: List<HazeTint>,
    solid: Color,
    progressive: Boolean = false,
    /** Droplets UI applies here: clearer glass that lets more of what's behind through. */
    droplet: Boolean = false,
    /** Droplets: a wash of this color (the song's) through the glass. */
    dropletAccent: Color? = null,
    /** Droplets in dark mode: how much darker the glass is (menus go darker than the bar). */
    dropletShade: Float = 0.16f,
): Modifier {
    val level = PrismaLook.blur
    if (droplet && PrismaLook.droplets && state != null && level > 0) {
        return hazeEffect(state) {
            // Clearer than the frosted look, but with enough blur and tint that words over busy
            // covers still read. Light mode gets a milkier white so it doesn't go grey.
            blurRadius = radius * 0.75f
            backgroundColor = background
            this.tints = tints.map { HazeTint(it.color.copy(alpha = it.color.alpha * (if (PrismaLook.lightUi) 0.6f else 0.85f))) } + HazeTint(if (PrismaLook.lightUi) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = dropletShade)) +
                (dropletAccent?.let { listOf(HazeTint(it.copy(alpha = if (PrismaLook.lightUi) 0.06f else 0.08f))) } ?: emptyList())
            noiseFactor = 0f
        }
    }
    if (state == null || level == 0) {
        return if (progressive) background(Brush.verticalGradient(0f to solid, 0.6f to solid.copy(alpha = solid.alpha * 0.7f), 1f to Color.Transparent))
        else background(solid)
    }
    return hazeEffect(state) {
        blurRadius = if (level == 1) radius * 0.45f else radius
        backgroundColor = background
        this.tints = if (level == 1) tints + HazeTint(solid.copy(alpha = 0.25f)) else tints
        noiseFactor = 0f
        if (progressive) this.progressive = HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f, preferPerformance = true)
    }
}


/**
 * Droplets UI: the edge of a pane. A soft sheen over the top and a single faint rim, a touch
 * brighter at the top with the song's color at the bottom. It brightens a little on the beat.
 * [shape] is read every frame, so menus growing out of a button keep it.
 */
fun Modifier.dropletRim(
    shape: androidx.compose.ui.graphics.Shape,
    accent: Color? = null,
    gloss: Boolean = false,
    /** A small button's body: a touch lighter at the top and darker at the bottom, so it reads as
     * a thick piece of glass even over a plain dark background. */
    depth: Boolean = false,
): Modifier =
    if (!PrismaLook.droplets) this else drawWithContent {
        drawContent()
        val outline = shape.createOutline(size, layoutDirection, this)
        val path = androidx.compose.ui.graphics.Path().apply { addOutline(outline) }
        val b = outline.bounds
        if (b.width <= 0f || b.height <= 0f) return@drawWithContent
        val light = PrismaLook.lightUi
        if (depth) drawPath(
            path,
            Brush.verticalGradient(
                0f to Color.White.copy(alpha = if (light) 0.30f else 0.07f),
                0.5f to Color.Transparent,
                1f to Color.Black.copy(alpha = if (light) 0.05f else 0.12f),
                startY = b.top, endY = b.bottom,
            ),
        )
        val beat = 1f + PrismaLook.pulse * 0.45f
        // Soft sheen over the top.
        drawPath(path, Brush.verticalGradient(0f to Color.White.copy(alpha = if (light) 0.18f else if (gloss) 0.08f else 0.035f), 0.4f to Color.Transparent, startY = b.top, endY = b.bottom))
        // The rim: faint, a touch brighter at the top, the song's color whispering at the bottom.
        // In light mode a white rim vanishes, so it's a soft dark line with light along the top.
        val top = if (light) Color.White.copy(alpha = 0.7f) else Color.White.copy(alpha = (0.11f * beat).coerceAtMost(1f))
        val mid = if (light) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.06f)
        val low = accent?.copy(alpha = ((if (light) 0.30f else 0.20f) * beat).coerceAtMost(1f)) ?: (if (light) Color.Black.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.10f))
        drawPath(
            path,
            Brush.verticalGradient(0f to top, 0.5f to mid, 1f to low, startY = b.top, endY = b.bottom),
            style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
        )
    }

/** Droplets: only the beat ring (for surfaces whose edge the lens shader already draws). */
fun Modifier.dropletBeatRing(shape: androidx.compose.ui.graphics.Shape, accent: Color?): Modifier =
    if (!PrismaLook.droplets) this else drawWithContent {
        drawContent()
        val ring = PrismaLook.beatRing
        if (ring >= 1f) return@drawWithContent
        val outline = shape.createOutline(size, layoutDirection, this)
        val path = androidx.compose.ui.graphics.Path().apply { addOutline(outline) }
        val b = outline.bounds
        val glow = accent?.let { androidx.compose.ui.graphics.lerp(it, Color.White, if (PrismaLook.lightUi) 0.15f else 0.45f) } ?: Color.White
        clipPath(path) {
            val far = kotlin.math.hypot(b.width, b.height) / 2f
            val r = far * (0.15f + 0.85f * ring)
            val fade = (1f - ring) * (1f - ring)
            drawCircle(glow.copy(alpha = 0.07f * fade), r, b.center, style = androidx.compose.ui.graphics.drawscope.Stroke((10.dp.toPx() * (1f - ring)).coerceAtLeast(1f)))
            drawCircle(Color.White.copy(alpha = 0.035f * fade), r - 4.dp.toPx(), b.center, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5.dp.toPx()))
        }
    }
