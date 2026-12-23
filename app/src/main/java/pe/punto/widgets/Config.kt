package pe.punto.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import org.json.JSONObject
import java.io.File
import kotlin.random.Random

object Palette {
    val BACKGROUNDS = linkedMapOf(
        "Carbón" to 0xFF101012.toInt(), "Negro" to 0xFF000000.toInt(), "Blanco" to 0xFFF4F4F1.toInt(),
        "Gris" to 0xFF2B2B30.toInt(), "Azul" to 0xFF0E1A2E.toInt(), "Verde" to 0xFF10251C.toInt(),
        "Vino" to 0xFF2A0F17.toInt(), "Arena" to 0xFFE9DFCB.toInt(),
    )
    val ACCENTS = linkedMapOf(
        "Rojo" to 0xFFD71921.toInt(), "Naranja" to 0xFFFF7A1A.toInt(), "Amarillo" to 0xFFFFC928.toInt(),
        "Verde" to 0xFF2FCB74.toInt(), "Celeste" to 0xFF35B8FF.toInt(), "Lila" to 0xFFA87BFF.toInt(),
        "Rosa" to 0xFFFF5C9D.toInt(),
    )
    val TEXTS = linkedMapOf(
        "Blanco" to 0xFFF2F2F2.toInt(), "Negro" to 0xFF141416.toInt(), "Crema" to 0xFFF3E7CE.toInt(),
        "Menta" to 0xFFB9F5D8.toInt(), "Cielo" to 0xFFBFE3FF.toInt(), "Durazno" to 0xFFFFD2B8.toInt(),
    )
}

/** Combinación completa de colores lista para aplicar. */
class Theme(
    val name: String, val background: Int, val background2: Int?, val accent: Int,
    val text: Int?, val border: Int?, val borderOpacity: Int = 15,
    val background3: Int? = null, val border2: Int? = null,
) {
    fun apply(c: Config) = c.copy(
        background = background, background2 = background2, background3 = background3, accent = accent,
        textColor = text, borderColor = border, borderColor2 = border2, borderOpacity = borderOpacity,
        borderWidth = c.borderWidth.coerceAtLeast(1), photo = null,
        pluginBackground = false,   // elegir un tema reemplaza el fondo propio de un plugin
        opacity = if (c.opacity < 40) 100 else c.opacity,
    )

    companion object {
        private fun c(rgb: Long) = (0xFF000000L or rgb).toInt()

        val ALL = listOf(
            Theme("Punto", c(0x101012), null, c(0xD71921), null, null),
            Theme("Papel", c(0xF4F4F1), null, c(0xD71921), null, null),
            Theme("Aurora", c(0x0B1F3A), c(0x1F6F5C), c(0x7CFFB2), null, c(0x7CFFB2), 45, border2 = c(0x6A8CFF)),
            Theme("Atardecer", c(0x2A1050), c(0x9E2F5C), c(0xFFC857), null, null, background3 = c(0xD9663A)),
            Theme("Océano", c(0x04121F), c(0x0F4C75), c(0x4FD1FF), c(0xE6F6FF), c(0x4FD1FF), 30),
            Theme("Arcoíris", c(0x101012), null, c(0xFF5C9D), null, c(0xFF5C9D), 100, border2 = c(0x35B8FF)),
            Theme("Neón", c(0x08080C), c(0x1B0B2E), c(0xFF2BD6), c(0xDFFBFF), c(0x2BF0FF), 70),
            Theme("Arena", c(0xEFE3CC), c(0xD9C2A0), c(0xB5442A), c(0x2A2118), null),
            Theme("Bosque", c(0x0E1F17), null, c(0xFFB347), c(0xE9F2E4), null),
            Theme("Chicle", c(0xFFD6E8), c(0xCFE0FF), c(0xE0218A), c(0x2B1830), null),
            Theme("Terminal", c(0x000000), null, c(0x39FF88), c(0x39FF88), c(0x39FF88), 45),
        )

        /** combinación al azar con armonía de color: tonos vecinos de fondo y acento contrastado */
        fun random(r: Random): Theme {
            val hue = r.nextFloat() * 360f
            val step = (if (r.nextBoolean()) 1 else -1) * (30f + r.nextFloat() * 50f)
            val contrast = hue + listOf(180f, 150f, 210f, 120f)[r.nextInt(4)]
            fun hsv(h: Float, s: Float, v: Float) = ColorMath.fromHsv(((h % 360f) + 360f) % 360f, s, v)
            return if (r.nextInt(4) == 0) {
                Theme(
                    "Al azar", hsv(hue, 0.14f, 0.98f), hsv(hue + step, 0.22f, 0.93f), hsv(contrast, 0.85f, 0.72f),
                    hsv(hue, 0.5f, 0.18f), null,
                )
            } else {
                val ring = r.nextBoolean()
                Theme(
                    "Al azar", hsv(hue, 0.7f, 0.16f), hsv(hue + step, 0.65f, 0.34f), hsv(contrast, 0.7f, 1f), null,
                    if (ring) hsv(contrast, 0.7f, 1f) else null, if (ring) 60 else 15,
                    if (r.nextBoolean()) hsv(hue + step * 2, 0.6f, 0.45f) else null,
                    if (ring) hsv(hue + step, 0.6f, 1f) else null,
                )
            }
        }
    }
}

