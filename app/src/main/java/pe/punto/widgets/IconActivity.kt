package pe.punto.widgets

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

/** Crea un acceso directo a una app con un icono en matriz de puntos. */
class IconActivity : Activity() {
    private class App(val pkg: String, val label: String)

    private lateinit var holder: LinearLayout
    private var apps: List<App> = emptyList()
    private var app: App? = null
    private var source: Bitmap? = null
    private var design = IconDesign()
    private var name = ""
    private lateinit var shown: ImageView
    private var last: Bitmap? = null
    private var legacy = false

    private fun dp(v: Int) = Ui.dp(this, v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Motion.screen(this)
        val root = Ui.column(this)
        root.addView(Ui.topBar(this, "Iconos"))
        holder = Ui.column(this).apply { setPadding(dp(16), 0, dp(16), dp(24)) }
        root.addView(ScrollView(this).apply { addView(holder); isFillViewport = true }, Ui.params(this, height = 0, weight = 1f))
        Ui.fitSystem(this, root)
        setContentView(root)

        val pm = packageManager
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        apps = pm.queryIntentActivities(launcher, 0)
            .map { App(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
            .filter { it.pkg != packageName }.distinctBy { it.pkg }.sortedBy { it.label.lowercase() }
        pick("")
    }

    override fun finish() {
        super.finish()
        Motion.leave(this)
    }

    override fun onDestroy() {
        Motion.forget(this)
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (app != null) {
            app = null
            pick("")
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    // ---------- 1. elegir la app
    private fun pick(query: String) {
        holder.removeAllViews()
        holder.addView(Ui.text(this, "Elige la app", 15f), Ui.params(this))
        holder.addView(Ui.text(this, "Se creará un acceso directo nuevo con el icono que diseñes. La app original no cambia.", 12f, Ui.DIM),
            Ui.params(this, top = 4))
        val search = EditText(this).apply {
            hint = "Buscar"
            setHintTextColor(Ui.DIM)
            setTextColor(Ui.TEXT)
            textSize = 15f
            inputType = InputType.TYPE_CLASS_TEXT
            setSingleLine()
            background = Ui.shape(this@IconActivity, Ui.CARD, 18, Ui.STROKE)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            setText(query)
            setSelection(query.length)
        }
        holder.addView(search, Ui.params(this, top = 12))
        val list = Ui.column(this)
        holder.addView(list, Ui.params(this, top = 8))
        fun fill(text: String) {
            list.removeAllViews()
            val q = text.trim().lowercase()
            for (item in apps.filter { q.isEmpty() || q in it.label.lowercase() }) {
                val line = Ui.card(this) { design(item) }
                val row = Ui.row(this)
                row.addView(ImageView(this).apply { setImageDrawable(packageManager.getApplicationIcon(item.pkg)) }, Ui.params(this, dp(40), dp(40), end = 14))
                row.addView(Ui.text(this, item.label, 15f), Ui.params(this, 0, weight = 1f))
                line.addView(row)
                list.addView(line, Ui.params(this, top = 6))
            }
            if (list.childCount == 0) list.addView(Ui.text(this, "No hay ninguna app con ese nombre", 13f, Ui.DIM))
        }
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun afterTextChanged(s: Editable?) = fill(s.toString())
        })
        fill(query)
    }

    // ---------- 2. diseñar
    private fun design(chosen: App) {
        app = chosen
        name = chosen.label
        design = IconDesign()
        source = IconFace.appIcon(packageManager, chosen.pkg)
        holder.removeAllViews()
        shown = ImageView(this).apply {
            background = Ui.shape(this@IconActivity, Ui.CARD, 36)
            clipToOutline = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Vista previa del icono"
        }
        holder.addView(shown, Ui.params(this, dp(150), dp(150)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        redraw()

        val field = EditText(this).apply {
            setText(name)
            setTextColor(Ui.TEXT)
            textSize = 15f
            setSingleLine()
            inputType = InputType.TYPE_CLASS_TEXT
            background = Ui.shape(this@IconActivity, Ui.CARD, 18, Ui.STROKE)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            contentDescription = "Nombre del acceso directo"
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    name = s.toString()
                }
            })
        }
        holder.addView(Ui.text(this, "Nombre", 14f), Ui.params(this, top = 18))
        holder.addView(field, Ui.params(this, top = 6))

        holder.addView(Ui.text(this, "Puntos", 14f), Ui.params(this, top = 18))
        val line = Ui.row(this)
        line.addView(Ui.text(this, "Detalle", 14f, Ui.DIM), Ui.params(this, 0, weight = 1f))
        val number = Ui.text(this, "${design.detail}", 13f, Ui.DIM).apply { typeface = android.graphics.Typeface.MONOSPACE }
        line.addView(number)
        holder.addView(line, Ui.params(this, top = 8))
        holder.addView(DotSlider(this, 10, 40, design.detail) {
            number.text = "$it"
            design = design.copy(detail = it)
            redraw()
        }.apply { contentDescription = "Detalle" })

        chips("Color de los puntos", IconDesign.COLORS.map { it.first }, design.colors) { design = design.copy(colors = it) }
        chips("Fondo", IconDesign.BACKGROUNDS.map { it.first }, design.background) { design = design.copy(background = it) }
        chips("Forma de los puntos", listOf("Cuadrada", "Redondeada", "Círculo"), design.shape) { design = design.copy(shape = it) }
        val flip = Toggle.row(this, "Invertir", "Los puntos grandes pasan al fondo", design.invert, "invertir") {
            design = design.copy(invert = it)
            redraw()
        }
        holder.addView(flip, Ui.params(this, top = 14))

        holder.addView(
            Toggle.row(this, "Sin insignia de Punto", "Método antiguo: evita la miniatura de Punto en la esquina, pero no todos los launchers lo aceptan", legacy, "legacy") {
                legacy = it
            },
            Ui.params(this, top = 8),
        )
        holder.addView(Ui.button(this, "Añadir a la pantalla de inicio", Ui.Look.PRIMARY) { pin() }, Ui.params(this, top = 22))
        holder.addView(
            Ui.text(this, "El sistema te pedirá confirmar. El icono original sigue en el cajón de apps; si quieres, quítalo de tu pantalla de inicio.", 12f, Ui.DIM),
            Ui.params(this, top = 10),
        )
        Motion.enter(holder.pieces())
    }

    private fun chips(title: String, labels: List<String>, selected: Int, set: (Int) -> Unit) {
        holder.addView(Ui.text(this, title, 14f), Ui.params(this, top = 18))
        holder.addView(Ui.chips(this, title, labels, selected) {
            set(it)
            redraw()
        }, Ui.params(this, top = 8))
    }

    private fun redraw() {
        val src = source ?: return
        val full = IconFace.render(src, design)
        last = full
        // lo que deja ver el teléfono: el cuadrado central
        shown.setImageBitmap(Bitmap.createBitmap(full, 72, 72, 288, 288))
    }

    private fun pin() {
        val chosen = app ?: return
        val icon = last ?: return
        val open = packageManager.getLaunchIntentForPackage(chosen.pkg)
        if (legacy && open != null) {
            // el método antiguo crea un acceso directo "suelto", sin la insignia de la app que lo publica
            val visible = Bitmap.createBitmap(icon, 72, 72, 288, 288)
            sendBroadcast(
                Intent("com.android.launcher.action.INSTALL_SHORTCUT")
                    .putExtra(Intent.EXTRA_SHORTCUT_INTENT, open)
                    .putExtra(Intent.EXTRA_SHORTCUT_NAME, name.ifBlank { chosen.label }.take(24))
                    .putExtra(Intent.EXTRA_SHORTCUT_ICON, visible)
                    .putExtra("duplicate", true),
            )
            Toast.makeText(this, "Pedido enviado. Si no aparece, apaga \"Sin insignia\" y usa el método normal.", Toast.LENGTH_LONG).show()
            android.util.Log.d("Punto", "acceso directo solicitado (antiguo): ${chosen.pkg}")
            return
        }
        val manager = getSystemService(ShortcutManager::class.java)
        if (manager == null || open == null || !manager.isRequestPinShortcutSupported) {
            Toast.makeText(this, "Tu launcher no permite crear accesos directos", Toast.LENGTH_LONG).show()
            return
        }
        val info = ShortcutInfo.Builder(this, "punto_${chosen.pkg}_${System.currentTimeMillis()}")
            .setShortLabel(name.ifBlank { chosen.label }.take(24))
            .setIcon(Icon.createWithAdaptiveBitmap(icon))
            .setIntent(open)
            .build()
        manager.requestPinShortcut(info, null)
        android.util.Log.d("Punto", "acceso directo solicitado: ${chosen.pkg}")
    }
}
