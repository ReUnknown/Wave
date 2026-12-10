package app.wave.music.ui.components

import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.addOutline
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
): Modifier {
    val level = PrismaLook.blur
    if (droplet && PrismaLook.droplets && state != null && level > 0) {
        return hazeEffect(state) {
            blurRadius = radius * 0.6f
            backgroundColor = background
            // Mostly clear: a thin wash of the old tint and a little white, like water.
            this.tints = tints.map { HazeTint(it.color.copy(alpha = it.color.alpha * 0.4f)) } + HazeTint(Color.White.copy(alpha = 0.05f)) +
                (dropletAccent?.let { listOf(HazeTint(it.copy(alpha = 0.10f))) } ?: emptyList())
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
 * Droplets UI: the edge of a pane of thick glass. A faint rim (no bright white outline), and just
 * inside it a thin second line along the top and bottom where the glass bends the light, the way
 * liquid glass refracts at its curved edge. A soft sheen on top; solid buttons ([gloss]) get a
 * little more, like a bead of colored water. [shape] is read every frame, so menus growing out of
 * a button keep it.
 */
fun Modifier.dropletRim(
    shape: androidx.compose.ui.graphics.Shape,
    /** The song's color, faintly in the bottom of the rim. */
    accent: Color? = null,
    gloss: Boolean = false,
): Modifier =
    if (!PrismaLook.droplets) this else drawWithContent {
        drawContent()
        val outline = shape.createOutline(size, layoutDirection, this)
        val path = androidx.compose.ui.graphics.Path().apply { addOutline(outline) }
        val b = outline.bounds
        if (b.width <= 0f || b.height <= 0f) return@drawWithContent
        // Soft sheen over the top.
        drawPath(path, Brush.verticalGradient(0f to Color.White.copy(alpha = if (gloss) 0.14f else 0.05f), 0.5f to Color.Transparent, startY = b.top, endY = b.bottom))
        // The rim: faint, a touch brighter at the top, the song's color whispering at the bottom.
        val low = accent?.copy(alpha = 0.22f) ?: Color.White.copy(alpha = 0.10f)
        drawPath(
            path,
            Brush.verticalGradient(0f to Color.White.copy(alpha = 0.20f), 0.5f to Color.White.copy(alpha = 0.06f), 1f to low, startY = b.top, endY = b.bottom),
            style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()),
        )

    }
