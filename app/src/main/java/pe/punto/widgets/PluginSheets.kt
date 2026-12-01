package pe.punto.widgets

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast

/** Confirmaciones de plugins compartidas por las pantallas. */
object PluginSheets {
    fun copy(activity: Activity, label: String, text: String, done: String) {
        activity.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(activity, done, Toast.LENGTH_LONG).show()
    }

    /** la ficha completa de la API, para que una IA escriba plugins que funcionen a la primera */
    fun copyGuide(activity: Activity) {
        val guide = activity.assets.open("guia-ia.md").bufferedReader().use { it.readText() }
        copy(activity, "Guía de plugins de Punto", guide, "Guía copiada. Pégala en tu IA y describe tu widget.")
    }

    /** muestra autor y permisos; al aceptar instala y llama a [done] */
    fun install(activity: Activity, plugin: Plugin, source: String, done: () -> Unit) {
        val old = PluginStore.get(activity, plugin.id)
        val kind = if (plugin.code == null) "Plugin de diseño (JSON)" else "Plugin con código (JavaScript, aislado y sin Internet)"
        val permissions = if (plugin.permissions.isEmpty()) "No pide ningún permiso." else
            "Podrá leer:\n" + plugin.permissions.joinToString("\n") { "●  ${it.title}: ${it.detail}" }
        val replaces = old?.let { "\n\nReemplaza a \"${it.name}\" (v${it.version}, de ${it.author})." }.orEmpty()
        Ui.ask(
            activity, "${if (old == null) "Instalar" else "Actualizar"} ${plugin.name}",
            "De ${plugin.author} · v${plugin.version}\n$kind\n\n$permissions$replaces",
            "Permitir e instalar",
        ) {
            PluginStore.install(activity, plugin, source)
            Widgets.update(activity, Kind.PLUGIN)
            done()
        }
    }
}
