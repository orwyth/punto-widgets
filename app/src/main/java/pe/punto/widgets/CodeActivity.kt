package pe.punto.widgets

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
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
    private var details = ""

    private val shapes = listOf("2×2" to (170 to 170), "4×2" to (340 to 170), "4×1" to (340 to 80), "2×1" to (170 to 80))

    /** en «Tamaños» se prueban además las formas extremas */
    private val everyShape = shapes + listOf("Alto" to (110 to 220), "1×1" to (80 to 80))

    private fun dp(v: Int) = Ui.dp(this, v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Motion.screen(this)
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
            ellipsize = TextUtils.TruncateAt.END
            setOnClickListener { messages() }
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
        actions.addView(Ui.button(this, "▶  Probar") { run() }, Ui.params(this, 0, end = 8, weight = 1f))
        actions.addView(Ui.button(this, "Tamaños") { allSizes() }, Ui.params(this, 0, end = 8, weight = 1f))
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

    /** [logs] son los mensajes de console.log del plugin */
    private fun report(message: String, error: Boolean, logs: List<String> = emptyList()) {
        details = (listOf(message) + logs.map { "› $it" }).joinToString("\n")
        status.text = details
        status.setTextColor(if (error) RED else Ui.DIM)
        if (error) Motion.shake(status) else if (Motion.on(this)) {
            status.alpha = 0f
            status.animate().alpha(1f).setDuration(220)
        }
    }

    /** el resultado completo, para leerlo con calma o copiarlo */
    private fun messages() {
        val text = details
        if (text.isEmpty()) return
        Ui.sheet(this, "Mensajes") { body, close ->
            val scroll = ScrollView(this)
            scroll.addView(Ui.text(this, text, 13f, Ui.TEXT).apply {
                typeface = Typeface.MONOSPACE
                setTextIsSelectable(true)
            })
            body.addView(scroll, Ui.params(this, top = 12, weight = 1f))
            val actions = Ui.row(this)
            actions.addView(Ui.button(this, "Cerrar") { close() }, Ui.params(this, 0, end = 10, weight = 1f))
            actions.addView(Ui.button(this, "Copiar", Ui.Look.PRIMARY) {
                close()
                PluginSheets.copy(this, "Mensajes del plugin", text, "Mensajes copiados")
            }, Ui.params(this, 0, weight = 1f))
            body.addView(actions, Ui.params(this, top = 16))
        }
    }

    /** lee el código del editor y comprueba que sea un plugin válido */
    private fun parse(): Plugin {
        val source = code.text.toString()
        if (source.toByteArray().size > PluginRules.MAX_BYTES) throw PluginError("El código supera los 64 KB")
        return PluginStore.parse(source)
    }

    override fun finish() {
        super.finish()
        Motion.leave(this)
    }

    override fun onDestroy() {
        Motion.forget(this)
        super.onDestroy()
    }

    /** valida, dibuja y explica el resultado; devuelve el plugin si es correcto */
    private fun run(): Plugin? {
        chips()
        stage.removeAllViews()
        return try {
            val plugin = parse()
            val (w, h) = shapes[shape].second
            val drawing = Widgets.test(this, plugin, Config(), Size.of(this, w, h))
            val view = Ui.preview(this, w, h, Ui.screenWidth(this) - 56, 148) { Widgets.preview(this, plugin, Config(), it) }
            stage.addView(view, FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP, Gravity.CENTER))
            if (Motion.on(this)) {
                view.alpha = 0f
                view.animate().alpha(1f).setDuration(240).setInterpolator(Motion.EASE)
            }
            val orders = drawing?.let { " · ${it.commands.size} órdenes de dibujo" }.orEmpty()
            report("✓ ${plugin.name} funciona$orders", false, drawing?.logs.orEmpty())
            plugin
        } catch (e: Exception) {
            report("✗ ${e.message ?: "No se pudo ejecutar"}", true, (e as? PluginError)?.logs.orEmpty())
            null
        }
    }

    /** el mismo plugin en todas las formas que puede tomar un widget */
    private fun allSizes() {
        val plugin = try {
            parse()
        } catch (e: Exception) {
            run()      // muestra el motivo
            messages()
            return
        }
        Ui.sheet(this, "Todos los tamaños") { body, close ->
            val list = Ui.column(this)
            val room = Ui.screenWidth(this) - 72
            for ((label, size) in everyShape) {
                val (w, h) = size
                list.addView(Ui.text(this, "$label  ·  $w × $h dp", 12f, Ui.DIM), Ui.params(this, top = 14))
                try {
                    Widgets.test(this, plugin, Config(), Size.of(this, w, h))
                    val frame = Stage(this).apply { look = stage.look }
                    val view = Ui.preview(this, w, h, room, 190) { Widgets.preview(this, plugin, Config(), it) }
                    frame.addView(view, FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP, Gravity.CENTER))
                    val height = (h * minOf(1f, room / w.toFloat(), 190f / h)).toInt() + 28
                    list.addView(frame, Ui.params(this, height = dp(height), top = 6))
                } catch (e: Exception) {
                    val message = e.message ?: "No se pudo ejecutar"
                    list.addView(Ui.text(this, "✗ $message", 13f, RED), Ui.params(this, top = 6))
                    // si el código se cuelga, repetirlo en cada tamaño bloquearía la app
                    if ("tarda" in message) break
                }
            }
            val scroll = ScrollView(this)
            scroll.addView(list)
            body.addView(scroll, Ui.params(this, top = 4, weight = 1f))
            body.addView(Ui.button(this, "Cerrar") { close() }, Ui.params(this, top = 16))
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
            option("Copiar guía para IA") { PluginSheets.copyGuide(this) }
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
        private const val RED = 0xFFFF6B70.toInt()
        private const val OPEN = 30
        private const val SAVE = 31
    }
}
