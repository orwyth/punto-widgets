package pe.punto.widgets

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.Toast

/** Pantalla principal con cuatro pestañas. */
class MainActivity : Activity() {
    private val tabs = listOf("Widgets", "Míos", "Plugins", "Ajustes")
    private var tab = 0
    private lateinit var content: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var navigation: LinearLayout

    private fun dp(v: Int) = Ui.dp(this, v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tab = savedInstanceState?.getInt(TAB) ?: intent.getIntExtra(TAB, 0)
        val root = Ui.column(this)
        content = Ui.column(this).apply { setPadding(dp(16), dp(8), dp(16), dp(24)) }
        scroll = ScrollView(this).apply { addView(content) }
        root.addView(scroll, Ui.params(this, height = 0, weight = 1f))
        navigation = Ui.row(this).apply {
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = Ui.shape(this@MainActivity, Ui.CARD, 30, Ui.STROKE)
        }
        root.addView(navigation, Ui.params(this).apply { setMargins(dp(16), dp(6), dp(16), dp(10)) })
        Ui.fitSystem(this, root)
        setContentView(root)
        Photos.clean(this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(TAB, tab)
    }

    override fun onResume() {
        super.onResume()
        Widgets.updateAll(this)
        show()
        publishPickerPreviews()
    }

    private fun show(keepScroll: Boolean = true) {
        val y = if (keepScroll) scroll.scrollY else 0
        content.removeAllViews()
        when (tab) {
            0 -> gallery()
            1 -> mine()
            2 -> plugins()
            else -> settings()
        }
        navigation.removeAllViews()
        tabs.forEachIndexed { i, name ->
            val item = Ui.pill(this, name, i == tab) {
                tab = i
                show(false)
            }
            item.textSize = 13f
            item.setPadding(dp(4), dp(8), dp(4), dp(8))
            if (i != tab) {
                item.background = null
                item.setTextColor(Ui.DIM)
            }
            navigation.addView(item, Ui.params(this, 0, weight = 1f))
        }
        scroll.post { scroll.scrollTo(0, y) }
    }

    private fun header(title: String, subtitle: String) {
        val mark = Faces.bitmap(dp(150), dp(30))
        Faces.dotsIn(
            android.graphics.Canvas(mark), title.uppercase(), RectF(0f, 0f, mark.width.toFloat(), mark.height.toFloat()),
            Style(0, 100, Ui.RED), Ui.TEXT, Align.START,
        )
        content.addView(ImageView(this).apply {
            setImageBitmap(mark)
            contentDescription = title
        }, Ui.params(this, Ui.WRAP, top = 18))
        content.addView(Ui.text(this, subtitle, 14f, Ui.DIM), Ui.params(this, top = 8))
    }

    private fun add(view: View, top: Int = 12) = content.addView(view, Ui.params(this, top = top))

    private fun edit(kind: Kind, plugin: String? = null) {
        startActivity(Intent(this, EditorActivity::class.java).putExtra(EditorActivity.KIND, kind.name).putExtra(EditorActivity.PLUGIN, plugin))
    }

    private fun widgetCard(kind: Kind, wDp: Int, hDp: Int, maxW: Int): LinearLayout {
        val card = Ui.card(this) { edit(kind) }
        card.addView(Ui.preview(this, wDp, hDp, maxW, hDp) { Widgets.views(this, kind, Config(), it, 0) })
        card.addView(Ui.text(this, kind.title, 16f, bold = true), Ui.params(this, top = 12))
        card.addView(Ui.text(this, kind.description, 12f, Ui.DIM).apply { minLines = 2 }, Ui.params(this, top = 2))
        return card
    }

    // ---------- pestaña Widgets
    private fun gallery() {
        header("Punto", "Elige un widget y hazlo tuyo")
        if (!Media.hasAccess(this) || !Buds.allowed(this)) {
            val card = Ui.card(this) {
                tab = 3
                show(false)
            }
            card.addView(Ui.text(this, "● Faltan permisos", 15f, Ui.RED, true))
            card.addView(Ui.text(this, "Toca para activar música y auriculares", 12f, Ui.DIM), Ui.params(this, top = 2))
            add(card, 18)
        }
        val inner = Ui.screenWidth(this) - 32 - 28
        val half = (Ui.screenWidth(this) - 32 - 12) / 2 - 28
        val pair = Ui.row(this).apply { gravity = Gravity.TOP }
        pair.addView(widgetCard(Kind.CLOCK, 150, 150, half), Ui.params(this, 0, end = 12, weight = 1f))
        pair.addView(widgetCard(Kind.BUDS, 150, 150, half), Ui.params(this, 0, weight = 1f))
        add(pair, 18)
        add(widgetCard(Kind.DATE, 340, 110, inner))
        add(widgetCard(Kind.MUSIC, 340, 140, inner))
    }

    // ---------- pestaña Míos
    private fun mine() {
        header("Míos", "Toca un widget para cambiar solo ese")
        val inner = Ui.screenWidth(this) - 32 - 28
        var count = 0
        for (kind in Kind.values()) for (id in kind.ids(this)) {
            count++
            val size = Size.ofWidget(this, id, kind)
            val config = Store.config(this, id)
            val card = Ui.card(this) {
                startActivity(Intent(this, EditorActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
            }
            card.addView(Ui.preview(this, size.wDp, size.hDp, inner, 200) { Widgets.views(this, kind, config, it, id) })
            val name = config.plugin?.let { PluginStore.get(this, it)?.name } ?: kind.title
            card.addView(Ui.text(this, name, 14f, bold = true), Ui.params(this, top = 10))
            add(card)
        }
        if (count == 0) add(Ui.text(this, "Todavía no has añadido ningún widget.", 14f, Ui.DIM), 30)
    }

    // ---------- pestaña Plugins
    private fun plugins() {
        header("Plugins", "Diseños nuevos, con tus permisos")
        val actions = Ui.row(this)
        actions.addView(Ui.pill(this, "Importar", true) {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
            startActivityForResult(pick, IMPORT)
        }, Ui.params(this, 0, end = 8, weight = 1f))
        actions.addView(Ui.pill(this, "Guardar plantilla") {
            val create = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/json").putExtra(Intent.EXTRA_TITLE, "mi-plugin.json")
            startActivityForResult(create, TEMPLATE)
        }, Ui.params(this, 0, weight = 1f))
        add(actions, 18)

        val installed = PluginStore.all(this)
        if (installed.isNotEmpty()) content.addView(Ui.section(this, "Instalados"))
        for (plugin in installed) add(pluginCard(plugin, null))
        val examples = PluginStore.examples(this).filter { (p, _) -> installed.none { it.id == p.id } }
        if (examples.isNotEmpty()) content.addView(Ui.section(this, "Ejemplos incluidos"))
        for ((plugin, source) in examples) add(pluginCard(plugin, source))
    }

    /** [source] distinto de null: todavía no está instalado */
    private fun pluginCard(plugin: Plugin, source: String?): View {
        val card = Ui.card(this)
        val inner = Ui.screenWidth(this) - 32 - 28
        card.addView(Ui.preview(this, 300, 140, inner, 140) { Widgets.preview(this, plugin, Config(), it) })
        card.addView(Ui.text(this, plugin.name, 17f, bold = true), Ui.params(this, top = 12))
        card.addView(Ui.text(this, "${plugin.author} · v${plugin.version}", 12f, Ui.DIM))
        if (plugin.description.isNotEmpty()) card.addView(Ui.text(this, plugin.description, 13f, Ui.DIM), Ui.params(this, top = 6))
        if (source != null) {
            card.addView(Ui.pill(this, "Instalar") { confirmInstall(plugin, source) }, Ui.params(this, top = 12))
            return card
        }
        val granted = PluginStore.granted(this, plugin)
        for (permission in plugin.permissions) {
            card.addView(Switch(this).apply {
                text = "Permiso: ${permission.title}"
                setTextColor(Ui.TEXT)
                isChecked = permission in granted
                setPadding(0, dp(10), 0, 0)
                setOnCheckedChangeListener { _, allowed ->
                    PluginStore.grant(this@MainActivity, plugin, permission, allowed)
                    Widgets.update(this@MainActivity, Kind.PLUGIN)
                    show()
                }
            }, Ui.params(this))
        }
        if (plugin.permissions.isEmpty()) card.addView(Ui.text(this, "No pide permisos", 12f, Ui.DIM), Ui.params(this, top = 8))
        val actions = Ui.row(this)
        actions.addView(Ui.pill(this, "Usar", true) { edit(Kind.PLUGIN, plugin.id) }, Ui.params(this, 0, end = 8, weight = 1f))
        actions.addView(Ui.pill(this, "Eliminar") {
            AlertDialog.Builder(this).setTitle("¿Eliminar ${plugin.name}?")
                .setMessage("Los widgets que lo usan te pedirán elegir otro.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Eliminar") { _, _ ->
                    PluginStore.delete(this, plugin.id)
                    Widgets.update(this, Kind.PLUGIN)
                    show()
                }.show()
        }, Ui.params(this, 0, weight = 1f))
        card.addView(actions, Ui.params(this, top = 12))
        return card
    }

    private fun confirmInstall(plugin: Plugin, source: String) {
        val old = PluginStore.get(this, plugin.id)
        val permissions = if (plugin.permissions.isEmpty()) "No pide ningún permiso." else
            "Podrá leer:\n" + plugin.permissions.joinToString("\n") { "• ${it.title}: ${it.detail}" }
        val replaces = old?.let { "\n\nReemplaza a \"${it.name}\" (v${it.version}, de ${it.author})." }.orEmpty()
        AlertDialog.Builder(this)
            .setTitle("${if (old == null) "Instalar" else "Actualizar"} ${plugin.name}")
            .setMessage("Autor: ${plugin.author} · v${plugin.version}\n\n$permissions$replaces")
            .setNegativeButton("Cancelar", null)
            .setPositiveButton("Permitir e instalar") { _, _ ->
                PluginStore.install(this, plugin, source)
                Widgets.update(this, Kind.PLUGIN)
                show()
            }.show()
    }

    private fun importPlugin(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)?.use { PluginStore.read(it) }
                ?: throw PluginError("No se pudo abrir el archivo")
            confirmInstall(PluginStore.parse(text), text)
        } catch (e: Exception) {
            AlertDialog.Builder(this).setTitle("Este plugin no cumple las reglas")
                .setMessage(e.message ?: "Archivo no válido").setPositiveButton("Entendido", null).show()
        }
    }

    // ---------- pestaña Ajustes
    private fun settings() {
        header("Ajustes", "Permisos y créditos")
        content.addView(Ui.section(this, "Permisos"))
        permission(
            "Música", "Acceso a notificaciones, para ver y controlar lo que suena. No se lee su contenido.",
            Media.hasAccess(this),
        ) { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        permission("Auriculares", "Bluetooth, para leer nombre y batería.", Buds.allowed(this)) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 1)
        }
        val help = Ui.card(this)
        help.addView(Ui.text(this, "¿Sale bloqueado?", 15f, bold = true))
        help.addView(
            Ui.text(this, "Abre la información de la app, toca ⋮ y elige \"Permitir ajustes restringidos\".", 13f, Ui.DIM),
            Ui.params(this, top = 4),
        )
        help.addView(Ui.pill(this, "Información de la app") {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        }, Ui.params(this, top = 12))
        add(help)
        content.addView(Ui.section(this, "Acerca de"))
        add(Ui.pill(this, "Créditos y licencias") {
            val license = assets.open("licencias/dotline-MIT.txt").bufferedReader().use { it.readText() }
            AlertDialog.Builder(this).setTitle("Créditos").setMessage(license).setPositiveButton("Cerrar", null).show()
        }, 0)
    }

