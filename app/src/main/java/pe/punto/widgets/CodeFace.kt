package pe.punto.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/** Pinta las órdenes de un plugin de código. Sus coordenadas están en dp. */
object CodeFace {
    private const val FAR = 4000f

    fun hex(color: Int) = "#%08X".format(color)

    fun theme(s: Style): Map<String, String> = mapOf(
        "fg" to hex(s.fg), "dim" to hex(s.dim), "off" to hex(s.off), "accent" to hex(s.accent),
        "bg" to hex(s.background), "plate" to hex(s.plateColor),
    )

    /** "#RGB", "#RRGGBB" o "#AARRGGBB" */
    fun color(value: Any?, fallback: Int): Int {
        val text = (value as? String)?.removePrefix("#") ?: return fallback
        val full = when (text.length) {
            3 -> "FF" + text.map { "$it$it" }.joinToString("")
            6 -> "FF$text"
            8 -> text
            else -> return fallback
        }
        return full.toLongOrNull(16)?.toInt() ?: fallback
    }

    fun draw(w: Int, h: Int, s: Style, d: Float, commands: List<Any?>, icon: Int): Bitmap {
        val bmp = Faces.background(w, h, s, d)
        val c = Canvas(bmp)
        val r = Faces.radius(w, h, d, s)
        c.save()   // nada se sale de la forma del widget
        c.clipPath(Path().apply { addRoundRect(RectF(0f, 0f, w.toFloat(), h.toFloat()), r, r, Path.Direction.CW) })
        for (command in commands) {
            val m = command as? Map<*, *> ?: continue
            order(c, m, s, d, icon)
        }
        c.restore()
        return bmp
    }

    /** mensaje en el propio widget cuando el código falla */
    fun error(w: Int, h: Int, s: Style, d: Float, message: String): Bitmap {
        val bmp = Faces.background(w, h, s, d)
        val c = Canvas(bmp)
        val size = min(12f * d, h * 0.14f)
        val room = w - 20 * d
        val lines = ArrayList<String>()
        var line = ""
        val measure = Faces.paint(s.fg).apply { textSize = size }
        for (word in message.split(' ')) {
            val next = if (line.isEmpty()) word else "$line $word"
            if (measure.measureText(next) > room && line.isNotEmpty()) {
                lines.add(line)
                line = word
            } else line = next
        }
        lines.add(line)
        val shown = lines.take(((h - size * 2) / (size * 1.3f)).toInt().coerceIn(1, 4))
        var y = h / 2f - (shown.size * size * 1.3f) / 2f
        Faces.label(c, "ERROR EN EL PLUGIN", w / 2f, y, size, s.accent, room, Align.CENTER, true)
        for (text in shown) {
            y += size * 1.3f
            Faces.label(c, text, w / 2f, y, size, s.dim, room, Align.CENTER)
        }
        return bmp
    }

