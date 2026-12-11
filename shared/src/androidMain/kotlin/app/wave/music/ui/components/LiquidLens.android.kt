package app.wave.music.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect

actual val liquidLensSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

actual fun liquidLensEffect(o: LensOptics): RenderEffect? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    val s = RuntimeShader(LIQUID_LENS_SKSL)
    s.setFloatUniform("size", o.width, o.height)
    s.setFloatUniform("radius", o.radius)
    s.setFloatUniform("bevel", o.bevel)
    s.setFloatUniform("refraction", o.refraction)
    s.setFloatUniform("dispersion", o.dispersion)
    s.setFloatUniform("rim", o.rim)
    s.setFloatUniform("topRefl", o.topReflection)
    s.setFloatUniform("inner", o.innerShading)
    s.setFloatUniform("caustic", o.caustic)
    s.setFloatUniform("dark", if (o.dark) 1f else 0f)
    s.setFloatUniform("px", o.pixel)
    s.setFloatUniform("pulse", o.pulse)
    return android.graphics.RenderEffect.createRuntimeShaderEffect(s, "content").asComposeRenderEffect()
}
