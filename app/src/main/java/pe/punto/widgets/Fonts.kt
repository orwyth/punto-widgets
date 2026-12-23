package pe.punto.widgets

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

/** Fuentes que la persona añade (.ttf u .otf). Se guardan dentro de la app, sin Internet. */
object Fonts {
    private val loaded = HashMap<String, Typeface>()
    private var folder: File? = null

    /** la fuente elegida para el widget que se está dibujando en este hilo; null es la predeterminada */
    private val current = ThreadLocal<String?>()

    private fun dir(ctx: Context) = File(ctx.filesDir, "fuentes").apply { mkdirs() }.also { folder = it }

    /** se llama al empezar a dibujar un widget */
    fun begin(ctx: Context, name: String?) {
        dir(ctx)
        current.set(name)
    }

    fun names(ctx: Context): List<String> =
        dir(ctx).listFiles().orEmpty().filter { it.extension in EXTENSIONS }.map { it.nameWithoutExtension }.sorted()

    @Synchronized
    fun byName(name: String?): Typeface? {
        if (name.isNullOrBlank()) return null
        loaded[name]?.let { return it }
        val file = folder?.listFiles()?.firstOrNull { it.extension in EXTENSIONS && it.nameWithoutExtension == name } ?: return null
        return Typeface.Builder(file).build()?.also { loaded[name] = it }
    }

    /** la fuente para dibujar texto normal: la del widget o, si no hay, la monoespaciada */
    fun face(bold: Boolean, name: String? = current.get()): Typeface {
        val base = byName(name) ?: Typeface.MONOSPACE
        return Typeface.create(base, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    /** copia la fuente elegida y devuelve su nombre, o null si no es una fuente válida */
    fun import(ctx: Context, uri: Uri): String? = try {
        var display = uri.lastPathSegment.orEmpty()
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
            if (it.moveToFirst()) display = it.getString(0).orEmpty()
        }
        val ext = display.substringAfterLast('.', "ttf").lowercase().let { if (it in EXTENSIONS) it else "ttf" }
        val name = display.substringBeforeLast('.').replace(Regex("[^\\p{L}\\p{N} _.-]"), "").trim().take(40).ifEmpty { "Fuente" }
        val file = File(dir(ctx), "$name.$ext")
        ctx.contentResolver.openInputStream(uri)?.use { from -> file.outputStream().use { from.copyTo(it) } }
        if (Typeface.Builder(file).build() == null) {
            file.delete()
            null
        } else {
            synchronized(this) { loaded.remove(name) }
            name
        }
    } catch (e: Exception) {
        null
    }

    fun remove(ctx: Context, name: String) {
        dir(ctx).listFiles()?.filter { it.nameWithoutExtension == name }?.forEach { it.delete() }
        synchronized(this) { loaded.remove(name) }
    }

    private val EXTENSIONS = setOf("ttf", "otf")
}
