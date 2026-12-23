package pe.punto.widgets

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/** Pantalla principal con cuatro pestañas. */
class MainActivity : Activity() {
    private class Page(val title: String, val icon: List<String>)

    private val pages = listOf(
        Page("Widgets", DotIcon.WIDGETS), Page("Míos", DotIcon.MINE),
        Page("Plugins", DotIcon.PLUGINS), Page("Ajustes", DotIcon.SETTINGS),
    )
    private var tab = 0
    private lateinit var content: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var navigation: SlideBar
    private var shownTab = -1
    private val icons = ArrayList<DotIcon>()

    private fun dp(v: Int) = Ui.dp(this, v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tab = savedInstanceState?.getInt(TAB) ?: intent.getIntExtra(TAB, 0)
        val root = Ui.column(this)
        content = Ui.column(this).apply { setPadding(dp(16), dp(8), dp(16), dp(24)) }
        scroll = ScrollView(this).apply { addView(content) }
        root.addView(scroll, Ui.params(this, height = 0, weight = 1f))
        val pill = dp(30).toFloat()
        navigation = SlideBar(this) { canvas, area, paint ->
            paint.color = Ui.RAISED
            canvas.drawRoundRect(area, pill, pill, paint)
        }.apply {
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = Ui.shape(this@MainActivity, Ui.CARD, 36, Ui.STROKE)
        }
        pages.forEachIndexed { i, page -> navigation.addView(navItem(i, page), Ui.params(this, 0, weight = 1f)) }
        root.addView(navigation, Ui.params(this).apply { setMargins(dp(16), dp(6), dp(16), dp(12)) })
        Ui.fitSystem(this, root)
        setContentView(root)
        Photos.clean(this)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(TAB, tab)
    }

    override fun onDestroy() {
        Motion.forget(this)
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        Widgets.updateAll(this)
        show()
        publishPickerPreviews()
    }

    private fun go(page: Int) {
        tab = page
        show(false)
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
        navigation.select(tab)
        icons.forEachIndexed { i, icon -> icon.show(if (i == tab) Ui.RED else Ui.DIM) }
        for (i in 0 until navigation.childCount) {
            val item = navigation.getChildAt(i) as ViewGroup
            item.isSelected = i == tab
            (item.getChildAt(1) as TextView).apply {
                setTextColor(if (i == tab) Ui.TEXT else Ui.DIM)
                typeface = android.graphics.Typeface.create(if (i == tab) "sans-serif-medium" else "sans-serif", android.graphics.Typeface.NORMAL)
            }
        }
        if (shownTab != tab) {
            val direction = if (shownTab < 0 || tab > shownTab) 1 else -1
            // la primera vez entra en cascada; al cambiar de pestaña llegan desde el lado
            Motion.enter(content.pieces(), dx = if (shownTab < 0) 0 else 36 * direction)
            shownTab = tab
        }
        scroll.post { scroll.scrollTo(0, y) }
    }

