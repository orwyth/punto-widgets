package pe.punto.widgets

import android.app.Activity
import android.app.AlertDialog
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.view.Gravity
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Toast
import java.text.Normalizer

/** Personaliza un widget (nuevo o ya colocado) viendo cómo quedará. */
class EditorActivity : Activity() {
    private class Shape(val label: String, val w: Int, val h: Int)

    private var id = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var kind: Kind
    private var config = Config()
    private var shape = 0
    private lateinit var shapes: List<Shape>
    private lateinit var stage: FrameLayout
    private lateinit var sizes: LinearLayout
    private lateinit var options: LinearLayout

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

        val root = Ui.column(this)
        val bar = Ui.row(this).apply { setPadding(dp(16), dp(10), dp(16), dp(10)) }
        bar.addView(Ui.pill(this, "‹") { finish() }.apply { contentDescription = "Volver" }, Ui.params(this, dp(46), end = 14))
        bar.addView(Ui.text(this, kind.title, 22f, bold = true))
        root.addView(bar)

        stage = FrameLayout(this).apply {
            // fondo de color para apreciar la transparencia
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(0xFF233047.toInt(), 0xFF4A3150.toInt(), 0xFF1D3A3A.toInt()),
            ).apply { cornerRadius = dp(28).toFloat() }
        }
        root.addView(stage, Ui.params(this, height = dp(206)).apply { setMargins(dp(16), 0, dp(16), 0) })
        sizes = Ui.column(this).apply { setPadding(dp(16), dp(10), dp(16), 0) }
        root.addView(sizes)

        options = Ui.column(this).apply { setPadding(dp(16), 0, dp(16), dp(20)) }
        root.addView(ScrollView(this).apply { addView(options) }, Ui.params(this, height = 0, weight = 1f))
        root.addView(
            Ui.pill(this, if (existing) "Guardar" else "Añadir a inicio", true) { if (existing) save() else pin() },
            Ui.params(this).apply { setMargins(dp(16), dp(8), dp(16), dp(10)) },
        )
        Ui.fitSystem(this, root)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        if (::options.isInitialized) {
            if (kind == Kind.PLUGIN && config.plugin == null) config = config.copy(plugin = PluginStore.all(this).firstOrNull()?.id)
            Media.start(this)
            build()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(CONFIG, config.toJson())
        outState.putInt(SHAPE, shape)
    }

    private fun result() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)

    private fun change(new: Config) {
        config = new
        build()
    }

    private fun drawPreview() {
        val s = shapes[shape.coerceIn(0, shapes.lastIndex)]
        stage.removeAllViews()
        val view = Ui.preview(this, s.w, s.h, Ui.screenWidth(this) - 56, 186) { Widgets.views(this, kind, config, it, 0) }
        stage.addView(view, FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP, Gravity.CENTER))
    }

    private fun section(title: String) = options.addView(Ui.section(this, title))

    private fun build() {
        drawPreview()
        sizes.removeAllViews()
        sizes.addView(Ui.chips(this, shapes.map { it.label }, shape) { shape = it; build() })
        options.removeAllViews()
        options.addView(
            Ui.text(this, "Vista previa (puede usar datos de ejemplo). Cambia el tamaño en el inicio manteniendo pulsado el widget.", 12f, Ui.DIM),
            Ui.params(this, top = 8),
        )
        val plugin = config.plugin?.let { PluginStore.get(this, it) }

        if (kind == Kind.PLUGIN) {
            section("Plugin")
            val all = PluginStore.all(this)
            if (all.isEmpty()) {
                options.addView(Ui.pill(this, "Instalar un plugin") {
                    startActivity(Intent(this, MainActivity::class.java).putExtra(MainActivity.TAB, 2))
                })
            } else {
                options.addView(Ui.chips(this, all.map { it.name }, all.indexOfFirst { it.id == config.plugin }) {
                    change(config.copy(plugin = all[it].id))
                })
            }
        }

        section("Fondo")
        options.addView(Ui.swatches(this, Palette.BACKGROUNDS, if (config.photo == null) config.background else null) {
            change(config.copy(background = it, photo = null))
        })
        val photo = Ui.row(this)
        photo.addView(Ui.pill(this, if (config.photo == null) "Usar una foto" else "Cambiar foto") {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*")
            startActivityForResult(pick, PHOTO)
        }, Ui.params(this, Ui.WRAP, end = 8))
        if (config.photo != null) photo.addView(Ui.pill(this, "Quitar foto") { change(config.copy(photo = null)) })
        options.addView(photo, Ui.params(this, top = 12))

        val opacity = Ui.section(this, "Opacidad · ${config.opacity}%")
        options.addView(opacity)
        options.addView(SeekBar(this).apply {
            max = 100
            progress = config.opacity
            contentDescription = "Opacidad"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    config = config.copy(opacity = value)
                    opacity.text = "OPACIDAD · $value%"
                }

                override fun onStartTrackingTouch(bar: SeekBar) {}

                override fun onStopTrackingTouch(bar: SeekBar) = drawPreview()
            })
        })

        section("Color de acento")
        options.addView(Ui.swatches(this, Palette.ACCENTS, config.accent) { change(config.copy(accent = it)) })

        if (kind == Kind.CLOCK || kind == Kind.DATE || kind == Kind.PLUGIN) {
            section("Zona horaria")
            val zone = config.zone?.let { "${Time.city(it)} · ${Time.offset(it)}" } ?: "Hora del teléfono"
            options.addView(Ui.pill(this, zone) { pickZone() })
            if (kind != Kind.DATE) {
                section("Formato")
                val values = listOf(0, 24, 12)
                options.addView(Ui.chips(this, listOf("Automático", "24 h", "12 h"), values.indexOf(config.hours)) {
                    change(config.copy(hours = values[it]))
                })
            }
            if (kind != Kind.PLUGIN) {
                section("Nombre (opcional)")
                options.addView(EditText(this).apply {
                    hint = "Por ejemplo: Mamá"
                    setText(config.caption)
                    setTextColor(Ui.TEXT)
                    setHintTextColor(Ui.DIM)
                    setSingleLine()
                    filters = arrayOf(InputFilter.LengthFilter(18))
                    addTextChangedListener(watcher {
                        config = config.copy(caption = it)
                        drawPreview()
                    })
                })
            }
        }

        if (kind == Kind.BUDS || (kind == Kind.PLUGIN && plugin?.permissions?.contains(Permission.EARBUDS) == true)) {
            section("Dibujo de auriculares")
            options.addView(Ui.chips(this, EarbudArt.NAMES, config.icon) { change(config.copy(icon = it)) })
        }
    }

    private fun watcher(onText: (String) -> Unit) = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) = onText(s?.toString().orEmpty())
    }

    /** minúsculas y sin tildes, para buscar */
    private fun plain(text: String) = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    private fun pickZone() {
        val all: List<Pair<String?, String>> = listOf<Pair<String?, String>>(null to "Hora del teléfono") +
            Time.zones().map { it to "${Time.city(it)} · ${Time.offset(it)}" }
        var shown = all
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, shown.map { it.second }.toMutableList())
        val list = ListView(this).apply { this.adapter = adapter }
        val search = EditText(this).apply {
            hint = "Buscar ciudad"
            setSingleLine()
        }
        val box = Ui.column(this).apply { setPadding(dp(16), 0, dp(16), 0) }
        box.addView(search)
        box.addView(list, Ui.params(this, height = dp(360)))
        val dialog = AlertDialog.Builder(this).setTitle("Zona horaria").setView(box).setNegativeButton("Cancelar", null).create()
        search.addTextChangedListener(watcher { query ->
            val q = plain(query.trim())
            shown = all.filter { q in plain(it.second) || q in plain(it.first.orEmpty().replace('_', ' ')) }
            adapter.clear()
            adapter.addAll(shown.map { it.second })
        })
        list.setOnItemClickListener { _, _, position, _ ->
            dialog.dismiss()
            change(config.copy(zone = shown[position].first))
        }
        dialog.show()
    }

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
        private const val PHOTO = 20
    }
}
