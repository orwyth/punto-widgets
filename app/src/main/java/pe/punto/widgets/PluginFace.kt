package pe.punto.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Dibuja el diseño de un plugin. Las cajas van en porcentaje del área interior del widget. */
object PluginFace {
    private const val MAX_GRID = 400

    fun draw(w: Int, h: Int, s: Style, d: Float, design: Design, values: Map<String, String>, icon: Int): Bitmap {
        val bmp = Faces.background(w, h, s, d)
        val c = Canvas(bmp)
        val pad = Faces.padding(14f, 0.1f, w, h, d, s)
        val iw = (w - 2 * pad) / 100f
        val ih = (h - 2 * pad) / 100f
        for (e in design.elements) {
            val box = RectF(pad + e.x * iw, pad + e.y * ih, pad + (e.x + e.w) * iw, pad + (e.y + e.h) * ih)
            element(c, e, box, s, d, values, icon)
        }
        return bmp
    }

    private fun color(name: String, s: Style) = when (name) {
        "tenue" -> s.dim
        "apagado" -> s.off
        "acento" -> s.accent
        else -> s.fg
    }

    private fun number(template: String, values: Map<String, String>): Float =
        PluginRules.resolve(template, values).replace("%", "").trim().toFloatOrNull()?.takeIf { it.isFinite() } ?: 0f

    private fun element(c: Canvas, e: Element, box: RectF, s: Style, d: Float, values: Map<String, String>, icon: Int) {
        val bw = box.right - box.left
        val bh = box.bottom - box.top
        val cx = (box.left + box.right) / 2f
        val cy = (box.top + box.bottom) / 2f
        val main = color(e.color, s)
        val current = color(e.current, s)
        when (e.type) {
            "puntos" -> Faces.dotsIn(c, PluginRules.resolve(e.text, values).take(40), box, s, main, e.align)
            "texto" -> {
                val size = min(bh * 0.82f, 40 * d)
                val x = when (e.align) { Align.START -> box.left; Align.CENTER -> cx; Align.END -> box.right }
                Faces.label(c, PluginRules.resolve(e.text, values), x, cy + size * 0.35f, size, main, bw, e.align, e.bold)
            }
            "barra" -> {
                val lit = (number(e.value, values).coerceIn(0f, 100f) / 100f * e.count).roundToInt()
                val step = bw / e.count
                for (i in 0 until e.count) {
                    val paint = Faces.paint(if (i >= lit) s.off else if (i == lit - 1) current else main)
                    c.drawCircle(box.left + (i + 0.5f) * step, cy, min(step * 0.36f, bh / 2f), paint)
                }
            }
            "anillo" -> {
                val lit = (number(e.value, values).coerceIn(0f, 100f) / 100f * e.count).roundToInt()
                val outer = min(bw, bh) / 2f
                val dot = min(outer * PI.toFloat() / e.count * 0.7f, outer * 0.12f)
                for (i in 0 until e.count) {
                    val angle = -PI / 2 + 2 * PI * i / e.count
                    val paint = Faces.paint(if (i >= lit) s.off else if (i == lit - 1) current else main)
                    c.drawCircle(
                        cx + ((outer - dot) * cos(angle)).toFloat(), cy + ((outer - dot) * sin(angle)).toFloat(), dot, paint,
                    )
                }
            }
            "rejilla" -> {
                val total = number(e.total, values).toInt().coerceIn(0, MAX_GRID)
                if (total == 0) return
                val value = number(e.value, values).toInt()
                val rows = ceil(total / e.count.toFloat()).toInt()
                val step = min(bw / e.count, bh / rows)
                val x0 = cx - e.count * step / 2f
                val y0 = cy - rows * step / 2f
                for (i in 0 until total) {
                    val paint = Faces.paint(if (i + 1 == value) current else if (i + 1 < value) main else s.off)
                    c.drawCircle(x0 + (i % e.count + 0.5f) * step, y0 + (i / e.count + 0.5f) * step, step * 0.32f, paint)
                }
            }
            "punto" -> c.drawCircle(cx, cy, min(bw, bh) / 2f, Faces.paint(main))
            "matriz" -> {
                val cols = e.rows.maxOf { it.length }
                val step = min(bw / cols, bh / e.rows.size)
                val x0 = cx - cols * step / 2f
                val y0 = cy - e.rows.size * step / 2f
                e.rows.forEachIndexed { row, line ->
                    line.forEachIndexed { col, ch ->
                        val paint = Faces.paint(if (ch == '#') main else s.off)
                        c.drawCircle(x0 + (col + 0.5f) * step, y0 + (row + 0.5f) * step, step * 0.36f, paint)
                    }
                }
            }
            "icono" -> {
                val connected = values["audifonos"] != null
                Faces.earbudPlate(c, box, d, s, icon, connected, false)
            }
        }
    }
}