    private fun navItem(index: Int, page: Page): View {
        val chosen = index == tab
        val item = Ui.column(this).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, dp(9), 0, dp(7))
            contentDescription = page.title
            isSelected = chosen
        }
        Ui.touchable(item, Ui.shape(this, 0, 30))
        item.setOnClickListener { go(index) }
        item.addView(DotIcon(this, page.icon, if (chosen) Ui.RED else Ui.DIM).also { icons.add(it) })
        item.addView(Ui.text(this, page.title, 11f, if (chosen) Ui.TEXT else Ui.DIM, chosen), Ui.params(this, Ui.WRAP, top = 4))
        return item
    }

    private fun header(title: String, subtitle: String) {
        val line = Ui.row(this)
        val name = Ui.dotText(this, title, 4.6f).apply { play(100) }
        val mark = View(this).apply { background = Ui.oval(Ui.RED) }
        line.addView(name, Ui.params(this, Ui.WRAP, end = 10))
        line.addView(mark, Ui.params(this, dp(9), dp(9)))
        line.setOnClickListener {
            name.play()
            Motion.pop(mark)
        }
        content.addView(line, Ui.params(this, top = 22))
        content.addView(Ui.text(this, subtitle, 14f, Ui.DIM), Ui.params(this, top = 10))
    }

    private fun add(view: View, top: Int = 12) = content.addView(view, Ui.params(this, top = top))

    private fun edit(kind: Kind, plugin: String? = null) {
        startActivity(Intent(this, EditorActivity::class.java).putExtra(EditorActivity.KIND, kind.name).putExtra(EditorActivity.PLUGIN, plugin))
    }

    /** ancho útil dentro de una tarjeta, en dp */
    private fun inner() = Ui.screenWidth(this) - 32 - 32

    private fun caption(title: String, detail: String): View {
        val line = Ui.row(this)
        val texts = Ui.column(this)
        texts.addView(Ui.text(this, title, 17f, bold = true))
        texts.addView(Ui.text(this, detail, 12f, Ui.DIM), Ui.params(this, top = 2))
        line.addView(texts, Ui.params(this, 0, end = 8, weight = 1f))
        line.addView(Ui.text(this, "›", 22f, Ui.DIM))
        return line
    }

    private fun widgetCard(kind: Kind, wDp: Int, hDp: Int): View {
        val card = Ui.card(this) { edit(kind) }
        card.addView(Ui.preview(this, wDp, hDp, inner(), hDp) { Widgets.views(this, kind, Config(), it, 0) })
        card.addView(caption(kind.title, kind.description), Ui.params(this, top = 14))
        return card
    }

    // ---------- pestaña Widgets
    private fun gallery() {
        header("Punto", "Elige un widget y hazlo tuyo")
        if (!Media.hasAccess(this) || !Buds.allowed(this)) {
            val card = Ui.card(this) { go(3) }
            card.addView(caption("●  Faltan permisos", "Toca para activar música y auriculares"))
            add(card, 18)
        }
        add(widgetCard(Kind.CLOCK, 170, 150), 18)
        add(widgetCard(Kind.DATE, 340, 120))
        add(widgetCard(Kind.MUSIC, 340, 140))
        add(widgetCard(Kind.BUDS, 340, 120))
        add(widgetCard(Kind.IMAGE, 170, 170))
        val icons = Ui.card(this) { startActivity(Intent(this, IconActivity::class.java)) }
        icons.addView(caption("Iconos de apps", "Crea un acceso directo a cualquier app con su icono en puntos"))
        add(icons, 18)
    }

    // ---------- pestaña Míos
    private fun mine() {
        header("Míos", "Toca un widget para cambiar solo ese")
        var count = 0
        for (kind in Kind.values()) for (id in kind.ids(this)) {
            count++
            val size = Size.ofWidget(this, id, kind)
            val config = Store.config(this, id)
            val card = Ui.card(this) {
                startActivity(Intent(this, EditorActivity::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
            }
            card.addView(Ui.preview(this, size.wDp, size.hDp, inner(), 200) { Widgets.views(this, kind, config, it, id) })
            val name = config.plugin?.let { PluginStore.get(this, it)?.name } ?: kind.title
            card.addView(caption(name, "${size.wDp} × ${size.hDp} dp"), Ui.params(this, top = 12))
            add(card, if (count == 1) 18 else 12)
        }
        if (count == 0) {
            val card = Ui.card(this)
            card.addView(Ui.text(this, "Todavía no has añadido ningún widget.", 14f, Ui.DIM))
            card.addView(Ui.button(this, "Ver widgets", Ui.Look.PRIMARY) { go(0) }, Ui.params(this, top = 14))
            add(card, 18)
        }
    }

    // ---------- pestaña Plugins
    private fun plugins() {
        header("Plugins", "Tus diseños, con tus permisos")
        val create = Ui.card(this) { startActivity(Intent(this, CodeActivity::class.java)) }
        create.addView(caption("Crear con código", "Escribe tu widget en JavaScript y míralo al momento"))
        add(create, 18)
        val actions = Ui.row(this)
        actions.addView(Ui.button(this, "Importar archivo", Ui.Look.PRIMARY) {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
            startActivityForResult(pick, IMPORT)
        }, Ui.params(this, 0, end = 10, weight = 1f))
        actions.addView(Ui.button(this, "Plantillas") { templates() }, Ui.params(this, 0, weight = 1f))
        add(actions)
        content.addView(
            Ui.button(this, "Copiar guía para IA") { PluginSheets.copyGuide(this) }, Ui.params(this, top = 10),
        )

        val installed = PluginStore.all(this)
        if (installed.isNotEmpty()) content.addView(Ui.section(this, "Instalados"))
        for (plugin in installed) {
            add(pluginCard(plugin, null), 0)
            gap()
        }
        val examples = PluginStore.examples(this).filter { (p, _) -> installed.none { it.id == p.id } }
        if (examples.isNotEmpty()) content.addView(Ui.section(this, "Ejemplos incluidos"))
        for ((plugin, source) in examples) {
            add(pluginCard(plugin, source), 0)
            gap()
        }
    }

    private fun gap() = content.addView(View(this), Ui.params(this, height = dp(12)))

    private fun badge(value: String): TextView = Ui.text(this, value, 10f, Ui.TEXT).apply {
        typeface = android.graphics.Typeface.MONOSPACE
        background = Ui.shape(this@MainActivity, Ui.RAISED, 10, Ui.STROKE)
        setPadding(dp(10), dp(4), dp(10), dp(4))
    }

    /** [source] distinto de null: todavía no está instalado */
    private fun pluginCard(plugin: Plugin, source: String?): View {
        val card = Ui.card(this)
        card.addView(Ui.preview(this, 300, 150, inner(), 150) { Widgets.preview(this, plugin, Config(), it) })
        val title = Ui.row(this)
        title.addView(Ui.text(this, plugin.name, 17f, bold = true), Ui.params(this, 0, end = 8, weight = 1f))
        title.addView(badge(if (plugin.code == null) "JSON" else "CÓDIGO"))
        card.addView(title, Ui.params(this, top = 14))
        card.addView(Ui.text(this, "${plugin.author} · v${plugin.version}", 12f, Ui.DIM), Ui.params(this, top = 2))
        if (plugin.description.isNotEmpty()) card.addView(Ui.text(this, plugin.description, 13f, Ui.DIM), Ui.params(this, top = 6))
        if (source != null) {
            card.addView(Ui.button(this, "Instalar") {
                PluginSheets.install(this, plugin, source) { show() }
            }, Ui.params(this, top = 14))
            return card
        }
        val granted = PluginStore.granted(this, plugin)
        for (permission in plugin.permissions) {
            card.addView(Toggle.row(this, permission.title, permission.detail, permission in granted, "${plugin.id}/${permission.name}") { allowed ->
                PluginStore.grant(this, plugin, permission, allowed)
                Widgets.update(this, Kind.PLUGIN)
                content.post { show() }
            }, Ui.params(this, top = 8))
        }
        if (plugin.permissions.isEmpty()) card.addView(Ui.text(this, "No pide permisos", 12f, Ui.DIM), Ui.params(this, top = 8))
        card.addView(Ui.button(this, "Usar en un widget", Ui.Look.PRIMARY) { edit(Kind.PLUGIN, plugin.id) }, Ui.params(this, top = 14))
        val actions = Ui.row(this)
        actions.addView(Ui.button(this, "Editar código") {
            startActivity(Intent(this, CodeActivity::class.java).putExtra(CodeActivity.PLUGIN, plugin.id))
        }, Ui.params(this, 0, end = 10, weight = 1f))
        actions.addView(Ui.button(this, "Eliminar", Ui.Look.DANGER) {
            Ui.ask(this, "¿Eliminar ${plugin.name}?", "Los widgets que lo usan te pedirán elegir otro.", "Eliminar", Ui.Look.DANGER) {
                PluginStore.delete(this, plugin.id)
                Store.prefs(this).edit().remove("borrador_${plugin.id}").apply()
                Widgets.update(this, Kind.PLUGIN)
                show()
            }
        }, Ui.params(this, 0, weight = 1f))
        card.addView(actions, Ui.params(this, top = 10))
        return card
    }

    private fun templates() {
        Ui.sheet(this, "Guardar una plantilla") { body, close ->
            body.addView(Ui.text(this, "Edítala en cualquier editor y vuelve a importarla.", 13f, Ui.DIM), Ui.params(this, top = 6))
            fun option(label: String, request: Int, type: String, name: String) =
                body.addView(Ui.button(this, label) {
                    close()
                    val create = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType(type).putExtra(Intent.EXTRA_TITLE, name)
                    startActivityForResult(create, request)
                }, Ui.params(this, top = 12))
            option("Con código (.js)", TEMPLATE_JS, "application/javascript", "mi-plugin.js")
            option("Solo datos (.json)", TEMPLATE_JSON, "application/json", "mi-plugin.json")
        }
    }

    private fun importPlugin(uri: Uri) {
        try {
            val text = contentResolver.openInputStream(uri)?.use { PluginStore.read(it) }
                ?: throw PluginError("No se pudo abrir el archivo")
            PluginSheets.install(this, PluginStore.parse(text), text) { show() }
        } catch (e: Exception) {
            Ui.ask(this, "Este plugin no cumple las reglas", e.message ?: "Archivo no válido")
        }
    }

    // ---------- pestaña Ajustes
    private fun settings() {
        header("Ajustes", "Permisos y datos de la app")
        content.addView(Ui.section(this, "Permisos"))
        permission(
            "Música", "Acceso a notificaciones, para ver y controlar lo que suena. No se lee su contenido.",
            Media.hasAccess(this),
        ) { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        permission("Auriculares", "Bluetooth, para leer nombre y batería.", Buds.allowed(this)) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 1)
        }
        permission("Calendario", "Para que los plugins muestren tu próximo evento.", Agenda.allowed(this)) {
            requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), 2)
        }
        permission("Pasos", "Actividad física, para contar los pasos de hoy.", Steps.allowed(this)) {
            requestPermissions(arrayOf(Manifest.permission.ACTIVITY_RECOGNITION), 3)
        }
        val help = Ui.card(this)
        help.addView(Ui.text(this, "¿Sale bloqueado?", 15f, bold = true))
        help.addView(
            Ui.text(this, "Abre la información de la app, toca ⋮ y elige \"Permitir ajustes restringidos\".", 13f, Ui.DIM),
            Ui.params(this, top = 4),
        )
        help.addView(Ui.button(this, "Información de la app") {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        }, Ui.params(this, top = 12))
        add(help, 0)
        content.addView(Ui.section(this, "Fuentes"))
        val fonts = Ui.card(this)
        val names = Fonts.names(this)
        if (names.isEmpty()) {
            fonts.addView(Ui.text(this, "Aún no has añadido ninguna. Se añaden desde el editor de cada widget, en Forma > Fuente de los textos.", 13f, Ui.DIM))
        } else {
            names.forEachIndexed { i, name ->
                val line = Ui.row(this)
                line.addView(Ui.text(this, name, 14f).apply { typeface = Fonts.face(false, name) }, Ui.params(this, 0, weight = 1f))
                line.addView(Ui.button(this, "Quitar", Ui.Look.GHOST) {
                    Fonts.remove(this, name)
                    Widgets.updateAll(this)
                    show()
                })
                fonts.addView(line, Ui.params(this, top = if (i == 0) 0 else 6))
            }
        }
        add(fonts, 0)
        content.addView(Ui.section(this, "Animaciones"))
        val level = Motion.chosen(this)
        val card = Ui.card(this)
        card.addView(Ui.chips(this, "animaciones", Motion.Level.values().map { it.title }, level.ordinal) { i ->
            Motion.choose(this, Motion.Level.values()[i])
            shownTab = -1
            show()
        })
        card.addView(Ui.text(this, level.detail, 13f, Ui.DIM), Ui.params(this, top = 10))
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) {
            card.addView(
                Ui.text(this, "El teléfono tiene las animaciones desactivadas; la app las respeta.", 12f, Ui.RED),
                Ui.params(this, top = 8),
            )
        }
        add(card, 0)
        about()
    }

    private fun about() {
        content.addView(Ui.section(this, "Acerca de"))
        val info = packageManager.getPackageInfo(packageName, 0)
        val card = Ui.card(this).apply { gravity = Gravity.CENTER_HORIZONTAL }
        card.addView(Ui.dotText(this, "Punto", 5f), Ui.params(this, Ui.WRAP, top = 8))
        card.addView(Ui.text(this, "Widgets de matriz de puntos", 15f, bold = true), Ui.params(this, Ui.WRAP, top = 14))
        card.addView(
            Ui.text(
                this,
                "Hora, fecha, música, auriculares y tus propios diseños en la pantalla de inicio. " +
                    "Ligera, en tiempo real, sin anuncios y sin conexión a Internet.",
                13f, Ui.DIM,
            ).apply { gravity = Gravity.CENTER },
            Ui.params(this, top = 6),
        )
        val facts = Ui.row(this).apply { gravity = Gravity.CENTER }
        listOf("v${info.versionName}", "Android 12+", "Kotlin").forEach {
            facts.addView(badge(it), Ui.params(this, Ui.WRAP, end = 6))
        }
        card.addView(facts, Ui.params(this, top = 14))
        add(card, 0)

        content.addView(Ui.section(this, "Creado por"))
        add(author("Syllkom"), 0)
        add(author("Orwyth"), 10)
    }

    private fun author(user: String): View {
        val card = Ui.card(this) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$user")))
            } catch (e: Exception) {
                Toast.makeText(this, "github.com/$user", Toast.LENGTH_LONG).show()
            }
        }
        val line = Ui.row(this)
        // la foto de GitHub viene dentro de la app; si falta, se dibuja la inicial en puntos
        val photo = try {
            assets.open("avatars/${user.lowercase()}.png").use { android.graphics.BitmapFactory.decodeStream(it) }
        } catch (e: Exception) {
            null
        }
        val initial: View = if (photo != null) {
            android.widget.ImageView(this).apply {
                setImageBitmap(photo)
                scaleType = android.widget.ImageView.ScaleType.CENTER_CROP
                background = Ui.oval(Ui.RAISED)
                clipToOutline = true
                contentDescription = "Foto de perfil de $user"
            }
        } else {
            Ui.dotText(this, user.take(1), 3.4f).apply { background = Ui.oval(Ui.RAISED) }
        }
        line.addView(initial, Ui.params(this, dp(48), dp(48), end = 14))
        val texts = Ui.column(this)
        texts.addView(Ui.text(this, user, 16f, bold = true))
        texts.addView(Ui.text(this, "github.com/$user", 12f, Ui.DIM))
        line.addView(texts, Ui.params(this, 0, weight = 1f))
        line.addView(Ui.text(this, "↗", 18f, Ui.DIM))
        card.addView(line)
        return card
    }

    private fun permission(title: String, detail: String, ready: Boolean, ask: () -> Unit) {
        val card = Ui.card(this)
        val line = Ui.row(this)
        line.addView(Ui.text(this, title, 16f, bold = true), Ui.params(this, 0, weight = 1f))
        line.addView(badge(if (ready) "ACTIVO" else "FALTA").apply { if (!ready) setTextColor(0xFFFF6B70.toInt()) })
        card.addView(line)
        card.addView(Ui.text(this, detail, 13f, Ui.DIM), Ui.params(this, top = 4))
        if (!ready) card.addView(Ui.button(this, "Activar", Ui.Look.PRIMARY) { ask() }, Ui.params(this, top = 12))
        add(card, 0)
        gap()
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
        val template = when (requestCode) {
            TEMPLATE_JS -> "plantilla.js"
            TEMPLATE_JSON -> "plugins/bateria-anillo.json"
            else -> return
        }
        val saved = try {
            contentResolver.openOutputStream(uri)?.use { out -> assets.open(template).use { it.copyTo(out) } } != null
        } catch (e: Exception) {
            false
        }
        val message = if (saved) "Plantilla guardada. Cambia su identificador y nombre." else "No se pudo guardar"
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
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
                all = manager.setWidgetPreview(
                    kind.component(this), AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN, views,
                ) && all
            }
            if (all) Store.prefs(this).edit().putLong("previews", version).apply()
        } catch (e: Exception) {
            android.util.Log.w("Punto", "vistas del selector", e)
        }
    }

    companion object {
        const val TAB = "tab"
        private const val IMPORT = 10
        private const val TEMPLATE_JSON = 11
        private const val TEMPLATE_JS = 12
    }
}
