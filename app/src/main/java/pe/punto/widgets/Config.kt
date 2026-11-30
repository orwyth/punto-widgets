package pe.punto.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import org.json.JSONObject
import java.io.File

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
}

/** Ajustes propios de un widget colocado. */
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
) {
    fun toJson(): String = JSONObject()
        .put("background", background).put("opacity", opacity).put("accent", accent)
        .put("photo", photo ?: "").put("zone", zone ?: "").put("hours", hours)
        .put("caption", caption).put("icon", icon).put("plugin", plugin ?: "")
        .toString()

    fun style(ctx: Context) = Style(background, opacity, accent, photo?.let { Photos.load(ctx, it) })

    companion object {
        fun fromJson(text: String?): Config {
            val base = Config()
            if (text == null) return base
            return try {
                val o = JSONObject(text)
                Config(
                    o.optInt("background", base.background), o.optInt("opacity", base.opacity),
                    o.optInt("accent", base.accent), o.optString("photo").ifEmpty { null },
                    o.optString("zone").ifEmpty { null }, o.optInt("hours", 0), o.optString("caption"),
                    o.optInt("icon", 0), o.optString("plugin").ifEmpty { null },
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
            .values.mapNotNull { Config.fromJson(it as? String).photo }.toSet()
        val old = System.currentTimeMillis() - 86_400_000L
        folder(ctx).listFiles()?.filter { it.name !in used && it.lastModified() < old }?.forEach { it.delete() }
    }
}
