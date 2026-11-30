package pe.punto.widgets

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import kotlin.math.min
import kotlin.math.roundToInt

/** Dibujo de todos los widgets. Las medidas de entrada están en píxeles. */
object Faces {
    private val DIGITS = mapOf(
        '0' to ".###./#...#/#...#/#...#/#...#/#...#/.###.",
        '1' to "..#../.##../..#../..#../..#../..#../.###.",
        '2' to ".###./#...#/....#/...#./..#../.#.../#####",
        '3' to "####./....#/....#/.###./....#/....#/####.",
        '4' to "...#./..##./.#.#./#..#./#####/...#./...#.",
        '5' to "#####/#..../####./....#/....#/#...#/.###.",
        '6' to "..##./.#.../#..../####./#...#/#...#/.###.",
        '7' to "#####/....#/...#./..#../.#.../.#.../.#...",
        '8' to ".###./#...#/#...#/.###./#...#/#...#/.###.",
        '9' to ".###./#...#/#...#/.####/....#/...#./.##..",
        '%' to "##..#/##.#./...#./..#../.#.../.#.##/#..##",
        '-' to "...../...../...../.###./...../...../.....",
        ':' to "././#/./#/./.",
    ).mapValues { it.value.split('/').take(7) }

    private fun paint(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    private fun bitmap(w: Int, h: Int): Bitmap =
        Bitmap.createBitmap(w.coerceAtLeast(1), h.coerceAtLeast(1), Bitmap.Config.ARGB_8888)

    /** columnas de puntos que ocupa el texto (1 columna de separación) */
    private fun columns(text: String): Int =
        (text.sumOf { (DIGITS[it]?.get(0)?.length ?: 0) + 1 } - 1).coerceAtLeast(1)

    private fun dots(c: Canvas, text: String, x: Float, y: Float, pitch: Float, s: Style, color: Int = s.fg) {
        val on = paint(color)
        val off = paint(s.off)
        var cx = x
        for (ch in text) {
            val g = DIGITS[ch] ?: continue
            for (row in 0 until 7) for (col in g[row].indices) {
                c.drawCircle(
                    cx + (col + 0.5f) * pitch, y + (row + 0.5f) * pitch, pitch * 0.36f,
                    if (g[row][col] == '#') on else off,
                )
            }
            cx += (g[0].length + 1) * pitch
        }
    }

    /** etiqueta monoespaciada; se encoge y recorta para no salirse de [maxWidth] */
    private fun label(
        c: Canvas, text: String, x: Float, baseline: Float, size: Float, color: Int, maxWidth: Float,
        center: Boolean = false, bold: Boolean = false,
    ) {
        val p = paint(color).apply {
            textSize = size
            typeface = Typeface.create(Typeface.MONOSPACE, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        var t = text
        val wide = p.measureText(t)
        if (wide > maxWidth) p.textSize = size * (maxWidth / wide).coerceAtLeast(0.8f)
        if (p.measureText(t) > maxWidth) {
            while (t.length > 1 && p.measureText("$t…") > maxWidth) t = t.dropLast(1)
            t = "$t…"
        }
        val left = if (center) x - p.measureText(t) / 2f else x
        c.drawText(t, left, baseline, p)
    }

    /** fondo redondeado: color con transparencia o foto oscurecida */
    fun background(w: Int, h: Int, s: Style, density: Float): Bitmap {
        val bmp = bitmap(w, h)
        val c = Canvas(bmp)
        val r = min(26f * density, 0.22f * h)
        val box = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val photo = s.photo
        val alpha = (s.opacity.coerceIn(0, 100) * 255) / 100
        if (photo != null) {
            c.save()
            c.clipPath(Path().apply { addRoundRect(box, r, r, Path.Direction.CW) })
            val scale = maxOf(w / photo.width.toFloat(), h / photo.height.toFloat())
            val pw = photo.width * scale
            val ph = photo.height * scale
            c.drawBitmap(
                photo, null, RectF((w - pw) / 2f, (h - ph) / 2f, (w + pw) / 2f, (h + ph) / 2f),
                Paint(Paint.FILTER_BITMAP_FLAG).apply { this.alpha = alpha },
            )
            c.drawRect(box, paint(((alpha * 45 / 100) shl 24)))   // velo para que se lea
            c.restore()
        } else {
            c.drawRoundRect(box, r, r, paint((s.background and 0x00FFFFFF) or (alpha shl 24)))
        }
        val line = paint((s.fg and 0x00FFFFFF) or ((alpha * 38 / 255) shl 24)).apply {
            style = Paint.Style.STROKE
            strokeWidth = density
        }
        val i = density / 2f
        c.drawRoundRect(RectF(i, i, w - i, h - i), r, r, line)
        return bmp
    }

    /** Hora: dos filas o una sola, la que permita puntos más grandes. */
    fun clock(w: Int, h: Int, s: Style, d: Float, hh: String, mm: String): Bitmap {
        val bmp = background(w, h, s, d)
        val c = Canvas(bmp)
        val pad = min(18f * d, 0.14f * h)
        val bw = w - 2 * pad
        val bh = h - 2 * pad
        val stacked = min(bw / columns(hh), bh / 16f)
        val line = "$hh:$mm"
        val single = min(bw / columns(line), bh / 7f)
        if (stacked > single) {
            val x = (w - columns(hh) * stacked) / 2f
            val y = (h - 16 * stacked) / 2f
            dots(c, hh, x, y, stacked, s)
            dots(c, mm, x, y + 9 * stacked, stacked, s)
        } else {
            dots(c, line, (w - columns(line) * single) / 2f, (h - 7 * single) / 2f, single, s)
        }
        c.drawCircle(w - pad, pad, 3.5f * d, paint(s.accent))
        return bmp
    }

    /** Fecha: día grande y, si hay ancho, el mes entero como puntos (hoy en color de acento). */
    fun date(
        w: Int, h: Int, s: Style, d: Float,
        day: Int, weekday: String, month: String, firstColumn: Int, daysInMonth: Int,
    ): Bitmap {
        val bmp = background(w, h, s, d)
        val c = Canvas(bmp)
        val pad = min(16f * d, 0.14f * h)
        val num = "%02d".format(day)
        val wide = w >= h * 1.7f
        if (wide) {
            val gridPitch = min((h - 2 * pad) / 6f, w * 0.3f / 7f)
            val gridX = w - pad - 7 * gridPitch
            val rows = (firstColumn + daysInMonth + 6) / 7
            val gridY = (h - rows * gridPitch) / 2f
            for (n in 1..daysInMonth) {
                val cell = firstColumn + n - 1
                val color = when {
                    n == day -> s.accent
                    n < day -> s.dim
                    else -> s.off
                }
                c.drawCircle(
                    gridX + (cell % 7 + 0.5f) * gridPitch, gridY + (cell / 7 + 0.5f) * gridPitch,
                    gridPitch * 0.3f, paint(color),
                )
            }
            val pitch = min((h - 2 * pad) / 7f, w * 0.34f / columns(num))
            dots(c, num, pad, (h - 7 * pitch) / 2f, pitch, s)
            val tx = pad + columns(num) * pitch + 10 * d
            val room = gridX - tx - 6 * d
            val size = min(17f * d, h * 0.2f)
            label(c, weekday, tx, h / 2f - 2 * d, size, s.fg, room, bold = true)
            label(c, month, tx, h / 2f + size, size * 0.9f, s.dim, room)
        } else {
            val size = min(15f * d, h * 0.13f)
            val pitch = min((w - 2 * pad) / columns(num), (h - 2 * pad - 3.2f * size) / 7f)
            label(c, weekday, w / 2f, pad + size, size, s.fg, w - 2 * pad, center = true, bold = true)
            dots(c, num, (w - columns(num) * pitch) / 2f, (h - 7 * pitch) / 2f, pitch, s)
            label(c, month, w / 2f, h - pad, size, s.dim, w - 2 * pad, center = true)
        }
        return bmp
    }

    /** Auriculares. [level], [left], [right], [case]: 0..100, o null si el equipo no informa ese dato. */
    fun buds(
        w: Int, h: Int, s: Style, d: Float,
        name: String?, level: Int?, left: Int?, right: Int?, case: Int?, message: String,
    ): Bitmap {
        val bmp = background(w, h, s, d)
        val c = Canvas(bmp)
        val pad = min(16f * d, 0.14f * h)
        val size = min(13f * d, h * 0.14f)
        label(c, name?.uppercase() ?: "AURICULARES", pad, pad + size, size, s.dim, w - 2 * pad - 12 * d)
        val main = level ?: listOfNotNull(left, right).minOrNull()
        val text = if (name != null && main != null) "$main%" else "--"
        val pitch = min((w - 2 * pad) / columns(text), (h - 2 * pad - 3.4f * size) / 7f)
        dots(c, text, pad, (h - 7 * pitch) / 2f, pitch, s, if (name == null) s.dim else s.fg)

        val detail = buildList {
            if (left != null) add("I $left")
            if (right != null) add("D $right")
            if (case != null) add("EST $case")
        }.joinToString(" · ")
        val bottom = if (name == null || (main == null && detail.isEmpty())) message else detail
        if (bottom.isNotEmpty()) {
            label(c, bottom, pad, h - pad, size, s.fg, w - 2 * pad)
        } else if (main != null) {
            val step = (w - 2 * pad) / 10f
            val lit = (main + 5) / 10
            for (i in 0 until 10) {
                c.drawCircle(pad + (i + 0.5f) * step, h - pad - step * 0.4f, step * 0.32f, paint(if (i < lit) s.fg else s.off))
            }
        }
        if (name != null && main != null && main <= 15) c.drawCircle(w - pad, pad, 3.5f * d, paint(s.accent))
        return bmp
    }

    /** Carátula cuadrada con esquinas redondeadas, o una rejilla de puntos si no hay imagen. */
    fun cover(side: Int, s: Style, art: Bitmap?): Bitmap {
        val bmp = bitmap(side, side)
        val c = Canvas(bmp)
        val r = side * 0.16f
        val box = RectF(0f, 0f, side.toFloat(), side.toFloat())
        if (art != null) {
            c.clipPath(Path().apply { addRoundRect(box, r, r, Path.Direction.CW) })
            val scale = maxOf(side / art.width.toFloat(), side / art.height.toFloat())
            val aw = art.width * scale
            val ah = art.height * scale
            c.drawBitmap(
                art, null, RectF((side - aw) / 2f, (side - ah) / 2f, (side + aw) / 2f, (side + ah) / 2f),
                Paint(Paint.FILTER_BITMAP_FLAG),
            )
        } else {
            c.drawRoundRect(box, r, r, paint(s.off))
            val step = side / 8f
            val heights = intArrayOf(2, 4, 3, 5, 2)
            heights.forEachIndexed { i, n ->
                for (k in 0 until n) c.drawCircle((i + 2) * step, side - (k + 1.8f) * step, step * 0.3f, paint(s.dim))
            }
        }
        return bmp
    }

    fun trackInfo(w: Int, h: Int, s: Style, title: String, artist: String): Bitmap {
        val bmp = bitmap(w, h)
        val c = Canvas(bmp)
        val size = min(h * 0.42f, w * 0.085f)
        label(c, title, 0f, h * 0.46f, size, s.fg, w.toFloat(), bold = true)
        label(c, artist, 0f, h * 0.9f, size * 0.82f, s.dim, w.toFloat())
        return bmp
    }

    /** barra de 28 puntos; el punto actual va en color de acento */
    fun progress(w: Int, h: Int, s: Style, positionMs: Long, durationMs: Long): Bitmap {
        val bmp = bitmap(w, h)
        if (durationMs <= 0) return bmp
        val c = Canvas(bmp)
        val n = 28
        val step = w / n.toFloat()
        val fraction = (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
        val head = (fraction * (n - 1)).roundToInt()
        val radius = min(step * 0.32f, h * 0.2f)
        for (i in 0 until n) {
            val color = if (i == head) s.accent else if (i < head) s.fg else s.off
            c.drawCircle((i + 0.5f) * step, h * 0.27f, radius, paint(color))
        }
        val size = h * 0.42f
        label(c, time(positionMs), 0f, h * 0.95f, size, s.dim, w / 2f)
        val total = time(durationMs)
        val p = paint(s.dim).apply { textSize = size; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL) }
        c.drawText(total, w - p.measureText(total), h * 0.95f, p)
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
