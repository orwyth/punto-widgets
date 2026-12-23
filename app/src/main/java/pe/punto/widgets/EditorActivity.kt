package pe.punto.widgets

import android.app.Activity
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Canvas
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.text.Normalizer
import kotlin.random.Random

/** Personaliza un widget (nuevo o ya colocado) viendo cómo quedará. */
class EditorActivity : Activity() {
    private class Shape(val label: String, val w: Int, val h: Int)

    private enum class Tab(val title: String) {
        CONTENT("Contenido"), THEMES("Temas"), COLORS("Colores"), BORDER("Borde"), FORM("Forma")
    }

    private var id = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var kind: Kind
    private var config = Config()
    private var shape = 0
    private var tab = Tab.THEMES
    private lateinit var shapes: List<Shape>
    private lateinit var stage: Stage
    private lateinit var sizes: LinearLayout
    private lateinit var tabs: LinearLayout
    private lateinit var options: LinearLayout
    private lateinit var scroll: ScrollView
    private var drawing = false
    private var shownTab: Tab? = null
    private var shownLook = ""

    private val existing get() = id != AppWidgetManager.INVALID_APPWIDGET_ID

    private fun dp(v: Int) = Ui.dp(this, v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val found = if (existing) Kind.of(this, id) else Kind.values().firstOrNull { it.name == intent.getStringExtra(KIND) }
        if (found == null) {
            finish()
            return
        }
        kind = found
        Motion.screen(this)
        if (existing) setResult(RESULT_CANCELED, result())
        config = when {
            savedInstanceState != null -> Config.fromJson(savedInstanceState.getString(CONFIG))
            existing -> Store.config(this, id)
            else -> Config(plugin = intent.getStringExtra(PLUGIN))
        }
        if (kind == Kind.PLUGIN && config.plugin == null) {
            config = config.copy(plugin = PluginStore.all(this).firstOrNull()?.id)
        }
        shapes = listOfNotNull(
            if (existing) Size.ofWidget(this, id, kind).let { Shape("Actual", it.wDp, it.hDp) } else null,
            if (!existing) Shape("Inicial", kind.w, kind.h) else null,
            Shape("2×1", 170, 80), Shape("2×2", 170, 170), Shape("4×1", 340, 80), Shape("4×2", 340, 170),
        )
        shape = savedInstanceState?.getInt(SHAPE) ?: 0
        val first = if (kind == Kind.PLUGIN || kind == Kind.IMAGE) Tab.CONTENT else Tab.THEMES
        tab = savedInstanceState?.getString(SECTION)?.let { name -> Tab.values().firstOrNull { it.name == name } } ?: first

        val root = Ui.column(this)
        root.addView(Ui.topBar(this, kind.title, "Restablecer") {
            Ui.ask(this, "¿Restablecer apariencia?", "Colores, borde y forma vuelven a como vienen de fábrica.", "Restablecer") {
                change(config.restyled())
            }
        })

        stage = Stage(this).apply {
            contentDescription = "Vista previa. Toca para cambiar el fondo de prueba"
            setOnClickListener { look++ }
        }
        val tall = resources.configuration.screenHeightDp >= 700
        root.addView(stage, Ui.params(this, height = dp(if (tall) 204 else 156)).apply { setMargins(dp(16), 0, dp(16), 0) })
        sizes = Ui.column(this).apply { setPadding(dp(16), dp(10), dp(16), 0) }
        root.addView(sizes)
        tabs = Ui.column(this).apply { setPadding(dp(16), dp(10), dp(16), 0) }
        root.addView(tabs)

        options = Ui.column(this).apply { setPadding(dp(16), 0, dp(16), dp(20)) }
        scroll = ScrollView(this).apply { addView(options) }
        root.addView(scroll, Ui.params(this, height = 0, weight = 1f))
        root.addView(
            Ui.button(this, if (existing) "Guardar cambios" else "Añadir a inicio", Ui.Look.PRIMARY) {
                if (existing) save() else pin()
            },
            Ui.params(this).apply { setMargins(dp(16), dp(8), dp(16), dp(12)) },
        )
        Ui.fitSystem(this, root) { keyboard ->
            val visibility = if (keyboard) View.GONE else View.VISIBLE
            sizes.visibility = visibility
        }
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        if (::options.isInitialized) {
            if (kind == Kind.PLUGIN && config.plugin?.let { PluginStore.get(this, it) } == null) {
                config = config.copy(plugin = PluginStore.all(this).firstOrNull()?.id)
            }
            Media.start(this)
            build()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(CONFIG, config.toJson())
        outState.putInt(SHAPE, shape)
        outState.putString(SECTION, tab.name)
    }

    override fun finish() {
        super.finish()
        Motion.leave(this)
    }

    override fun onDestroy() {
        Motion.forget(this)
        super.onDestroy()
    }

    private fun result() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)