    private fun order(c: Canvas, m: Map<*, *>, s: Style, d: Float, icon: Int) {
        fun n(key: String, default: Float = 0f): Float =
            (m[key] as? Number)?.toFloat()?.takeIf { it.isFinite() }?.coerceIn(-FAR, FAR) ?: default
        fun px(key: String, default: Float = 0f) = n(key, default) * d
        val color = color(m["color"], s.fg)
        val paint = Faces.paint(color)
        val width = px("width", 2f).coerceAtLeast(0f)
        fun stroked() = paint.apply {
            style = Paint.Style.STROKE
            strokeWidth = width
            strokeCap = Paint.Cap.ROUND
        }
        fun box() = RectF(px("x"), px("y"), px("x") + px("w").coerceAtLeast(0f), px("y") + px("h").coerceAtLeast(0f))
        val align = when (m["align"]) { "center" -> Align.CENTER; "right" -> Align.END; else -> Align.START }
        when (m["op"]) {
            "rect" -> {
                val radius = px("radius").coerceAtLeast(0f)
                c.drawRoundRect(box(), radius, radius, if (m["stroke"] == true) stroked() else paint)
            }
            "circle" -> c.drawCircle(px("x"), px("y"), px("r").coerceAtLeast(0f), if (m["stroke"] == true) stroked() else paint)
            "line" -> {
                val path = Path()
                path.moveTo(px("x"), px("y"))
                path.lineTo(px("x2"), px("y2"))
                c.drawPath(path, stroked())
            }
            "arc" -> {
                val radius = px("r").coerceAtLeast(0f)
                val oval = RectF(px("x") - radius, px("y") - radius, px("x") + radius, px("y") + radius)
                c.drawArc(oval, n("start"), n("sweep"), false, stroked())
            }
            "path" -> {
                val points = (m["points"] as? List<*>).orEmpty().take(500).mapNotNull { p ->
                    val pair = p as? List<*>
                    val x = (pair?.getOrNull(0) as? Number)?.toFloat()
                    val y = (pair?.getOrNull(1) as? Number)?.toFloat()
                    if (x == null || y == null || !x.isFinite() || !y.isFinite()) null
                    else x.coerceIn(-FAR, FAR) * d to y.coerceIn(-FAR, FAR) * d
                }
                if (points.size < 2) return
                val path = Path()
                path.moveTo(points[0].first, points[0].second)
                for (i in 1 until points.size) path.lineTo(points[i].first, points[i].second)
                if (m["close"] == true || m["fill"] == true) path.close()
                c.drawPath(path, if (m["fill"] == true) paint else stroked())
            }
            "gradient" -> {
                val colors = (m["colors"] as? List<*>).orEmpty()
                val first = color(colors.getOrNull(0), s.accent)
                val second = color(colors.getOrNull(1), s.background)
                val area = box()
                val horizontal = m["horizontal"] == true
                paint.color = 0xFF000000.toInt()
                paint.shader = LinearGradient(
                    area.left, area.top, if (horizontal) area.right else area.left,
                    if (horizontal) area.top else area.bottom, first, second, Shader.TileMode.CLAMP,
                )
                val radius = px("radius").coerceAtLeast(0f)
                c.drawRoundRect(area, radius, radius, paint)
            }
            "text" -> {
                paint.textSize = px("size", 14f).coerceIn(1f, 400f * d)
                val family = when (m["font"]) { "sans" -> Typeface.SANS_SERIF; "serif" -> Typeface.SERIF; else -> Typeface.MONOSPACE }
                paint.typeface = Typeface.create(family, if (m["bold"] == true) Typeface.BOLD else Typeface.NORMAL)
                var text = m["text"]?.toString()?.take(200) ?: return
                val max = px("maxWidth", FAR)
                if (paint.measureText(text) > max) {
                    while (text.length > 1 && paint.measureText("$text…") > max) text = text.dropLast(1)
                    text = "$text…"
                }
                val size = paint.measureText(text)
                val x = px("x") - when (align) { Align.START -> 0f; Align.CENTER -> size / 2f; Align.END -> size }
                c.drawText(text, x, px("y"), paint)
            }
            "dots" -> {
                val style = Style(textColor = color, background = s.background)
                Faces.dotsIn(c, m["text"]?.toString()?.take(40) ?: return, box(), style, color, align)
            }
            "matrix" -> {
                val rows = (m["rows"] as? List<*>).orEmpty().take(48).map { it.toString().take(48) }
                val columns = rows.maxOfOrNull { it.length } ?: return
                if (columns == 0) return
                val area = box()
                val step = min((area.right - area.left) / columns, (area.bottom - area.top) / rows.size)
                if (step <= 0f) return
                val x0 = (area.left + area.right - columns * step) / 2f
                val y0 = (area.top + area.bottom - rows.size * step) / 2f
                val palette = m["colors"] as? Map<*, *>
                val off = Faces.paint(color(m["off"], s.off))
                rows.forEachIndexed { y, row ->
                    row.forEachIndexed { x, ch ->
                        val custom = palette?.get(ch.toString())
                        val dot = if (custom != null) Faces.paint(color(custom, color)) else if (ch == '#') paint else off
                        c.drawCircle(x0 + (x + 0.5f) * step, y0 + (y + 0.5f) * step, step * 0.38f, dot)
                    }
                }
            }
            "ring" -> {
                val count = n("count", 36f).toInt().coerceIn(4, 120)
                val radius = px("r").coerceAtLeast(0f)
                val dot = px("size", 0f).takeIf { it > 0f } ?: min(radius * PI.toFloat() / count * 0.7f, radius * 0.12f)
                val lit = (n("percent").coerceIn(0f, 100f) / 100f * count).roundToInt()
                val off = Faces.paint(color(m["off"], s.off))
                val head = Faces.paint(color(m["accent"], s.accent))
                for (i in 0 until count) {
                    val angle = -PI / 2 + 2 * PI * i / count
                    c.drawCircle(
                        px("x") + (radius * cos(angle)).toFloat(), px("y") + (radius * sin(angle)).toFloat(), dot,
                        if (i >= lit) off else if (i == lit - 1) head else paint,
                    )
                }
            }
            "earbuds" -> Faces.earbudPlate(c, box(), d, s, n("style", icon.toFloat()).toInt(), m["connected"] != false, false)
        }
    }
}