    private fun permission(title: String, detail: String, ready: Boolean, ask: () -> Unit) {
        val card = Ui.card(this)
        card.addView(Ui.text(this, (if (ready) "✓ " else "● ") + title, 15f, if (ready) Ui.TEXT else Ui.RED, true))
        card.addView(Ui.text(this, detail, 13f, Ui.DIM), Ui.params(this, top = 4))
        if (!ready) card.addView(Ui.pill(this, "Activar", true) { ask() }, Ui.params(this, top = 12))
        add(card, 0)
        (card.layoutParams as LinearLayout.LayoutParams).bottomMargin = dp(12)
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) {
        if (results.isNotEmpty() && results[0] != 0) {
            Toast.makeText(this, "Puedes activarlo en la información de la app > Permisos", Toast.LENGTH_LONG).show()
        }
        Widgets.updateAll(this)
        show()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) return
        if (requestCode == IMPORT) importPlugin(uri)
        if (requestCode == TEMPLATE) {
            val saved = try {
                contentResolver.openOutputStream(uri)?.use { out ->
                    assets.open("plugins/bateria-anillo.json").use { it.copyTo(out) }
                } != null
            } catch (e: Exception) {
                false
            }
            val message = if (saved) "Plantilla guardada. Cambia su \"id\" y \"nombre\"." else "No se pudo guardar"
            Toast.makeText(this, message, Toast.LENGTH_LONG).show()
        }
    }

    /** en Android 15 o superior, el selector de widgets muestra el diseño real */
    private fun publishPickerPreviews() {
        if (Build.VERSION.SDK_INT < 35) return
        val version = packageManager.getPackageInfo(packageName, 0).longVersionCode
        if (Store.prefs(this).getLong("previews", -1) == version) return
        val manager = AppWidgetManager.getInstance(this)
        try {
            var all = true
            for (kind in Kind.values().filter { it != Kind.PLUGIN }) {
                val views = Widgets.views(this, kind, Config(), Size.of(this, kind.w, kind.h), 0)
                all = manager.setWidgetPreview(kind.component(this), AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN, views) && all
            }
            if (all) Store.prefs(this).edit().putLong("previews", version).apply()
        } catch (e: Exception) {
            android.util.Log.w("Punto", "vistas del selector", e)
        }
    }

    companion object {
        const val TAB = "tab"
        private const val IMPORT = 10
        private const val TEMPLATE = 11
    }
}