/** Ajustes propios de un widget colocado. Los colores null son automáticos. */
data class Config(
    val background: Int = Palette.BACKGROUNDS.values.first(),
    val opacity: Int = 100,
    val accent: Int = Palette.ACCENTS.values.first(),
    val photo: String? = null,
    val zone: String? = null,       // null = hora del teléfono
    val hours: Int = 0,             // 0 según el teléfono, 24 o 12
    val caption: String = "",       // nombre mostrado en hora y fecha
    val icon: Int = 0,              // dibujo de los auriculares
    val plugin: String? = null,
    val background2: Int? = null,
    val direction: Int = 0,
    val borderColor: Int? = null,
    val borderWidth: Int = 1,
    val borderOpacity: Int = 15,
    val radius: Int = -1,
    val textColor: Int? = null,
    val plate: Boolean = true,
    val plateColor: Int? = null,
    val margin: Int = 100,
    val dot: Boolean = true,
    val labels: Boolean = true,
    val cover: Boolean = true,
    val layout: Int = 0,            // 0 = se adapta solo
    val background3: Int? = null,
    val borderColor2: Int? = null,
    val pluginBackground: Boolean = true,   // usar el fondo que trae el plugin, si trae uno
    val image: String? = null,      // foto del widget Imagen
    val imageMode: Int = 0,         // 0 en puntos, 1 normal
    val detail: Int = 40,           // puntos a lo largo del lado corto
    val original: Boolean = false,  // puntos con los colores de la foto
    val invert: Boolean = false,    // claro <-> oscuro
    val fill: Boolean = true,       // llenar la caja (recorta) o mostrarla entera
    val imageRound: Int = 0,        // esquinas de la imagen: 0 rectas, 100 círculo
    val imageOpacity: Int = 100,    // independiente de la del fondo
    val rotation: Int = 0,          // giros de 90° a la derecha
    val flipH: Boolean = false,
    val flipV: Boolean = false,
    val cropL: Int = 0,             // recorte por lado, en %
    val cropT: Int = 0,
    val cropR: Int = 0,
    val cropB: Int = 0,
    val font: String? = null,       // fuente propia para los textos normales
) {
    fun toJson(): String = JSONObject()
        .put("background", background).put("opacity", opacity).put("accent", accent)
        .put("photo", photo ?: "").put("zone", zone ?: "").put("hours", hours)
        .put("caption", caption).put("icon", icon).put("plugin", plugin ?: "")
        .putOpt("background2", background2).put("direction", direction)
        .putOpt("borderColor", borderColor).put("borderWidth", borderWidth)
        .put("borderOpacity", borderOpacity).put("radius", radius)
        .putOpt("textColor", textColor).put("plate", plate).putOpt("plateColor", plateColor)
        .put("margin", margin).put("dot", dot).put("labels", labels).put("cover", cover)
        .put("layout", layout).putOpt("background3", background3).putOpt("borderColor2", borderColor2)
        .put("pluginBackground", pluginBackground)
        .put("image", image ?: "").put("imageMode", imageMode).put("detail", detail)
        .put("original", original).put("invert", invert).put("fill", fill)
        .put("imageRound", imageRound).put("imageOpacity", imageOpacity).put("rotation", rotation)
        .put("flipH", flipH).put("flipV", flipV).put("cropL", cropL).put("cropT", cropT)
        .put("cropR", cropR).put("cropB", cropB).put("font", font ?: "")
        .toString()

    fun style(ctx: Context) = Style(
        background = background, opacity = opacity, accent = accent,
        photo = photo?.let { Photos.load(ctx, it) }, background2 = background2, direction = direction,
        borderColor = borderColor, borderWidth = borderWidth, borderOpacity = borderOpacity,
        radius = radius, background3 = background3, borderColor2 = borderColor2, textColor = textColor, plate = plate, plateColor = plateColor,
        margin = margin, dot = dot, labels = labels, cover = cover,
    )

    /** vuelve a la apariencia original sin tocar zona, nombre, plugin ni dibujo */
    fun restyled() = Config(
        zone = zone, hours = hours, caption = caption, icon = icon, plugin = plugin, image = image,
        imageMode = imageMode, detail = detail, original = original, invert = invert, fill = fill,
        imageRound = imageRound, imageOpacity = imageOpacity, rotation = rotation, flipH = flipH, flipV = flipV,
        cropL = cropL, cropT = cropT, cropR = cropR, cropB = cropB, font = font,
    )

    /** la foto con los giros, volteos y recortes elegidos */
    fun edited(src: Bitmap): Bitmap {
        if (rotation % 4 == 0 && !flipH && !flipV && cropL + cropT + cropR + cropB == 0) return src
        val m = android.graphics.Matrix()
        m.postRotate(90f * (rotation % 4))
        m.postScale(if (flipH) -1f else 1f, if (flipV) -1f else 1f)
        val turned = Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        val l = turned.width * cropL.coerceIn(0, 45) / 100
        val t = turned.height * cropT.coerceIn(0, 45) / 100
        val r = turned.width * cropR.coerceIn(0, 45) / 100
        val b = turned.height * cropB.coerceIn(0, 45) / 100
        val w = (turned.width - l - r).coerceAtLeast(1)
        val h = (turned.height - t - b).coerceAtLeast(1)
        return if (l + t + r + b == 0) turned else Bitmap.createBitmap(turned, l, t, w, h)
    }

    companion object {
        fun fromJson(text: String?): Config {
            val base = Config()
            if (text == null) return base
            return try {
                val o = JSONObject(text)
                fun color(key: String) = if (o.has(key)) o.optInt(key) else null
                Config(
                    o.optInt("background", base.background), o.optInt("opacity", base.opacity),
                    o.optInt("accent", base.accent), o.optString("photo").ifEmpty { null },
                    o.optString("zone").ifEmpty { null }, o.optInt("hours", 0), o.optString("caption"),
                    o.optInt("icon", 0), o.optString("plugin").ifEmpty { null },
                    color("background2"), o.optInt("direction", 0), color("borderColor"),
                    o.optInt("borderWidth", base.borderWidth), o.optInt("borderOpacity", base.borderOpacity),
                    o.optInt("radius", -1), color("textColor"), o.optBoolean("plate", true),
                    color("plateColor"), o.optInt("margin", 100), o.optBoolean("dot", true),
                    o.optBoolean("labels", true), o.optBoolean("cover", true), o.optInt("layout", 0),
                    color("background3"), color("borderColor2"), o.optBoolean("pluginBackground", true),
                    o.optString("image").ifEmpty { null }, o.optInt("imageMode", 0), o.optInt("detail", 40),
                    o.optBoolean("original", false), o.optBoolean("invert", false), o.optBoolean("fill", true),
                    o.optInt("imageRound", 0), o.optInt("imageOpacity", 100), o.optInt("rotation", 0),
                    o.optBoolean("flipH", false), o.optBoolean("flipV", false), o.optInt("cropL", 0),
                    o.optInt("cropT", 0), o.optInt("cropR", 0), o.optInt("cropB", 0), o.optString("font").ifEmpty { null },
                )
            } catch (e: Exception) {
                base
            }
        }
    }
}

