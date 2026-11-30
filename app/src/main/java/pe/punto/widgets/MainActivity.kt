package pe.punto.widgets

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

/** Una sola pantalla: permisos, añadir widgets y personalizar el fondo. */
class MainActivity : Activity() {
    private lateinit var root: LinearLayout
    private lateinit var scroll: ScrollView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(40))
        }
        scroll = ScrollView(this).apply {
            setBackgroundColor(Color.BLACK)
            fitsSystemWindows = true
            addView(root)
        }
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        Media.start(this)
        refresh()
    }

    private fun refresh() {
        val y = scroll.scrollY
        build()
        updateAll(this)
        scroll.post { scroll.scrollTo(0, y) }
    }

    private fun text(value: String, size: Float, color: Int = Color.WHITE) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        typeface = Typeface.MONOSPACE
        setPadding(0, dp(8), 0, dp(8))
    }.also { root.addView(it) }

    private fun button(value: String, action: () -> Unit) = Button(this).apply {
        text = value
        typeface = Typeface.MONOSPACE
        setOnClickListener { action() }
    }.also { root.addView(it) }

    private fun build() {
        root.removeAllViews()
        val gray = Color.GRAY
        text("PUNTO", 30f)
        text("Widgets de matriz de puntos", 13f, gray)

        text("PERMISOS", 16f)
        if (Media.hasAccess(this)) text("✓ Música lista", 13f, gray) else {
            text(
                "Música necesita acceso a notificaciones. Si el interruptor sale bloqueado: Ajustes > " +
                    "Apps > Punto > menú ⋮ > Permitir ajustes restringidos.", 13f, gray,
            )
            button("Dar acceso para música") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }
        if (Buds.allowed(this)) text("✓ Auriculares listos", 13f, gray) else {
            button("Permitir Bluetooth (auriculares)") {
                requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 1)
            }
        }

        val style = Prefs.style(this)
        val d = resources.displayMetrics.density
        fun size(w: Int, h: Int) = Size((w * d).toInt(), (h * d).toInt(), d)
        text("WIDGETS", 16f)
        widget("Hora", ClockWidget.bitmap(this, size(160, 160), style), ClockWidget::class.java)
        widget("Fecha", DateWidget.bitmap(size(300, 96), style), DateWidget::class.java)
        widget("Auriculares", BudsWidget.bitmap(this, size(170, 110), style), BudsWidget::class.java)
        widget("Música", Faces.background((300 * d).toInt(), (80 * d).toInt(), style, d), MusicWidget::class.java)

        text("FONDO", 16f)
        swatches(Prefs.BACKGROUNDS, "background", style.background) { Prefs.clearPhoto(this) }
        button(if (style.photo == null) "Usar una foto" else "Cambiar foto") {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*")
            startActivityForResult(pick, 2)
        }
        if (style.photo != null) button("Quitar foto") { Prefs.clearPhoto(this); refresh() }

        val value = text("Opacidad: ${style.opacity}%", 13f, gray)
        root.addView(SeekBar(this).apply {
            max = 100
            progress = style.opacity
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(bar: SeekBar, p: Int, fromUser: Boolean) {
                    value.text = "Opacidad: $p%"
                }

                override fun onStartTrackingTouch(bar: SeekBar) {}

                override fun onStopTrackingTouch(bar: SeekBar) {
                    Prefs.of(this@MainActivity).edit().putInt("opacity", bar.progress).apply()
                    refresh()
                }
            })
        })

        text("COLOR DE ACENTO", 16f)
        swatches(Prefs.ACCENTS, "accent", style.accent) {}
    }

    private fun widget(name: String, preview: android.graphics.Bitmap, provider: Class<*>) {
        text(name, 14f)
        root.addView(ImageView(this).apply {
            setImageBitmap(preview)
            adjustViewBounds = true
            maxHeight = dp(160)
            contentDescription = name
        })
        button("Añadir $name") {
            val manager = AppWidgetManager.getInstance(this)
            if (!manager.isRequestPinAppWidgetSupported ||
                !manager.requestPinAppWidget(ComponentName(this, provider), null, null)
            ) {
                Toast.makeText(this, "Mantén pulsada la pantalla de inicio > Widgets > Punto", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun swatches(colors: Map<String, Int>, key: String, selected: Int, before: () -> Unit) {
        val row = LinearLayout(this)
        for ((name, color) in colors) {
            row.addView(View(this).apply {
                contentDescription = name
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                    setStroke(dp(if (color == selected) 3 else 1), if (color == selected) Color.WHITE else Color.DKGRAY)
                }
                setOnClickListener {
                    before()
                    Prefs.of(this@MainActivity).edit().putInt(key, color).apply()
                    refresh()
                }
            }, LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(10) })
        }
        root.addView(HorizontalScrollView(this).apply { addView(row) })
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<out String>, results: IntArray) = refresh()

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data
        if (requestCode == 2 && resultCode == RESULT_OK && uri != null) {
            if (!Prefs.setPhoto(this, uri)) Toast.makeText(this, "No se pudo abrir la foto", Toast.LENGTH_SHORT).show()
            refresh()
        }
    }
}
