package pe.punto.widgets

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

/** Escribe un plugin en el teléfono, míralo y guárdalo. El borrador no se pierde al salir. */
class CodeActivity : Activity() {
    private lateinit var code: EditText
    private lateinit var stage: Stage
    private lateinit var status: TextView
    private lateinit var sizes: LinearLayout
    private var shape = 0
    private var draft = "borrador"

    private val shapes = listOf("2×2" to (170 to 170), "4×2" to (340 to 170), "4×1" to (340 to 80), "2×1" to (170 to 80))

    private fun dp(v: Int) = Ui.dp(this, v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val editing = intent.getStringExtra(PLUGIN)
        if (editing != null) draft = "borrador_$editing"
        shape = savedInstanceState?.getInt(SHAPE) ?: 0

        val root = Ui.column(this)
        root.addView(Ui.topBar(this, "Código", "Archivo") { files() })
        stage = Stage(this).apply { setOnClickListener { look++ } }
        val top = Ui.column(this)
        top.addView(stage, Ui.params(this, height = dp(168)).apply { setMargins(dp(16), 0, dp(16), 0) })
        sizes = Ui.column(this).apply { setPadding(dp(16), dp(8), dp(16), 0) }
        top.addView(sizes)
        root.addView(top)

        status = Ui.text(this, "", 12f, Ui.DIM).apply {
            setPadding(dp(20), dp(8), dp(20), dp(8))
            maxLines = 3
        }
        root.addView(status)

        code = EditText(this).apply {
            typeface = Typeface.MONOSPACE
            textSize = 12.5f
            setTextColor(Ui.TEXT)
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            setHorizontallyScrolling(true)
            filters = arrayOf(InputFilter.LengthFilter(PluginRules.MAX_BYTES))
            background = Ui.shape(this@CodeActivity, Ui.CARD, 20, Ui.STROKE)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            contentDescription = "Código del plugin"
        }
        root.addView(code, Ui.params(this, height = 0, weight = 1f).apply { setMargins(dp(16), 0, dp(16), 0) })

        val actions = Ui.row(this)
        actions.addView(Ui.button(this, "▶  Probar") { run() }, Ui.params(this, 0, end = 10, weight = 1f))
        actions.addView(Ui.button(this, "Instalar", Ui.Look.PRIMARY) { install() }, Ui.params(this, 0, weight = 1f))
        root.addView(actions, Ui.params(this).apply { setMargins(dp(16), dp(10), dp(16), dp(10)) })

        // con el teclado abierto se oculta la vista previa para dejar sitio al código
        Ui.fitSystem(this, root) { keyboard -> top.visibility = if (keyboard) View.GONE else View.VISIBLE }
        setContentView(root)

        val saved = Store.prefs(this).getString(draft, null)
        val source = saved ?: editing?.let { PluginStore.source(this, it) } ?: template()
        code.setText(source)
        run()
    }

    override fun onPause() {
        super.onPause()
        Store.prefs(this).edit().putString(draft, code.text.toString()).apply()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(SHAPE, shape)
    }

    private fun template() = assets.open("plantilla.js").bufferedReader().use { it.readText() }

    private fun chips() {
        sizes.removeAllViews()
        sizes.addView(Ui.chips(this, "codigo", shapes.map { it.first }, shape) {
            shape = it
            run()
        })
    }

    private fun report(message: String, error: Boolean) {
        status.text = message
        status.setTextColor(if (error) 0xFFFF6B70.toInt() else Ui.DIM)
    }

    /** valida, dibuja y explica el resultado; devuelve el plugin si es correcto */
    private fun run(): Plugin? {
        chips()
        stage.removeAllViews()
        val source = code.text.toString()
        return try {
            if (source.toByteArray().size > PluginRules.MAX_BYTES) throw PluginError("El código supera los 64 KB")
            val plugin = PluginStore.parse(source)
            val (w, h) = shapes[shape].second
            val scale = minOf(1f, (Ui.screenWidth(this) - 56) / w.toFloat(), 148f / h)
            val orders = Widgets.test(this, plugin, Config(), Size.of(this, (w * scale).toInt(), (h * scale).toInt()))
            val view = Ui.preview(this, w, h, Ui.screenWidth(this) - 56, 148) { Widgets.preview(this, plugin, Config(), it) }
            stage.addView(view, FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP, Gravity.CENTER))
            report("✓ ${plugin.name} funciona" + if (plugin.code != null) " · $orders órdenes de dibujo" else "", false)
            plugin
        } catch (e: Exception) {
            report("✗ ${e.message ?: "No se pudo ejecutar"}", true)
            null
        }
    }

    private fun install() {
        val plugin = run()
        if (plugin == null) {
            Ui.ask(this, "Hay un error", status.text.toString())
            return
        }
        val source = code.text.toString()
        PluginSheets.install(this, plugin, source) {
            Store.prefs(this).edit().remove(draft).apply()
            code.setText(source)
            Toast.makeText(this, "${plugin.name} instalado", Toast.LENGTH_SHORT).show()
            startActivity(
                Intent(this, EditorActivity::class.java)
                    .putExtra(EditorActivity.KIND, Kind.PLUGIN.name).putExtra(EditorActivity.PLUGIN, plugin.id),
            )
        }
    }

    private fun files() {
        Ui.sheet(this, "Archivo") { body, close ->
            fun option(label: String, action: () -> Unit) = body.addView(Ui.button(this, label) {
                close()
                action()
            }, Ui.params(this, top = 10))
            option("Abrir un archivo") {
                val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                startActivityForResult(pick, OPEN)
            }
            option("Guardar como archivo .js") {
                val create = Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/javascript").putExtra(Intent.EXTRA_TITLE, "mi-plugin.js")
                startActivityForResult(create, SAVE)
            }
            option("Empezar desde la plantilla") {
                Ui.ask(this, "¿Reemplazar el código?", "Se perderá lo que hay en el editor.", "Reemplazar", Ui.Look.DANGER) {
                    code.setText(template())
                    run()
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri: Uri = data?.data ?: return
        if (resultCode != RESULT_OK) return
        try {
            if (requestCode == OPEN) {
                val text = contentResolver.openInputStream(uri)?.use { PluginStore.read(it) }
                    ?: throw PluginError("No se pudo abrir el archivo")
                code.setText(text)
                run()
            }
            if (requestCode == SAVE) {
                contentResolver.openOutputStream(uri, "wt")?.use { it.write(code.text.toString().toByteArray()) }
                    ?: throw PluginError("No se pudo guardar")
                Toast.makeText(this, "Archivo guardado", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Ui.ask(this, "Algo salió mal", e.message ?: "Error con el archivo")
        }
    }

    companion object {
        const val PLUGIN = "plugin"
        private const val SHAPE = "shape"
        private const val OPEN = 30
        private const val SAVE = 31
    }
}