    private fun change(new: Config) {
        config = new
        build()
    }

    /** cambio continuo (deslizadores, selector): solo se redibuja la vista previa, una vez por cuadro */
    private fun live(new: Config) {
        config = new
        if (drawing) return
        drawing = true
        stage.postOnAnimation {
            drawing = false
            drawPreview()
        }
    }

    private fun drawPreview(fade: Boolean = false) {
        val s = shapes[shape.coerceIn(0, shapes.lastIndex)]
        val old = if (fade && Motion.on(this)) stage.pieces() else emptyList()
        if (old.isEmpty()) stage.removeAllViews()
        val maxH = resources.configuration.screenHeightDp.let { if (it >= 700) 180 else 134 }
        val view = Ui.preview(this, s.w, s.h, Ui.screenWidth(this) - 56, maxH) { Widgets.views(this, kind, config, it, 0) }
        stage.addView(view, FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP, Gravity.CENTER))
        // la vista nueva aparece sobre la anterior, que se desvanece y se quita
        if (old.isNotEmpty()) {
            view.alpha = 0f
            view.animate().alpha(1f).setDuration(240).setInterpolator(Motion.EASE)
            old.forEach { gone ->
                gone.animate().alpha(0f).setStartDelay(80).setDuration(200).withEndAction { stage.removeView(gone) }
            }
        }
    }

    private fun plugin(): Plugin? = config.plugin?.let { PluginStore.get(this, it) }

    /** el widget usa un plugin que trae su propio fondo */
    private fun hasOwnBackground() = kind == Kind.PLUGIN && plugin()?.ownBackground == true

    private fun available(): List<Tab> = Tab.values().filter {
        it != Tab.CONTENT || kind == Kind.CLOCK || kind == Kind.DATE || kind == Kind.PLUGIN || kind == Kind.IMAGE
    }

    private fun build() {
        val look = config.toJson() + shape
        if (look != shownLook) {
            drawPreview(fade = shownLook.isNotEmpty())
            shownLook = look
        }
        sizes.removeAllViews()
        sizes.addView(Ui.chips(this, "tamanos", shapes.map { it.label }, shape) { shape = it; build() })
        val list = available()
        if (tab !in list) tab = list.first()
        tabs.removeAllViews()
        val bar = Ui.strip(this, "pestanas", list.map { item ->
            val chosen = item == tab
            Ui.text(this, item.title, 14f, if (chosen) Ui.TEXT else Ui.DIM, chosen).apply {
                gravity = Gravity.CENTER
                minHeight = dp(44)
                setPadding(dp(12), 0, dp(12), 0)
                // punto rojo bajo la pestaña elegida
                if (chosen) {
                    val dot = Ui.oval(Ui.RED).apply { setSize(dp(6), dp(6)) }
                    setCompoundDrawablesWithIntrinsicBounds(null, null, null, dot)
                    setPadding(dp(12), dp(6), dp(12), 0)
                }
                isSelected = chosen
                if (chosen && Motion.previous(this@EditorActivity, "tab", item) != null) Motion.pop(this)
                setOnClickListener {
                    tab = item
                    build()
                    scroll.scrollTo(0, 0)
                }
            }
        }, 2)
        tabs.addView(bar)
        options.removeAllViews()
        when (tab) {
            Tab.CONTENT -> content()
            Tab.THEMES -> themes()
            Tab.COLORS -> colors()
            Tab.BORDER -> border()
            Tab.FORM -> form()
        }
        if (shownTab != tab) {
            if (shownTab != null) {
                val direction = if (tab.ordinal > shownTab!!.ordinal) 1 else -1
                Motion.enter(options.pieces(), dx = 28 * direction)
            } else {
                Motion.enter(options.pieces())
            }
            options.pieces().filterIsInstance<LinearLayout>().forEach { fillSliders(it) }
            shownTab = tab
        }
    }

    private fun fillSliders(group: ViewGroup) {
        for (child in group.pieces()) {
            if (child is DotSlider) child.fillIn() else if (child is ViewGroup) fillSliders(child)
        }
    }

    // ---------- piezas
    private fun add(view: View, top: Int = 0) = options.addView(view, Ui.params(this, top = top))

    private fun section(title: String) = add(Ui.section(this, title))

    private fun note(value: String) = add(Ui.text(this, value, 12f, Ui.DIM), 8)

    private fun chips(key: String, labels: List<String>, selected: Int, onPick: (Int) -> Unit) =
        add(Ui.chips(this, key, labels, selected, onPick))

    private fun toggle(title: String, detail: String, value: Boolean, set: (Boolean) -> Config) =
        add(Toggle.row(this, title, detail, value) { change(set(it)) }, 6)

    private fun slider(title: String, low: Int, high: Int, value: Int, unit: String, set: (Int) -> Config) {
        val line = Ui.row(this)
        line.addView(Ui.text(this, title, 14f), Ui.params(this, 0, weight = 1f))
        val number = Ui.text(this, "$value$unit", 13f, Ui.DIM).apply { typeface = android.graphics.Typeface.MONOSPACE }
        line.addView(number, Ui.params(this, Ui.WRAP))
        add(line, 14)
        add(DotSlider(this, low, high, value) {
            number.text = "$it$unit"
            live(set(it))
        }.apply { contentDescription = title })
    }

    /**
     * Fila para elegir un color: opción [none] (automático o ninguno), selector libre y colores sugeridos.
     */
    private fun colorRow(
        key: String, title: String, value: Int?, presets: Collection<Int>, none: String? = null,
        set: (Config, Int?) -> Config,
    ) {
        add(Ui.text(this, title, 14f), 14)
        val views = ArrayList<View>()
        if (none != null) {
            views.add(Ui.button(this, none, if (value == null) Ui.Look.PRIMARY else Ui.Look.SECONDARY) {
                change(set(config, null))
            }.apply {
                textSize = 12f
                minHeight = dp(40)
            })
        }
        views.add(Swatch(this, null, false).apply {
            contentDescription = "$title: elegir cualquier color"
            setOnClickListener {
                val base = config
                ColorPicker.show(this@EditorActivity, title, value, none, { live(set(base, it)) }) { accepted ->
                    if (!accepted) config = base
                    build()
                }
            }
        })
        val colors = if (value != null && value !in presets) listOf(value) + presets else presets.toList()
        for (c in colors) views.add(Swatch(this, c, c == value).apply {
            contentDescription = ColorMath.hex(c)
            setOnClickListener { change(set(config, c)) }
        })
        add(Ui.strip(this, key, views, 6), 8)
    }

    // ---------- Temas
    private fun themes() {
        add(Ui.button(this, "🌈  Combinar al azar") {
            change(Theme.random(Random.Default).apply(config))
            stage.pulse()
        }, 14)
        note("Cada toque crea una combinación nueva. Luego puedes ajustar cada color.")
        if (hasOwnBackground() && config.pluginBackground) {
            note("Este plugin trae su propio fondo: al aplicar un tema se cambia por el del tema.")
        }
        val width = (Ui.screenWidth(this) - 32 - 12) / 2
        Theme.ALL.chunked(2).forEach { pair ->
            val line = Ui.row(this)
            pair.forEachIndexed { i, theme -> line.addView(themeCard(theme, width), Ui.params(this, 0, end = if (i == 0) 12 else 0, weight = 1f)) }
            if (pair.size == 1) line.addView(View(this), Ui.params(this, 0, 1, weight = 1f))
            add(line, 12)
        }
    }

    private fun themeCard(theme: Theme, widthDp: Int): View {
        val size = Size.of(this, widthDp, 76)
        val style = theme.apply(Config()).style(this)
        val bmp = Faces.background(size.w, size.h, style, size.d)
        val c = Canvas(bmp)
        Faces.label(c, theme.name, 16 * size.d, size.h - 16 * size.d, 14 * size.d, style.fg, size.w * 0.8f, bold = true)
        c.drawCircle(size.w - 20 * size.d, 20 * size.d, 6 * size.d, Faces.paint(style.accent))
        Faces.dots(c, "12", 16 * size.d, 14 * size.d, 3 * size.d, style)
        return ImageView(this).apply {
            setImageBitmap(bmp)
            scaleType = ImageView.ScaleType.FIT_XY
            contentDescription = "Tema ${theme.name}"
            minimumHeight = dp(76)
            setOnClickListener {
                change(theme.apply(config))
                stage.pulse()
            }
        }
    }

    // ---------- Colores
    private fun colors() {
        section("Fondo")
        if (hasOwnBackground()) {
            toggle("Fondo del plugin", "El fondo y el borde que diseñó su autor", config.pluginBackground) {
                config.copy(pluginBackground = it)
            }
            if (config.pluginBackground) {
                slider("Opacidad del fondo", 0, 100, config.opacity, "%") { config.copy(opacity = it) }
                note("Apágalo para usar tus propios colores, foto y borde.")
                textColors()
                return
            }
        }
        if (config.photo != null) note("Hay una foto puesta: elegir un color la quita.")
        colorRow("fondo", "Color principal", if (config.photo == null) config.background else null, Palette.BACKGROUNDS.values) { c, v ->
            if (v == null) c else c.copy(background = v, photo = null)
        }
        colorRow("fondo2", "Segundo color (degradado)", config.background2, Palette.ACCENTS.values, "Ninguno") { c, v ->
            c.copy(background2 = v, background3 = if (v == null) null else c.background3, photo = if (v == null) c.photo else null)
        }
        if (config.background2 != null) {
            colorRow("fondo3", "Tercer color", config.background3, Palette.ACCENTS.values, "Ninguno") { c, v -> c.copy(background3 = v) }
            add(Ui.text(this, "Dirección del degradado", 14f), 14)
            chips("direccion", listOf("Vertical", "Horizontal", "Diagonal"), config.direction) { change(config.copy(direction = it)) }
        }
        slider("Opacidad del fondo", 0, 100, config.opacity, "%") { config.copy(opacity = it) }
        val photo = Ui.row(this)
        photo.addView(Ui.button(this, if (config.photo == null) "Usar una foto" else "Cambiar foto") {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*")
            startActivityForResult(pick, PHOTO)
        }, Ui.params(this, 0, end = if (config.photo == null) 0 else 10, weight = 1f))
        if (config.photo != null) {
            photo.addView(Ui.button(this, "Quitar foto") { change(config.copy(photo = null)) }, Ui.params(this, 0, weight = 1f))
        }
        add(photo, 12)
        textColors()
    }

    private fun textColors() {
        section("Texto y detalles")
        colorRow("texto", "Texto y puntos", config.textColor, Palette.TEXTS.values, "Auto") { c, v -> c.copy(textColor = v) }
        colorRow("acento", "Acento", config.accent, Palette.ACCENTS.values) { c, v -> if (v == null) c else c.copy(accent = v) }
    }

    // ---------- Borde
    private fun border() {
        section("Borde del widget")
        if (hasOwnBackground() && config.pluginBackground) {
            note("Este plugin pone su propio borde. Para usar el tuyo, apaga «Fondo del plugin» en Colores.")
        } else frame()
        corners()
    }

    private fun frame() {
        slider("Grosor", 0, 10, config.borderWidth, " dp") { config.copy(borderWidth = it) }
        slider("Opacidad del borde", 0, 100, config.borderOpacity, "%") { config.copy(borderOpacity = it) }
        colorRow("borde", "Color", config.borderColor, Palette.ACCENTS.values, "Auto") { c, v ->
            // un color elegido se ve de inmediato aunque el borde estuviera casi invisible
            c.copy(borderColor = v, borderOpacity = if (v != null && c.borderOpacity < 40) 100 else c.borderOpacity,
                borderWidth = c.borderWidth.coerceAtLeast(1))
        }
        colorRow("borde2", "Segundo color (degradado)", config.borderColor2, Palette.ACCENTS.values, "Ninguno") { c, v ->
            c.copy(borderColor2 = v, borderOpacity = if (v != null && c.borderOpacity < 40) 100 else c.borderOpacity,
                borderWidth = c.borderWidth.coerceAtLeast(1))
        }
    }

    private fun corners() {
        section("Esquinas")
        toggle("Redondeo automático", "Se ajusta al tamaño del widget", config.radius < 0) {
            config.copy(radius = if (it) -1 else 24)
        }
        if (config.radius >= 0) slider("Redondeo", 0, 80, config.radius, " dp") { config.copy(radius = it) }
        note("Algunos lanzadores recortan además las esquinas de todos los widgets.")
    }

    // ---------- Forma
    private fun form() {
        val plugin = plugin()
        val layouts = when (kind) {
            Kind.CLOCK -> listOf("Apilado", "En línea")
            Kind.DATE -> listOf("Tira", "Calendario", "Cuadrado")
            Kind.BUDS -> listOf("Horizontal", "Vertical", "Número", "Dibujo")
            Kind.MUSIC -> listOf("Fila", "Completa", "Alta")
            Kind.IMAGE -> emptyList()
            Kind.PLUGIN -> plugin?.layouts?.takeIf { it.size > 1 || plugin.code != null }.orEmpty()
        }
        if (layouts.isNotEmpty()) {
            section("Distribución")
            val labels = listOf("Automática") + layouts
            chips("distribucion", labels, config.layout.coerceIn(0, labels.lastIndex)) { change(config.copy(layout = it)) }
            note("Automática se adapta al tamaño. Cualquier otra se mantiene aunque cambies el tamaño.")
        }
        slider("Margen interior", 40, 200, config.margin, "%") { config.copy(margin = it) }

        val earbuds = kind == Kind.BUDS || (kind == Kind.PLUGIN && plugin?.permissions?.contains(Permission.EARBUDS) == true)
        if (earbuds || kind == Kind.MUSIC) {
            section(if (earbuds) "Auriculares" else "Carátula")
            if (kind == Kind.MUSIC) toggle("Mostrar carátula", "Imagen del álbum", config.cover) { config.copy(cover = it) }
            if (kind != Kind.MUSIC || config.cover) {
                toggle(
                    "Contenedor", if (earbuds) "Placa detrás del dibujo" else "Fondo cuando no hay imagen", config.plate,
                ) { config.copy(plate = it) }
                if (config.plate) {
                    colorRow("placa", "Color del contenedor", config.plateColor, Palette.BACKGROUNDS.values, "Auto") { c, v ->
                        c.copy(plateColor = v)
                    }
                }
            }
            if (earbuds) {
                add(Ui.text(this, "Dibujo", 14f), 14)
                chips("dibujo", EarbudArt.NAMES, config.icon) { change(config.copy(icon = it)) }
            }
        }

        if (kind != Kind.IMAGE) fonts()
        if (kind != Kind.PLUGIN && kind != Kind.IMAGE) {
            section("Detalles")
            if (kind != Kind.DATE) {
                val detail = when (kind) {
                    Kind.CLOCK -> "Ciudad, nombre o AM/PM"
                    Kind.MUSIC -> "Nombre del artista"
                    else -> "Nombre y detalle de batería"
                }
                toggle("Textos secundarios", detail, config.labels) { config.copy(labels = it) }
            }
            if (kind == Kind.CLOCK || kind == Kind.DATE) {
                toggle("Punto de acento", if (kind == Kind.DATE) "En la distribución cuadrada" else "En la esquina", config.dot) {
                    config.copy(dot = it)
                }
            }
        }
    }

    // ---------- Contenido
    /** fuente de los textos normales; los puntos siempre usan la matriz */
    private fun fonts() {
        section("Fuente de los textos")
        val names = Fonts.names(this)
        val labels = listOf("Predeterminada") + names
        val at = names.indexOf(config.font).let { if (it < 0) 0 else it + 1 }
        add(Ui.chips(this, "fuente", labels, at) { i -> change(config.copy(font = if (i == 0) null else names[i - 1])) }, 6)
        add(Ui.button(this, "Añadir fuente (.ttf, .otf)") {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("font/ttf", "font/otf", "font/sfnt", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream"))
            startActivityForResult(pick, FONT)
        }, 10)
        note("Solo cambia los textos normales; los números y letras de puntos mantienen su matriz. Usa fuentes tuyas o con licencia libre.")
    }

    private fun picture() {
        section("Foto")
        val photo = Ui.row(this)
        photo.addView(Ui.button(this, if (config.image == null) "Elegir foto" else "Cambiar foto", Ui.Look.PRIMARY) {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*")
            startActivityForResult(pick, IMAGE)
        }, Ui.params(this, 0, end = if (config.image == null) 0 else 10, weight = 1f))
        if (config.image != null) {
            photo.addView(Ui.button(this, "Quitar") { change(config.copy(image = null)) }, Ui.params(this, 0, weight = 1f))
        }
        add(photo, 6)
        if (config.image != null) {
            section("Editar foto")
            val tools = Ui.row(this)
            tools.addView(Ui.button(this, "Girar ↻") { change(config.copy(rotation = (config.rotation + 1) % 4)) },
                Ui.params(this, 0, end = 8, weight = 1f))
            tools.addView(Ui.button(this, "Voltear ↔") { change(config.copy(flipH = !config.flipH)) },
                Ui.params(this, 0, end = 8, weight = 1f))
            tools.addView(Ui.button(this, "Voltear ↕") { change(config.copy(flipV = !config.flipV)) },
                Ui.params(this, 0, weight = 1f))
            add(tools, 6)
            add(Ui.text(this, "Recortar", 14f), 14)
            slider("Izquierda", 0, 45, config.cropL, "%") { config.copy(cropL = it) }
            slider("Derecha", 0, 45, config.cropR, "%") { config.copy(cropR = it) }
            slider("Arriba", 0, 45, config.cropT, "%") { config.copy(cropT = it) }
            slider("Abajo", 0, 45, config.cropB, "%") { config.copy(cropB = it) }
            if (config.cropL + config.cropR + config.cropT + config.cropB + config.rotation % 4 > 0 || config.flipH || config.flipV) {
                add(Ui.button(this, "Deshacer cambios de la foto") {
                    change(config.copy(rotation = 0, flipH = false, flipV = false, cropL = 0, cropR = 0, cropT = 0, cropB = 0))
                }, 12)
            }
        }
        section("Estilo")
        chips("imagen", listOf("En puntos", "Normal"), config.imageMode) { change(config.copy(imageMode = it)) }
        if (config.imageMode == 0) {
            slider("Detalle", 12, 90, config.detail, " puntos") { config.copy(detail = it) }
            toggle("Colores de la foto", "Cada punto toma el color original", config.original) { config.copy(original = it) }
            toggle("Invertir", "Claro por oscuro", config.invert) { config.copy(invert = it) }
        }
        toggle("Llenar el widget", "Recorta la foto; apagado, se ve entera", config.fill) { config.copy(fill = it) }
        section("Bordes y transparencia")
        slider("Esquinas de la imagen", 0, 100, config.imageRound, "%") { config.copy(imageRound = it) }
        slider("Opacidad de la imagen", 10, 100, config.imageOpacity, "%") { config.copy(imageOpacity = it) }
        note("La opacidad del fondo se cambia en Colores y no afecta a la imagen.")
        note("La foto se guarda dentro de la app y se borra sola si ningún widget la usa.")
    }

    private fun content() {
        if (kind == Kind.IMAGE) {
            picture()
            return
        }
        if (kind == Kind.PLUGIN) {
            section("Plugin")
            val all = PluginStore.all(this)
            if (all.isEmpty()) note("Todavía no hay plugins instalados.")
            else chips("plugins", all.map { it.name }, all.indexOfFirst { it.id == config.plugin }) {
                change(config.copy(plugin = all[it].id, layout = 0, pluginBackground = true))
            }
            plugin()?.let { if (it.description.isNotEmpty()) note(it.description) }
            add(Ui.button(this, "Instalar o crear plugins") {
                startActivity(Intent(this, MainActivity::class.java).putExtra(MainActivity.TAB, 2))
            }, 14)
        }
        section("Zona horaria")
        val zone = config.zone?.let { z ->
            val name = Time.MORE.firstOrNull { it.first == config.caption && it.second == z }?.first ?: Time.city(z)
            "$name · ${Time.offset(z)}"
        } ?: "Hora del teléfono"
        add(Ui.button(this, "$zone  ›") { pickZone() })
        if (kind != Kind.DATE) {
            section("Formato")
            val values = listOf(0, 24, 12)
            chips("formato", listOf("Automático", "24 h", "12 h"), values.indexOf(config.hours)) {
                change(config.copy(hours = values[it]))
            }
        }
        if (kind != Kind.PLUGIN) {
            section("Nombre (opcional)")
            add(field("Por ejemplo: Mamá", config.caption, 18) { live(config.copy(caption = it)) })
        }
    }

    private fun field(hintText: String, value: String, max: Int, onText: (String) -> Unit): TextView =
        EditText(this).apply {
            hint = hintText
            setText(value)
            textSize = 15f
            setTextColor(Ui.TEXT)
            setHintTextColor(Ui.DIM)
            setSingleLine()
            background = Ui.shape(this@EditorActivity, Ui.RAISED, 18, Ui.STROKE)
            minHeight = dp(50)
            setPadding(dp(18), 0, dp(18), 0)
            filters = arrayOf(InputFilter.LengthFilter(max))
            addTextChangedListener(watcher(onText))
        }

    private fun watcher(onText: (String) -> Unit) = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) = onText(s?.toString().orEmpty())
    }

    /** minúsculas y sin tildes, para buscar */
    private fun plain(text: String) = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    private fun pickZone() {
        val all: List<Time.Place?> = listOf<Time.Place?>(null) + Time.places()
        fun label(p: Time.Place?) = p?.label ?: "Hora del teléfono"
        var shown = all
        Ui.sheet(this, "Zona horaria") { body, close ->
            val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, shown.map { label(it) }.toMutableList()) {
                override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup) =
                    (super.getView(position, convertView, parent) as TextView).apply {
                        setTextColor(Ui.TEXT)
                        textSize = 15f
                    }
            }
            val list = ListView(this).apply {
                this.adapter = adapter
                divider = null
            }
            val search = field("Buscar ciudad", "", 40) { query ->
                val q = plain(query.trim())
                shown = all.filter { q in plain(label(it)) || q in plain(it?.zone.orEmpty().replace('_', ' ')) }
                adapter.clear()
                adapter.addAll(shown.map { label(it) })
            }
            body.addView(search, Ui.params(this, top = 14))
            body.addView(list, Ui.params(this, height = dp(340), top = 8, weight = 1f))
            list.setOnItemClickListener { _, _, position, _ ->
                close()
                val place = shown[position]
                // el nombre bajo la hora sigue a la ciudad, salvo que la persona haya escrito el suyo
                val own = config.caption.isNotBlank() && all.none { it?.name == config.caption }
                change(config.copy(zone = place?.zone, caption = if (own) config.caption else place?.name.orEmpty()))
            }
        }
    }

    // ---------- guardar
    private fun ready(): Boolean {
        if (kind == Kind.PLUGIN && config.plugin == null) {
            Toast.makeText(this, "Primero instala un plugin", Toast.LENGTH_SHORT).show()
            return false
        }
        return true
    }

    private fun save() {
        if (!ready()) return
        Store.save(this, id, config)
        Media.start(this)
        Widgets.update(this, kind, id)
        Ticker.arm(this)
        setResult(RESULT_OK, result())
        finish()
    }

    /** abre el diálogo del sistema mostrando el widget tal como quedará */
    private fun pin() {
        if (!ready()) return
        val manager = AppWidgetManager.getInstance(this)
        val preview = Widgets.views(this, kind, config, Size.of(this, kind.w, kind.h), 0)
        val extras = Bundle().apply { putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, preview) }
        // mutable: el sistema añade el identificador del nuevo widget
        val done = PendingIntent.getBroadcast(
            this, System.currentTimeMillis().toInt(),
            Intent(this, PinReceiver::class.java).putExtra(PinReceiver.CONFIG, config.toJson()),
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        if (!manager.isRequestPinAppWidgetSupported || !manager.requestPinAppWidget(kind.component(this), extras, done)) {
            Toast.makeText(this, "Mantén pulsado el inicio > Widgets > Punto", Toast.LENGTH_LONG).show()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data
        if (requestCode == FONT && resultCode == RESULT_OK && uri != null) {
            val saved = Fonts.import(this, uri)
            if (saved == null) Toast.makeText(this, "Ese archivo no es una fuente válida", Toast.LENGTH_SHORT).show()
            else change(config.copy(font = saved))
            return
        }
        if (requestCode == IMAGE && resultCode == RESULT_OK && uri != null) {
            val saved = Photos.import(this, uri)
            if (saved == null) Toast.makeText(this, "No se pudo abrir la foto", Toast.LENGTH_SHORT).show()
            else change(config.copy(image = saved))
            return
        }
        if (requestCode != PHOTO || resultCode != RESULT_OK || uri == null) return
        val name = Photos.import(this, uri)
        if (name == null) Toast.makeText(this, "No se pudo abrir la foto", Toast.LENGTH_SHORT).show()
        else change(config.copy(photo = name))
    }

    companion object {
        const val KIND = "kind"
        const val PLUGIN = "plugin"
        private const val CONFIG = "config"
        private const val SHAPE = "shape"
        private const val SECTION = "section"
        private const val PHOTO = 20
        private const val IMAGE = 21
        private const val FONT = 22
    }
}
