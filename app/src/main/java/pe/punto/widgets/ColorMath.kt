package pe.punto.widgets

import kotlin.math.abs
import kotlin.math.roundToInt

/** Conversión de colores para el selector. Sin dependencias de Android. */
object ColorMath {
    /** [h] 0..360, [s] y [v] 0..1 */
    fun fromHsv(h: Float, s: Float, v: Float): Int {
        val c = v * s
        val part = (h.coerceIn(0f, 360f) / 60f) % 6f
        val x = c * (1 - abs(part % 2 - 1))
        val (r, g, b) = when (part.toInt()) {
            0 -> Triple(c, x, 0f)
            1 -> Triple(x, c, 0f)
            2 -> Triple(0f, c, x)
            3 -> Triple(0f, x, c)
            4 -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val m = v - c
        fun byte(f: Float) = ((f + m) * 255f).roundToInt().coerceIn(0, 255)
        return (0xFF shl 24) or (byte(r) shl 16) or (byte(g) shl 8) or byte(b)
    }

    fun toHsv(color: Int): FloatArray {
        val r = ((color shr 16) and 255) / 255f
        val g = ((color shr 8) and 255) / 255f
        val b = (color and 255) / 255f
        val max = maxOf(r, g, b)
        val delta = max - minOf(r, g, b)
        var h = when {
            delta == 0f -> 0f
            max == r -> 60f * (((g - b) / delta) % 6f)
            max == g -> 60f * ((b - r) / delta + 2f)
            else -> 60f * ((r - g) / delta + 4f)
        }
        if (h < 0f) h += 360f
        return floatArrayOf(h, if (max == 0f) 0f else delta / max, max)
    }

    fun hex(color: Int) = "#%06X".format(color and 0x00FFFFFF)

    /** "#RRGGBB" (con o sin #) o null */
    fun parse(text: String): Int? {
        val t = text.trim().removePrefix("#")
        if (t.length != 6) return null
        return t.toIntOrNull(16)?.let { it or (0xFF shl 24) }
    }
}
