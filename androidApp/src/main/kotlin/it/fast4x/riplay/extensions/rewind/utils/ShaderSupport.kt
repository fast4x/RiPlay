package it.fast4x.riplay.extensions.rewind.utils

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.mikepenz.hypnoticcanvas.shaderBackground
import com.mikepenz.hypnoticcanvas.shaders.Shader
import timber.log.Timber

/**
 * Compiling an AGSL shader can fail on some devices/GPU drivers. The exception is
 * thrown by the library while composing the background (`RuntimeShader(sksl)`), so
 * it crashes the whole app and, because the shader of a tile was picked randomly,
 * only a part of the users was affected.
 *
 * Every shader is validated once and, when it can not be compiled on the current
 * device, the plain gradient is used instead.
 */
private val shaderSupport = mutableMapOf<String, Boolean>()

private fun isShaderSupported(shader: Shader): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
    shaderSupport[shader.name]?.let { return it }
    val supported = runCatching { RuntimeShader(shader.sksl) }.isSuccess
    shaderSupport[shader.name] = supported
    if (!supported) {
        Timber.w("Rewind: the shader %s is not supported on this device", shader.name)
    }
    return supported
}

/**
 * Same as [shaderBackground] but it never crashes: if the device can not compile
 * the shader (or it runs an Android version without AGSL support) the given
 * [fallbackBrush] is drawn instead.
 */
@Composable
fun Modifier.safeShaderBackground(shader: Shader, fallbackBrush: Brush): Modifier {
    val supported = remember(shader) { isShaderSupported(shader) }
    return if (supported) {
        shaderBackground(shader = shader, fallback = { fallbackBrush })
    } else {
        background(fallbackBrush)
    }
}

/**
 * Deterministic gradient for a year: it is always the same for the same year and
 * it costs a single draw call (no shader compilation, no per frame animation).
 */
fun rewindYearBrush(year: Int): Brush =
    Brush.linearGradient(rewindPalettes[Math.floorMod(year, rewindPalettes.size)])

private val rewindPalettes = listOf(
    listOf(Color(0xFFE91E63), Color(0xFF9C27B0), Color(0xFF3F51B5)),
    listOf(Color(0xFF1DB954), Color(0xFF0F9B8E), Color(0xFF134E5E)),
    listOf(Color(0xFFFF9800), Color(0xFFFF5722), Color(0xFF9C27B0)),
    listOf(Color(0xFF2196F3), Color(0xFF0D47A1), Color(0xFF1A237E)),
    listOf(Color(0xFFE7D858), Color(0xFF733B81), Color(0xFF3F51B5)),
    listOf(Color(0xFF00BCD4), Color(0xFF3F51B5), Color(0xFF673AB7))
)
