package app.wave.music.ui.components

import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder

actual val liquidLensSupported: Boolean = true

private val effect by lazy { RuntimeEffect.makeForShader(LIQUID_LENS_SKSL) }

actual fun liquidLensEffect(o: LensOptics): RenderEffect? {
    val b = RuntimeShaderBuilder(effect)
    b.uniform("size", o.width, o.height)
    b.uniform("radius", o.radius)
    b.uniform("bevel", o.bevel)
    b.uniform("refraction", o.refraction)
    b.uniform("dispersion", o.dispersion)
    b.uniform("rim", o.rim)
    b.uniform("topRefl", o.topReflection)
    b.uniform("inner", o.innerShading)
    b.uniform("caustic", o.caustic)
    b.uniform("dark", if (o.dark) 1f else 0f)
    b.uniform("px", o.pixel)
    b.uniform("pulse", o.pulse)
    return ImageFilter.makeRuntimeShader(b, "content", null).asComposeRenderEffect()
}
