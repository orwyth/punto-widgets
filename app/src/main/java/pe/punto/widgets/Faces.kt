package pe.punto.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class Align { START, CENTER, END }

/** Dibujo de los widgets. Medidas en píxeles; [d] es la densidad (píxeles por dp). */
object Faces {
    fun paint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    fun bitmap(w: Int, h: Int): Bitmap =
        Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)

    /** columnas de puntos que ocupa el texto (1 columna de separación) */
    fun columns(text: String): Int =
        (text.sumOf { c -> Glyphs.of(c)?.let { it[0].length + 1 } ?: 0 } - 1).coerceAtLeast(1)

    fun dots(c: Canvas, text: String, x: Float, y: Float, pitch: Float, s: Style, color: Int = s.fg) {
        val on = paint(color)
        val off = paint(s.off)
        var cx = x
        for (ch in text) {
            val g = Glyphs.of(ch) ?: continue
            for (row in 0 until 7) for (col in g[row].indices) {
                c.drawCircle(
                    cx + (col + 0.5f) * pitch, y + (row + 0.5f) * pitch, pitch * 0.36f,
                    if (g[row][col] == '#') on else off,
                )
            }
            cx += (g[0].length + 1) * pitch
        }
    }

    /** puntos ajustados y alineados dentro de una caja */
    fun dotsIn(c: Canvas, text: String, box: RectF, s: Style, color: Int = s.fg, align: Align = Align.CENTER) {
        val cols = columns(text)
        val pitch = min((box.right - box.left) / cols, (box.bottom - box.top) / 7f)
        if (pitch <= 0f) return
        val free = box.right - box.left - cols * pitch
        val x = box.left + when (align) { Align.START -> 0f; Align.CENTER -> free / 2f; Align.END -> free }
        dots(c, text, x, (box.top + box.bottom - 7 * pitch) / 2f, pitch, s, color)
    }

    /** etiqueta monoespaciada; se encoge y recorta para no salirse de [maxWidth] */
    fun label(
        c: Canvas, text: String, x: Float, baseline: Float, size: Float, color: Int, maxWidth: Float,
        align: Align = Align.START, bold: Boolean = false,
    ) {
        if (text.isEmpty() || maxWidth <= 0f) return
        val p = paint(color).apply {
            textSize = size
            typeface = Typeface.create(Typeface.MONOSPACE, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        var t = text
        val wide = p.measureText(t)
        if (wide > maxWidth) p.textSize = size * (maxWidth / wide).coerceAtLeast(0.75f)
        if (p.measureText(t) > maxWidth) {
            while (t.length > 1 && p.measureText("$t…") > maxWidth) t = t.dropLast(1)
            t = "$t…"
        }
        val free = p.measureText(t)
        val left = when (align) { Align.START -> x; Align.CENTER -> x - free / 2f; Align.END -> x - free }
        c.drawText(t, left, baseline, p)
    }

    private fun fits(text: String, size: Float, maxWidth: Float, bold: Boolean = false): Boolean {
        val p = paint(0).apply {
            textSize = size
            typeface = Typeface.create(Typeface.MONOSPACE, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        return p.measureText(text) * 0.75f <= maxWidth
    }

    fun radius(w: Int, h: Int, d: Float) = min(26f * d, 0.24f * min(w, h))

    /** fondo redondeado: color con transparencia o foto oscurecida */
    fun background(w: Int, h: Int, s: Style, d: Float): Bitmap {
        val bmp = bitmap(w, h)
        val c = Canvas(bmp)
        val r = radius(w, h, d)
        val box = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val photo = s.photo
        val alpha = (s.opacity.coerceIn(0, 100) * 255) / 100
        if (photo != null) {
            c.save()
            c.clipPath(Path().apply { addRoundRect(box, r, r, Path.Direction.CW) })
            cropInto(c, photo, box, alpha)
            c.drawRect(box, paint((alpha * 45 / 100) shl 24))   // velo para que se lea
            c.restore()
        } else {
            c.drawRoundRect(box, r, r, paint((s.background and 0x00FFFFFF) or (alpha shl 24)))
        }
        val line = paint((s.fg and 0x00FFFFFF) or ((alpha * 38 / 255) shl 24)).apply {
            style = Paint.Style.STROKE
            strokeWidth = d
        }
        c.drawRoundRect(RectF(d / 2f, d / 2f, w - d / 2f, h - d / 2f), r, r, line)
        return bmp
    }

    /** dibuja [image] llenando [box], recortando lo que sobre */
    private fun cropInto(c: Canvas, image: Bitmap, box: RectF, alpha: Int) {
        val bw = box.right - box.left
        val bh = box.bottom - box.top
        val scale = max(bw / image.width, bh / image.height)
        val iw = image.width * scale
        val ih = image.height * scale
        val left = box.left + (bw - iw) / 2f
        val top = box.top + (bh - ih) / 2f
        c.drawBitmap(image, null, RectF(left, top, left + iw, top + ih), Paint(Paint.FILTER_BITMAP_FLAG).apply { this.alpha = alpha })
    }

    private fun accentDot(c: Canvas, w: Int, pad: Float, d: Float, s: Style) {
        c.drawCircle(w - pad * 0.9f, pad * 0.9f, min(3.5f * d, pad * 0.35f), paint(s.accent))
    }

    /** Hora: dos filas o una sola, la que permita puntos más grandes; [caption] es la ciudad o un nombre. */
    fun clock(w: Int, h: Int, s: Style, d: Float, hh: String, mm: String, caption: String?): Bitmap {
        val bmp = background(w, h, s, d)
        val c = Canvas(bmp)
        val pad = min(18f * d, 0.14f * min(w, h))
        val size = min(13f * d, h * 0.14f)
        val captionH = if (!caption.isNullOrBlank() && h >= 56 * d) size * 1.5f else 0f
        val bw = w - 2 * pad
        val bh = h - 2 * pad - captionH
        val stacked = min(bw / columns(hh), bh / 16f)
        val line = "$hh:$mm"
        if (stacked > min(bw / columns(line), bh / 7f)) {
            val y = pad + (bh - 16 * stacked) / 2f
            dotsIn(c, hh, RectF(pad, y, w - pad, y + 7 * stacked), s)
            dotsIn(c, mm, RectF(pad, y + 9 * stacked, w - pad, y + 16 * stacked), s)
        } else {
            dotsIn(c, line, RectF(pad, pad, w - pad, pad + bh), s)
        }
        if (captionH > 0f) {
            label(c, caption!!.uppercase(), w / 2f, h - pad * 0.8f, size, s.dim, bw, Align.CENTER)
        }
        accentDot(c, w, pad, d, s)
        return bmp
    }

    class Day(
        val day: Int, val weekday: String, val month: String, val firstColumn: Int, val daysInMonth: Int,
        val caption: String? = null,
    )

    /** Fecha: tira baja, ancha con el mes en puntos, o cuadrada. */
    fun date(w: Int, h: Int, s: Style, d: Float, date: Day): Bitmap {
        val bmp = background(w, h, s, d)
        val c = Canvas(bmp)
        val pad = min(16f * d, 0.14f * min(w, h))
        val num = "%02d".format(date.day)
        val month = date.caption?.takeIf { it.isNotBlank() }?.let { "${date.month.take(3)} · ${it.uppercase()}" } ?: date.month
        if (h < 76 * d || (w >= h * 1.7f && w < 230 * d)) {
            // tira: número y dos líneas
            val pitch = min((h - 2 * pad) / 7f, w * 0.45f / columns(num))
            dots(c, num, pad, (h - 7 * pitch) / 2f, pitch, s)
            val x = pad + columns(num) * pitch + 10 * d
            val size = min(15f * d, h * 0.22f)
            title(c, date, month, x, h, size, d, s, w - x - pad)
        } else if (w >= h * 1.7f) {
            val rows = (date.firstColumn + date.daysInMonth + 6) / 7
            val gridPitch = min((h - 2 * pad) / 6f, w * 0.3f / 7f)
            val gridX = w - pad - 7 * gridPitch
            val gridY = (h - rows * gridPitch) / 2f
            for (n in 1..date.daysInMonth) {
                val cell = date.firstColumn + n - 1
                val color = if (n == date.day) s.accent else if (n < date.day) s.dim else s.off
                c.drawCircle(
                    gridX + (cell % 7 + 0.5f) * gridPitch, gridY + (cell / 7 + 0.5f) * gridPitch,
                    gridPitch * 0.3f, paint(color),
                )
            }
            val pitch = min((h - 2 * pad) / 7f, w * 0.32f / columns(num))
            dots(c, num, pad, (h - 7 * pitch) / 2f, pitch, s)
            val x = pad + columns(num) * pitch + 10 * d
            val size = min(17f * d, h * 0.18f)
            title(c, date, month, x, h, size, d, s, gridX - x - 6 * d)
        } else {
            val size = min(15f * d, h * 0.12f)
            label(c, date.weekday, w / 2f, pad + size, size, s.fg, w - 2 * pad, Align.CENTER, bold = true)
            dotsIn(c, num, RectF(pad, pad + size * 1.7f, w - pad, h - pad - size * 1.5f), s)
            label(c, month, w / 2f, h - pad, size, s.dim, w - 2 * pad, Align.CENTER)
            accentDot(c, w, pad, d, s)
        }
        return bmp
    }

    /** día de la semana y mes en dos líneas, abreviados si no caben */
    private fun title(c: Canvas, date: Day, month: String, x: Float, h: Int, size: Float, d: Float, s: Style, room: Float) {
        val first = if (fits(date.weekday, size, room, true)) date.weekday else date.weekday.take(3)
        val second = if (fits(month, size * 0.9f, room)) month else date.month.take(3)
        label(c, first, x, h / 2f - 2 * d, size, s.fg, room, bold = true)
        label(c, second, x, h / 2f + size, size * 0.9f, s.dim, room)
    }

    class Earbuds(
        val name: String? = null, val level: Int? = null, val left: Int? = null,
        val right: Int? = null, val case: Int? = null, val message: String = "",
    ) {
        val main: Int? get() = level ?: listOfNotNull(left, right).minOrNull()
        val detail: String get() = listOfNotNull(left?.let { "I $it" }, right?.let { "D $it" }, case?.let { "EST $it" })
            .joinToString(" · ")
        val short: String get() = listOfNotNull(left?.let { "I$it" }, right?.let { "D$it" }, case?.let { "E$it" })
            .joinToString(" ")
    }

    /** placa oscura con el dibujo de los auriculares */
    fun earbudPlate(c: Canvas, box: RectF, d: Float, style: Int, connected: Boolean, low: Boolean) {
        val r = min(18f * d, (box.bottom - box.top) * 0.22f)
        c.drawRoundRect(box, r, r, paint(0xFF1C1C20.toInt()))
        EarbudArt.draw(c, box, style, connected, low)
    }

    /** Auriculares: dibujo + porcentaje, acomodado según la forma del widget. */
    fun buds(w: Int, h: Int, s: Style, d: Float, b: Earbuds, icon: Int): Bitmap {
        val bmp = background(w, h, s, d)
        val c = Canvas(bmp)
        val pad = min(14f * d, 0.12f * min(w, h))
        val connected = b.name != null
        val main = b.main
        val low = connected && main != null && main <= 15
        val percent = if (connected && main != null) "$main%" else "--"
        val title = b.name?.uppercase() ?: "AURICULARES"
        val bottom = when {
            !connected || main == null -> b.message
            else -> b.detail
        }
        val color = if (connected) s.fg else s.dim
        val size = min(13f * d, h * 0.14f)
        if (w >= h * 1.5f && w >= 150 * d) {
            val iconW = min(w * 0.4f, (h - 2 * pad) * 1.35f)
            earbudPlate(c, RectF(pad, pad, pad + iconW, h - pad), d, icon, connected, low)
            val x = pad * 2 + iconW
            val room = w - x - pad
            label(c, title, x, pad + size, size, s.dim, room - 8 * d)
            val footer = if (bottom.isEmpty()) 0f else size * 1.5f
            dotsIn(c, percent, RectF(x, pad + size * 1.7f, w - pad, h - pad - footer), s, color, Align.START)
            val text = if (bottom == b.detail && !fits(bottom, size, room)) b.short else bottom
            label(c, text, x, h - pad, size, s.fg, room)
        } else if (h >= 105 * d && w >= 90 * d) {
            label(c, title, pad, pad + size, size, s.dim, w - 2 * pad - 10 * d)
            val footer = if (bottom.isEmpty()) 0f else size * 1.5f
            val numberTop = h - pad - footer - (h * 0.22f)
            earbudPlate(c, RectF(pad, pad + size * 1.7f, w - pad, numberTop - 6 * d), d, icon, connected, low)
            dotsIn(c, percent, RectF(pad, numberTop, w - pad, h - pad - footer), s, color)
            val text = if (bottom == b.detail && !fits(bottom, size, w - 2 * pad)) b.short else bottom
            label(c, text, w / 2f, h - pad, size, s.fg, w - 2 * pad, Align.CENTER)
        } else {
            dotsIn(c, percent, RectF(pad, pad, w - pad, h - pad - size * 1.3f), s, color)
            label(c, if (connected) title else b.message, w / 2f, h - pad * 0.8f, size, s.dim, w - 2 * pad, Align.CENTER)
        }
        if (low) accentDot(c, w, pad, d, s)
        return bmp
    }

    /** Carátula cuadrada redondeada, o un ecualizador de puntos si no hay imagen. */
    fun cover(side: Int, s: Style, art: Bitmap?): Bitmap {
        val bmp = bitmap(side, side)
        val c = Canvas(bmp)
        val r = side * 0.16f
        val box = RectF(0f, 0f, side.toFloat(), side.toFloat())
        if (art != null) {
            c.clipPath(Path().apply { addRoundRect(box, r, r, Path.Direction.CW) })
            cropInto(c, art, box, 255)
        } else {
            c.drawRoundRect(box, r, r, paint(s.off))
            val step = side / 8f
            intArrayOf(2, 4, 3, 5, 2).forEachIndexed { i, n ->
                for (k in 0 until n) c.drawCircle((i + 2) * step, side - (k + 1.8f) * step, step * 0.3f, paint(s.dim))
            }
        }
        return bmp
    }

    fun trackInfo(w: Int, h: Int, s: Style, title: String, artist: String, center: Boolean): Bitmap {
        val bmp = bitmap(w, h)
        val c = Canvas(bmp)
        val size = min(h * 0.42f, w * 0.095f)
        val align = if (center) Align.CENTER else Align.START
        val x = if (center) w / 2f else 0f
        label(c, title, x, h * 0.46f, size, s.fg, w.toFloat(), align, bold = true)
        label(c, artist, x, h * 0.9f, size * 0.82f, s.dim, w.toFloat(), align)
        return bmp
    }

    /** barra de puntos; el actual en color de acento, con tiempos si hay altura */
    fun progress(w: Int, h: Int, s: Style, d: Float, positionMs: Long, durationMs: Long): Bitmap {
        val bmp = bitmap(w, h)
        if (durationMs <= 0) return bmp
        val c = Canvas(bmp)
        val times = h >= 18 * d
        val n = (w / (8 * d)).toInt().coerceIn(10, 32)
        val step = w / n.toFloat()
        val fraction = (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
        val head = (fraction * (n - 1)).roundToInt()
        val y = if (times) h * 0.27f else h * 0.5f
        val radius = min(step * 0.32f, h * if (times) 0.2f else 0.4f)
        for (i in 0 until n) {
            val color = if (i == head) s.accent else if (i < head) s.fg else s.off
            c.drawCircle((i + 0.5f) * step, y, radius, paint(color))
        }
        if (times) {
            val size = min(h * 0.45f, 12f * d)
            label(c, time(positionMs), 0f, h * 0.96f, size, s.dim, w / 2f)
            label(c, time(durationMs), w.toFloat(), h * 0.96f, size, s.dim, w / 2f, Align.END)
        }
        return bmp
    }

    private fun time(ms: Long): String {
        val t = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(t / 60, t % 60)
    }

    enum class Button { PREVIOUS, PLAY, PAUSE, NEXT }

    /** botones hechos de puntos sobre una rejilla de 7 filas */
    fun button(side: Int, s: Style, b: Button): Bitmap {
        val bmp = bitmap(side, side)
        val c = Canvas(bmp)
        val heights = when (b) {
            Button.PLAY -> intArrayOf(7, 5, 5, 3, 1)
            Button.PAUSE -> intArrayOf(5, 5, 0, 5, 5)
            Button.NEXT -> intArrayOf(5, 3, 1, 0, 5)
            Button.PREVIOUS -> intArrayOf(5, 0, 1, 3, 5)
        }
        val cell = side / 10f
        val x0 = (side - heights.size * cell) / 2f
        heights.forEachIndexed { x, n ->
            val first = (7 - n) / 2
            for (y in first until first + n) {
                c.drawCircle(x0 + (x + 0.5f) * cell, (y + 2f) * cell, cell * 0.42f, paint(s.fg))
            }
        }
        return bmp
    }
}