object Store {
    fun prefs(ctx: Context) = ctx.getSharedPreferences("punto", Context.MODE_PRIVATE)

    fun config(ctx: Context, id: Int) = Config.fromJson(prefs(ctx).getString("widget_$id", null))

    fun save(ctx: Context, id: Int, config: Config) {
        prefs(ctx).edit().putString("widget_$id", config.toJson()).apply()
    }

    fun delete(ctx: Context, id: Int) {
        prefs(ctx).edit().remove("widget_$id").apply()
    }

    /** últimos colores elegidos con el selector */
    fun recentColors(ctx: Context): List<Int> =
        prefs(ctx).getString("recientes", "").orEmpty().split(',').mapNotNull { it.toIntOrNull() }

    fun remember(ctx: Context, color: Int) {
        val list = (listOf(color) + recentColors(ctx).filter { it != color }).take(10)
        prefs(ctx).edit().putString("recientes", list.joinToString(",")).apply()
    }
}

object Photos {
    private val cache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    private fun folder(ctx: Context) = File(ctx.filesDir, "fotos").apply { mkdirs() }

    fun load(ctx: Context, name: String): Bitmap? {
        cache.get(name)?.let { return it }
        val file = File(folder(ctx), name)
        if (!file.exists()) return null
        val options = BitmapFactory.Options()
        options.inJustDecodeBounds = true
        BitmapFactory.decodeFile(file.path, options)
        options.inSampleSize = 1
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > 1000) options.inSampleSize *= 2
        options.inJustDecodeBounds = false
        return BitmapFactory.decodeFile(file.path, options)?.also { cache.put(name, it) }
    }

    /** copia la imagen elegida y devuelve su nombre, o null si no es una imagen válida */
    fun import(ctx: Context, uri: Uri): String? = try {
        val name = "foto_" + System.currentTimeMillis()
        val file = File(folder(ctx), name)
        ctx.contentResolver.openInputStream(uri)?.use { from -> file.outputStream().use { from.copyTo(it) } }
        if (load(ctx, name) == null) {
            file.delete()
            null
        } else name
    } catch (e: Exception) {
        null
    }

    /** borra fotos de hace más de un día que ningún widget usa */
    fun clean(ctx: Context) {
        val used = Store.prefs(ctx).all.filterKeys { it.startsWith("widget_") }
            .values.flatMap { Config.fromJson(it as? String).let { c -> listOfNotNull(c.photo, c.image) } }.toSet()
        val old = System.currentTimeMillis() - 86_400_000L
        folder(ctx).listFiles()?.filter { it.name !in used && it.lastModified() < old }?.forEach { it.delete() }
    }
}
