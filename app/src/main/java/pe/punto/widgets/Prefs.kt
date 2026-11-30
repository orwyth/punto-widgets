package pe.punto.widgets

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File

object Prefs {
    val BACKGROUNDS = linkedMapOf(
        "Carbón" to 0xFF101012.toInt(), "Negro" to 0xFF000000.toInt(), "Blanco" to 0xFFF4F4F1.toInt(),
        "Azul" to 0xFF0E1A2E.toInt(), "Verde" to 0xFF10251C.toInt(), "Vino" to 0xFF2A0F17.toInt(),
    )
    val ACCENTS = linkedMapOf(
        "Rojo" to 0xFFD71921.toInt(), "Naranja" to 0xFFFF7A1A.toInt(), "Amarillo" to 0xFFFFC928.toInt(),
        "Verde" to 0xFF2FCB74.toInt(), "Celeste" to 0xFF35B8FF.toInt(), "Lila" to 0xFFA87BFF.toInt(),
    )

    fun of(ctx: Context) = ctx.getSharedPreferences("punto", Context.MODE_PRIVATE)

    private fun photoFile(ctx: Context) = File(ctx.filesDir, "fondo")

    fun style(ctx: Context): Style {
        val p = of(ctx)
        val file = photoFile(ctx)
        return Style(
            background = p.getInt("background", BACKGROUNDS.values.first()),
            opacity = p.getInt("opacity", 100),
            accent = p.getInt("accent", ACCENTS.values.first()),
            photo = if (file.exists()) cached(file) else null,
        )
    }

    private var photo: Bitmap? = null
    private var photoDate = 0L

    /** la barra de música pide el estilo cada segundo: la foto solo se decodifica si cambió */
    private fun cached(file: File): Bitmap? {
        if (photo == null || photoDate != file.lastModified()) {
            photo = decodeSmall(file)
            photoDate = file.lastModified()
        }
        return photo
    }

    /** decodifica reduciendo la foto para no gastar memoria */
    private fun decodeSmall(file: File) = BitmapFactory.Options().let { o ->
        o.inJustDecodeBounds = true
        BitmapFactory.decodeFile(file.path, o)
        o.inSampleSize = 1
        while (maxOf(o.outWidth, o.outHeight) / o.inSampleSize > 1200) o.inSampleSize *= 2
        o.inJustDecodeBounds = false
        BitmapFactory.decodeFile(file.path, o)
    }

    fun setPhoto(ctx: Context, uri: Uri): Boolean = try {
        val input = ctx.contentResolver.openInputStream(uri)
        if (input == null) false else {
            input.use { from -> photoFile(ctx).outputStream().use { from.copyTo(it) } }
            true
        }
    } catch (e: Exception) {
        false
    }

    fun clearPhoto(ctx: Context) {
        photoFile(ctx).delete()
    }
}
