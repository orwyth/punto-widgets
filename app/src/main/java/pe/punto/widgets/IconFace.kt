package pe.punto.widgets

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.AdaptiveIconDrawable
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/** Lo que la persona elige para el icono de un acceso directo. */
data class IconDesign(
    val detail: Int = 22,       // puntos por lado
    val colors: Int = 0,        // 0 los de la app, 1 blanco, 2 rojo, 3 plata
    val background: Int = 0,
    val shape: Int = 1,         // 0 cuadrada, 1 redondeada, 2 círculo
    val invert: Boolean = false,
) {
    companion object {
        val COLORS = listOf("De la app" to 0, "Blanco" to 0xFFF2F2F2.toInt(), "Rojo" to 0xFFD71921.toInt(), "Plata" to 0xFFC9CED8.toInt())
        val BACKGROUNDS = listOf("Negro" to 0xFF101012.toInt(), "Grafito" to 0xFF26262B.toInt(), "Blanco" to 0xFFECECEF.toInt(), "Noche" to 0xFF0F1B2D.toInt())
    }
}

object IconFace {
    /** el icono real de la app, a 256 px y solo la parte que el teléfono deja ver */
    fun appIcon(pm: PackageManager, pkg: String): Bitmap {
        val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val drawable = pm.getApplicationIcon(pkg)
        if (drawable is AdaptiveIconDrawable) drawable.setBounds(-64, -64, 320, 320) else drawable.setBounds(0, 0, 256, 256)
        drawable.draw(Canvas(bmp))
        return bmp
    }

    private fun distance(a: Int, b: Int): Float {
        val r = ((a shr 16) and 255) - ((b shr 16) and 255)
        val g = ((a shr 8) and 255) - ((b shr 8) and 255)
        val bl = (a and 255) - (b and 255)
        return sqrt((r * r + g * g + bl * bl).toFloat()) / 441.7f
    }

    /** Dibuja [source] como matriz de puntos sobre un cuadrado de [size] px (tamaño de icono adaptable). */
    fun render(source: Bitmap, design: IconDesign, size: Int = 432): Bitmap {
        val bg = IconDesign.BACKGROUNDS[design.background.coerceIn(0, IconDesign.BACKGROUNDS.lastIndex)].second
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.drawColor(bg)
        val n = design.detail.coerceIn(8, 40)
        val area = size * 0.58f
        val pitch = area / n
        val x0 = (size - area) / 2f
        val small = Bitmap.createScaledBitmap(source, n, n, true)
        val px = IntArray(n * n)
        small.getPixels(px, 0, n, 0, 0, n, n)
        // color de fondo de la app: el promedio del borde
        var br = 0L; var bgn = 0L; var bb = 0L; var count = 0
        for (i in 0 until n) for (j in 0 until n) {
            if (i != 0 && j != 0 && i != n - 1 && j != n - 1) continue
            val p = px[j * n + i]
            if ((p ushr 24) < 128) continue
            br += (p shr 16) and 255; bgn += (p shr 8) and 255; bb += p and 255; count++
        }
        val edge = if (count > 0) (0xFF shl 24) or ((br / count).toInt() shl 16) or ((bgn / count).toInt() shl 8) or (bb / count).toInt() else 0
        val diffs = FloatArray(n * n) { i ->
            val p = px[i]
            if ((p ushr 24) < 77) 0f else if (count == 0) 1f else distance(p, edge)
        }
        val high = max(diffs.sortedArray()[((diffs.size - 1) * 0.95f).toInt()], 0.12f)
        val fixed = IconDesign.COLORS[design.colors.coerceIn(0, IconDesign.COLORS.lastIndex)].second
        val light = (((bg shr 16) and 255) * 0.299f + ((bg shr 8) and 255) * 0.587f + (bg and 255) * 0.114f) > 140
        val off = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (light) 0x26000000 else 0x26F2F2F2 }
        val on = Paint(Paint.ANTI_ALIAS_FLAG)
        val corner = area / 2f * when (design.shape) { 0 -> 0f; 2 -> 1f; else -> 0.42f }
        fun inside(x: Float, y: Float): Boolean {
            if (corner <= 0f) return true
            val dx = max(max(x0 + corner - x, x - (x0 + area - corner)), 0f)
            val dy = max(max(x0 + corner - y, y - (x0 + area - corner)), 0f)
            return dx * dx + dy * dy <= corner * corner
        }
        for (row in 0 until n) for (col in 0 until n) {
            val cx = x0 + (col + 0.5f) * pitch
            val cy = x0 + (row + 0.5f) * pitch
            if (!inside(cx, cy)) continue
            var amount = min(1f, diffs[row * n + col] / high)
            if (design.invert) amount = 1f - amount
            if (amount < 0.08f) {
                c.drawCircle(cx, cy, pitch * 0.12f, off)
                continue
            }
            val p = px[row * n + col]
            on.color = if (fixed != 0) fixed else if ((p ushr 24) < 77) (if (light) 0xFF202024.toInt() else 0xFFF2F2F2.toInt()) else p or (0xFF shl 24)
            c.drawCircle(cx, cy, pitch * (0.16f + 0.30f * sqrt(amount)), on)
        }
        return out
    }
}
