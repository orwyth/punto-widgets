package pe.punto.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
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
        if (wide > maxWidth) p.textSize = size * (0.98f * maxWidth / wide).coerceAtLeast(0.75f)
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
        return p.measureText(text) * 0.77f <= maxWidth
    }

    fun radius(w: Int, h: Int, d: Float, s: Style): Float {
        val max = 0.5f * min(w, h)
        return if (s.radius < 0) min(26f * d, 0.24f * min(w, h)) else min(s.radius * d, max)
    }

    /** margen interior: base proporcional, ajustada por la preferencia del usuario */
    fun padding(base: Float, ratio: Float, w: Int, h: Int, d: Float, s: Style): Float {
        val chosen = min(base * d, ratio * min(w, h)) * s.margin.coerceIn(40, 200) / 100f
        // con esquinas muy redondas el contenido se aparta para no quedar recortado
        return if (s.radius < 0) chosen else max(chosen, radius(w, h, d, s) * CORNER)
    }

    /** distancia desde el borde hasta la curva en la diagonal de una esquina */
    const val CORNER = 0.3f

    /** fondo (color, degradado o foto) y borde, cada uno con su propia transparencia */
    fun background(w: Int, h: Int, s: Style, d: Float): Bitmap {
        val bmp = bitmap(w, h)
        val c = Canvas(bmp)
        val r = radius(w, h, d, s)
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
            val fill = paint(Style.withAlpha(s.background, s.opacity))
            val colors = listOfNotNull(s.background, s.background2, s.background3)
            if (colors.size > 1) gradient(fill, w, h, s.direction, colors.map { Style.withAlpha(it, s.opacity) })
            c.drawRoundRect(box, r, r, fill)
        }
        if (s.borderWidth > 0 && s.borderOpacity > 0) {
            val width = min(s.borderWidth * d, min(w, h) / 6f)
            val first = Style.withAlpha(s.borderColor ?: s.fg, s.borderOpacity)
            val line = paint(first).apply {
                style = Paint.Style.STROKE
                strokeWidth = width
            }
            s.borderColor2?.let { gradient(line, w, h, 2, listOf(first, Style.withAlpha(it, s.borderOpacity))) }
            val i = width / 2f
            c.drawRoundRect(RectF(i, i, w - i, h - i), (r - i).coerceAtLeast(0f), (r - i).coerceAtLeast(0f), line)
        }
        return bmp
    }

    /** degradado de dos o tres colores: 0 vertical, 1 horizontal, 2 diagonal */
    private fun gradient(p: Paint, w: Int, h: Int, direction: Int, colors: List<Int>) {
        val x = if (direction == 0) 0f else w.toFloat()
        val y = if (direction == 1) 0f else h.toFloat()
        p.color = 0xFF000000.toInt()
        val stops = FloatArray(colors.size) { it / (colors.size - 1f) }
        p.shader = LinearGradient(0f, 0f, x, y, colors.toIntArray(), stops, Shader.TileMode.CLAMP)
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
        if (s.dot) c.drawCircle(w - pad * 0.9f, pad * 0.9f, min(3.5f * d, pad * 0.35f), paint(s.accent))
    }

    /** Hora: dos filas o una sola, la que permita puntos más grandes; [caption] es la ciudad o un nombre. */
    fun clock(
        w: Int, h: Int, s: Style, d: Float, hh: String, mm: String, caption: String?, shape: Int = 0,
    ): Bitmap {
        val bmp = background(w, h, s, d)
        val c = Canvas(bmp)
        val pad = padding(18f, 0.14f, w, h, d, s)
        val size = min(13f * d, h * 0.14f)
        val captionH = if (s.labels && !caption.isNullOrBlank() && h >= 56 * d) size * 1.5f else 0f
        val bw = w - 2 * pad
        val bh = h - 2 * pad - captionH
        val stacked = min(bw / columns(hh), bh / 16f)
        val line = "$hh:$mm"
        val useStack = if (shape == 0) stacked > min(bw / columns(line), bh / 7f) else shape == 1
        if (useStack) {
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

    /** foto en puntos (o normal) dentro del widget; sin foto muestra una invitación a elegirla */
    fun picture(w: Int, h: Int, s: Style, d: Float, image: Bitmap?, cfg: Config): Bitmap {
        val bmp = background(w, h, s, d)
        val c = Canvas(bmp)
        val pad = padding(12f, 0.07f, w, h, d, s)
        val box = RectF(pad, pad, w - pad, h - pad)
        if (box.width() < 4f || box.height() < 4f) return bmp
        if (image == null) {
            val size = min(13f * d, h * 0.14f)
            dotsIn(c, "IMG", RectF(box.left, box.top, box.right, box.bottom - size * 2.4f), s, s.dim)
            label(c, "ELIGE UNA FOTO", w / 2f, h - pad - size * 0.2f, size, s.dim, box.width(), Align.CENTER)
            return bmp
        }
        // parte de la foto que se ve: llena la caja (recorta) o entra entera
        val iw = image.width.toFloat()
        val ih = image.height.toFloat()
        val scale = if (cfg.fill) maxOf(box.width() / iw, box.height() / ih) else min(box.width() / iw, box.height() / ih)
        val shownW = min(iw * scale, box.width())
        val shownH = min(ih * scale, box.height())
        val dest = RectF(
            box.centerX() - shownW / 2f, box.centerY() - shownH / 2f,
            box.centerX() + shownW / 2f, box.centerY() + shownH / 2f,
        )
        val src = android.graphics.Rect(
            (iw / 2f - shownW / scale / 2f).toInt().coerceAtLeast(0), (ih / 2f - shownH / scale / 2f).toInt().coerceAtLeast(0),
            (iw / 2f + shownW / scale / 2f).toInt().coerceAtMost(image.width), (ih / 2f + shownH / scale / 2f).toInt().coerceAtMost(image.height),
        )
        val alpha = cfg.imageOpacity.coerceIn(0, 100) * 255 / 100
        // esquinas de la imagen: 0 rectas, 100 círculo (o píldora)
        val corner = min(dest.width(), dest.height()) / 2f * cfg.imageRound.coerceIn(0, 100) / 100f
        fun inside(x: Float, y: Float): Boolean {
            if (corner <= 0f) return true
            val dx = maxOf(dest.left + corner - x, x - (dest.right - corner), 0f)
            val dy = maxOf(dest.top + corner - y, y - (dest.bottom - corner), 0f)
            return dx * dx + dy * dy <= corner * corner
        }
        if (cfg.imageMode == 1) {
            c.save()
            c.clipPath(Path().apply { addRoundRect(dest, corner, corner, Path.Direction.CW) })
            c.drawBitmap(image, src, dest, Paint(Paint.FILTER_BITMAP_FLAG).apply { this.alpha = alpha })
            c.restore()
            return bmp
        }
        // puntos: una rejilla cuadrada que cubre [dest]; cada punto toma el color medio de su casilla
        val pitch = (min(dest.width(), dest.height()) / cfg.detail.coerceIn(8, 120)).coerceAtLeast(2f * d)
        val cols = (dest.width() / pitch).toInt().coerceAtLeast(1)
        val rows = (dest.height() / pitch).toInt().coerceAtLeast(1)
        val small = bitmap(cols, rows)
        Canvas(small).drawBitmap(image, src, android.graphics.Rect(0, 0, cols, rows), Paint(Paint.FILTER_BITMAP_FLAG))
        val pixels = IntArray(cols * rows)
        small.getPixels(pixels, 0, cols, 0, 0, cols, rows)
        small.recycle()
        val lumas = FloatArray(pixels.size) { i ->
            val p = pixels[i]
            (((p shr 16) and 255) * 0.299f + ((p shr 8) and 255) * 0.587f + (p and 255) * 0.114f) / 255f
        }
        // estira el contraste para que una foto apagada o muy clara también se vea
        val sorted = lumas.sortedArray()
        val low = sorted[(sorted.size * 0.04f).toInt()]
        val high = sorted[((sorted.size - 1) * 0.96f).toInt()]
        val range = (high - low).coerceAtLeast(0.15f)
        val x0 = dest.centerX() - cols * pitch / 2f
        val y0 = dest.centerY() - rows * pitch / 2f
        val on = Paint(Paint.ANTI_ALIAS_FLAG)
        val off = paint(Style.withAlpha(s.off, cfg.imageOpacity))
        for (row in 0 until rows) for (col in 0 until cols) {
            val i = row * cols + col
            var amount = ((lumas[i] - low) / range).coerceIn(0f, 1f)
            // en fondo oscuro lo claro enciende más; en fondo claro, lo oscuro
            if (s.light) amount = 1f - amount
            if (cfg.invert) amount = 1f - amount
            val cx = x0 + (col + 0.5f) * pitch
            val cy = y0 + (row + 0.5f) * pitch
            if (!inside(cx, cy)) continue
            if (amount < 0.08f) {
                c.drawCircle(cx, cy, pitch * 0.12f, off)
                continue
            }
            on.color = Style.withAlpha(if (cfg.original) pixels[i] or (0xFF shl 24) else s.fg, cfg.imageOpacity)
            c.drawCircle(cx, cy, pitch * (0.14f + 0.34f * Math.sqrt(amount.toDouble()).toFloat()), on)
        }
        return bmp
    }

    class Day(
        val day: Int, val weekday: String, val month: String, val firstColumn: Int, val daysInMonth: Int,
        val caption: String? = null,
    )

    /** Fecha: tira baja, ancha con el mes en puntos, o cuadrada. */
    fun date(w: Int, h: Int, s: Style, d: Float, date: Day, shape: Int = 0): Bitmap {
        val bmp = background(w, h, s, d)
        val c = Canvas(bmp)
        val pad = padding(16f, 0.14f, w, h, d, s)
        val num = "%02d".format(date.day)
        val month = date.caption?.takeIf { it.isNotBlank() }?.let { "${date.month.take(3)} · ${it.uppercase()}" } ?: date.month
        // 1 tira, 2 calendario, 3 cuadrado; 0 elige según el tamaño
        val chosen = if (shape != 0) shape else when {
            h < 76 * d || (w >= h * 1.7f && w < 230 * d) -> 1
            w >= h * 1.7f -> 2
            else -> 3
        }
        if (chosen == 2 && w < h * 1.4f) {
            // mes completo bajo el número y el nombre
            val rows = (date.firstColumn + date.daysInMonth + 6) / 7
            val size = min(14f * d, h * 0.1f)
            val head = size * 1.5f
            val long = "${date.weekday.take(3)} ${date.day}"
            val first = if (fits(long, size, (w - 2 * pad) * 0.55f, true)) long else "${date.day}"
            label(c, first, pad, pad + size, size, s.fg, (w - 2 * pad) * 0.55f, bold = true)
            label(c, date.month.take(3), w - pad, pad + size, size, s.dim, (w - 2 * pad) * 0.4f, Align.END)
            val pitch = min((w - 2 * pad) / 7f, (h - 2 * pad - head) / rows)
            val x0 = (w - 7 * pitch) / 2f
            val y0 = pad + head + (h - 2 * pad - head - rows * pitch) / 2f
            monthGrid(c, date, s, x0, y0, pitch)
        } else if (chosen == 1) {
            // tira: número y dos líneas
            val pitch = min((h - 2 * pad) / 7f, w * 0.45f / columns(num))
            dots(c, num, pad, (h - 7 * pitch) / 2f, pitch, s)
            val x = pad + columns(num) * pitch + 10 * d
            val size = min(15f * d, h * 0.22f)
            title(c, date, month, x, h, size, d, s, w - x - pad)
        } else if (chosen == 2) {
            val rows = (date.firstColumn + date.daysInMonth + 6) / 7
            val gridPitch = min((h - 2 * pad) / 6f, w * 0.3f / 7f)
            val gridX = w - pad - 7 * gridPitch
            val gridY = (h - rows * gridPitch) / 2f
            monthGrid(c, date, s, gridX, gridY, gridPitch)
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

    private fun monthGrid(c: Canvas, date: Day, s: Style, x: Float, y: Float, pitch: Float) {
        for (n in 1..date.daysInMonth) {
            val cell = date.firstColumn + n - 1
            val color = if (n == date.day) s.accent else if (n < date.day) s.dim else s.off
            c.drawCircle(x + (cell % 7 + 0.5f) * pitch, y + (cell / 7 + 0.5f) * pitch, pitch * 0.3f, paint(color))
        }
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

    /** dibujo de los auriculares, con o sin contenedor */
    fun earbudPlate(c: Canvas, box: RectF, d: Float, s: Style, style: Int, connected: Boolean, low: Boolean) {
        if (box.right <= box.left || box.bottom <= box.top) return
        if (s.plate) {
            val r = min(18f * d, (box.bottom - box.top) * 0.22f)
            c.drawRoundRect(box, r, r, paint(s.plateColor))
        }
        EarbudArt.draw(c, box, style, connected, low)
    }

    /** Auriculares. [shape]: 0 auto, 1 horizontal, 2 vertical, 3 solo número, 4 solo dibujo. */
    fun buds(w: Int, h: Int, s: Style, d: Float, b: Earbuds, icon: Int, shape: Int = 0): Bitmap {
        val bmp = background(w, h, s, d)
        val c = Canvas(bmp)
        val pad = padding(14f, 0.12f, w, h, d, s)
        val connected = b.name != null
        val main = b.main
        val low = connected && main != null && main <= 15
        val percent = if (connected && main != null) "$main%" else "--"
        val title = b.name?.uppercase() ?: "AURICULARES"
        val bottom = if (!connected || main == null) b.message else if (s.labels) b.detail else ""
        val color = if (connected) s.fg else s.dim
        val size = min(13f * d, h * 0.14f)
        val heading = if (s.labels) size * 1.7f else 0f
        val chosen = if (shape != 0) shape else when {
            w >= h * 1.5f && w >= 150 * d -> 1
            h >= 105 * d && w >= 90 * d -> 2
            else -> 3
        }
        when (chosen) {
            1 -> {
                val iconW = min(w * 0.4f, (h - 2 * pad) * 1.35f)
                earbudPlate(c, RectF(pad, pad, pad + iconW, h - pad), d, s, icon, connected, low)
                val x = pad * 2 + iconW
                val room = w - x - pad
                if (s.labels) label(c, title, x, pad + size, size, s.dim, room - 8 * d)
                val footer = if (bottom.isEmpty()) 0f else size * 1.5f
                dotsIn(c, percent, RectF(x, pad + heading, w - pad, h - pad - footer), s, color, Align.START)
                val text = if (bottom == b.detail && !fits(bottom, size, room)) b.short else bottom
                label(c, text, x, h - pad, size, s.fg, room)
            }
            2 -> {
                // si falta altura se quitan primero los textos
                val top = if (h >= 105 * d) heading else 0f
                if (top > 0f) label(c, title, pad, pad + size, size, s.dim, w - 2 * pad - 10 * d)
                val footer = if (bottom.isEmpty() || h < 90 * d) 0f else size * 1.5f
                val room = h - 2 * pad - top - footer
                val numberTop = h - pad - footer - min(h * 0.22f, room * 0.4f)
                val gap = min(6 * d, room * 0.08f)
                earbudPlate(c, RectF(pad, pad + top, w - pad, numberTop - gap), d, s, icon, connected, low)
                dotsIn(c, percent, RectF(pad, numberTop, w - pad, h - pad - footer), s, color)
                val text = if (bottom == b.detail && !fits(bottom, size, w - 2 * pad)) b.short else bottom
                if (footer > 0f) label(c, text, w / 2f, h - pad, size, s.fg, w - 2 * pad, Align.CENTER)
            }
            4 -> {
                val footer = if (s.labels) size * 1.6f else 0f
                earbudPlate(c, RectF(pad, pad, w - pad, h - pad - footer), d, s, icon, connected, low)
                if (s.labels) {
                    val text = if (connected) "$title · $percent" else b.message
                    label(c, text, w / 2f, h - pad * 0.8f, size, s.dim, w - 2 * pad, Align.CENTER)
                }
            }
            else -> {
                val footer = if (s.labels) size * 1.3f else 0f
                dotsIn(c, percent, RectF(pad, pad, w - pad, h - pad - footer), s, color)
                if (s.labels) {
                    label(c, if (connected) title else b.message, w / 2f, h - pad * 0.8f, size, s.dim, w - 2 * pad, Align.CENTER)
                }
            }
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
            c.drawRoundRect(box, r, r, paint(if (s.plate) s.plateColor else 0))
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
        val second = if (s.labels) artist else ""
        val align = if (center) Align.CENTER else Align.START
        val x = if (center) w / 2f else 0f
        label(c, title, x, h * 0.46f, size, s.fg, w.toFloat(), align, bold = true)
        label(c, second, x, h * 0.9f, size * 0.82f, s.dim, w.toFloat(), align)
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
