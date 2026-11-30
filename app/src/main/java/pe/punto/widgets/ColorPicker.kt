package pe.punto.widgets

import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout

/** Selector de cualquier color: cuadro libre, paleta arcoíris, combinaciones y código #RRGGBB. */
object ColorPicker {
    private var lastTab = 0

    /**
     * [onLive] recibe cada cambio para verlo en la vista previa; [onClose] indica si se aceptó.
     * [none] es el texto del botón que quita el color (automático o ninguno), si se permite.
     */
    fun show(
        activity: Activity, title: String, current: Int?, none: String?,
        onLive: (Int?) -> Unit, onClose: (Boolean) -> Unit,
    ) {
        val hsv = ColorMath.toHsv(current ?: Ui.RED)
        var color = ColorMath.fromHsv(hsv[0], hsv[1], hsv[2])
        var accepted = false

        val dialog = Ui.sheet(activity, title) { body, close ->
            val dp = { v: Int -> Ui.dp(activity, v) }
            val tabs = LinearLayout(activity)
            val pages = Ui.column(activity)
            val sample = View(activity)
            val hex = EditText(activity)
            val field = Field(activity)
            val hue = HueBar(activity)
            var writing = false
            var refresh: () -> Unit = {}

            fun choose(new: Int, fromField: Boolean = false, fromText: Boolean = false) {
                color = new
                if (!fromField) {
                    val v = ColorMath.toHsv(new)
                    // un gris no tiene tono: se conserva el elegido en la barra
                    if (v[1] > 0f && v[2] > 0f) hsv[0] = v[0]
                    hsv[1] = v[1]
                    hsv[2] = v[2]
                }
                field.invalidate()
                hue.invalidate()
                sample.background = Ui.shape(activity, color, 16, Ui.STROKE)
                if (!fromText) {
                    writing = true
                    hex.setText(ColorMath.hex(color))
                    writing = false
                }
                onLive(color)
            }

            field.hsv = hsv
            field.onPick = { choose(ColorMath.fromHsv(hsv[0], hsv[1], hsv[2]), fromField = true) }
            hue.hsv = hsv
            hue.onPick = { choose(ColorMath.fromHsv(hsv[0], hsv[1], hsv[2]), fromField = true) }

            fun swatches(key: String, colors: List<Int>) = Ui.strip(activity, key, colors.map { c ->
                Swatch(activity, c, c == color).apply {
                    contentDescription = ColorMath.hex(c)
                    setOnClickListener {
                        choose(c)
                        refresh()
                    }
                }
            }, 4)

            fun page() {
                pages.removeAllViews()
                if (lastTab == 0) {
                    pages.addView(field, Ui.params(activity, height = dp(168), top = 4))
                    pages.addView(hue, Ui.params(activity, height = dp(44), top = 8))
                    return
                }
                // arcoíris: doce tonos en cuatro intensidades
                for ((s, v) in listOf(0.35f to 1f, 0.7f to 1f, 0.9f to 0.75f, 0.85f to 0.38f)) {
                    val line = Ui.row(activity)
                    for (i in 0 until 12) {
                        val c = ColorMath.fromHsv(i * 30f, s, v)
                        val dot = View(activity).apply {
                            background = Ui.oval(c, Ui.TEXT, if (c == color) dp(2) else 0)
                            contentDescription = ColorMath.hex(c)
                            setOnClickListener {
                                choose(c)
                                page()
                            }
                        }
                        val cell = android.widget.FrameLayout(activity)
                        cell.addView(dot, android.widget.FrameLayout.LayoutParams(dp(23), dp(23), Gravity.CENTER))
                        cell.setOnClickListener { dot.performClick() }
                        line.addView(cell, Ui.params(activity, 0, dp(32), weight = 1f))
                    }
                    pages.addView(line)
                }
                val grays = (0..11).map { ColorMath.fromHsv(0f, 0f, it / 11f) }
                pages.addView(swatches("grises", grays), Ui.params(activity, top = 4))
                pages.addView(Ui.text(activity, "Combinan con el elegido", 12f, Ui.DIM), Ui.params(activity, top = 6))
                val base = ColorMath.toHsv(color)
                val matches = listOf(180f, 30f, -30f, 120f, -120f, 150f, -150f).map {
                    ColorMath.fromHsv((base[0] + it + 360f) % 360f, base[1].coerceAtLeast(0.55f), base[2].coerceAtLeast(0.7f))
                }
                pages.addView(swatches("armonia", matches))
                val recent = Store.recentColors(activity)
                if (recent.isNotEmpty()) {
                    pages.addView(Ui.text(activity, "Recientes", 12f, Ui.DIM), Ui.params(activity, top = 4))
                    pages.addView(swatches("recientes", recent))
                }
            }

            fun header() {
                tabs.removeAllViews()
                tabs.addView(Ui.chips(activity, "selector", listOf("Libre", "🌈 Paleta"), lastTab) {
                    lastTab = it
                    header()
                    page()
                })
            }
            refresh = { if (lastTab == 1) page() }

            body.addView(tabs, Ui.params(activity, top = 12))
            // la altura de las dos pestañas se limita para que se siga viendo la vista previa
            val scroll = android.widget.ScrollView(activity)
            scroll.addView(pages)
            body.addView(scroll, Ui.params(activity, height = dp(232), top = 8, weight = 1f))

            val line = Ui.row(activity)
            line.addView(sample, Ui.params(activity, dp(48), dp(48), end = 12))
            hex.apply {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
                    InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                filters = arrayOf(InputFilter.LengthFilter(7))
                typeface = Typeface.MONOSPACE
                textSize = 16f
                setTextColor(Ui.TEXT)
                background = Ui.shape(activity, Ui.RAISED, 16, Ui.STROKE)
                setPadding(dp(16), 0, dp(16), 0)
                contentDescription = "Código del color"
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                    override fun afterTextChanged(s: Editable?) {
                        if (writing) return
                        ColorMath.parse(s.toString())?.let { choose(it, fromText = true) }
                    }
                })
            }
            line.addView(hex, Ui.params(activity, 0, dp(48), weight = 1f))
            body.addView(line, Ui.params(activity, top = 12))

            val actions = Ui.row(activity)
            if (none != null) actions.addView(Ui.button(activity, none) {
                accepted = true
                onLive(null)
                close()
            }, Ui.params(activity, 0, end = 10, weight = 1f))
            actions.addView(Ui.button(activity, "Usar color", Ui.Look.PRIMARY) {
                accepted = true
                Store.remember(activity, color)
                onLive(color)
                close()
            }, Ui.params(activity, 0, weight = 1f))
            body.addView(actions, Ui.params(activity, top = 12))

            // estado inicial sin avisar cambios
            sample.background = Ui.shape(activity, color, 16, Ui.STROKE)
            writing = true
            hex.setText(ColorMath.hex(color))
            writing = false
            header()
            page()
        }
        dialog.window?.setDimAmount(0.15f)
        dialog.setOnDismissListener { onClose(accepted) }
    }

    private abstract class Pad(context: Context) : View(context) {
        lateinit var hsv: FloatArray
        var onPick: () -> Unit = {}
        protected val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        protected fun dp(v: Float) = v * resources.displayMetrics.density

        abstract fun pick(x: Float, y: Float)

        override fun onTouchEvent(event: MotionEvent): Boolean {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) parent.requestDisallowInterceptTouchEvent(true)
            if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_MOVE) {
                pick(event.x, event.y)
                onPick()
            }
            return true
        }

        protected fun thumb(c: Canvas, x: Float, y: Float) {
            paint.shader = null
            paint.style = Paint.Style.FILL
            paint.color = ColorMath.fromHsv(hsv[0], hsv[1], hsv[2])
            c.drawCircle(x, y, dp(11f), paint)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = dp(3f)
            paint.color = 0xFFFFFFFF.toInt()
            c.drawCircle(x, y, dp(11f), paint)
            paint.strokeWidth = dp(1f)
            paint.color = 0x80000000.toInt()
            c.drawCircle(x, y, dp(13f), paint)
            paint.style = Paint.Style.FILL
        }
    }

    /** saturación en horizontal, luminosidad en vertical */
    private class Field(context: Context) : Pad(context) {
        private val area = RectF()

        private fun place() = area.set(dp(14f), dp(14f), width - dp(14f), height - dp(14f))

        override fun pick(x: Float, y: Float) {
            place()
            hsv[1] = ((x - area.left) / area.width()).coerceIn(0f, 1f)
            hsv[2] = 1f - ((y - area.top) / area.height()).coerceIn(0f, 1f)
        }

        override fun onDraw(canvas: Canvas) {
            place()
            val full = ColorMath.fromHsv(hsv[0], 1f, 1f)
            paint.color = 0xFF000000.toInt()
            paint.shader = LinearGradient(area.left, 0f, area.right, 0f, 0xFFFFFFFF.toInt(), full, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(area, dp(16f), dp(16f), paint)
            paint.shader = LinearGradient(0f, area.top, 0f, area.bottom, 0, 0xFF000000.toInt(), Shader.TileMode.CLAMP)
            canvas.drawRoundRect(area, dp(16f), dp(16f), paint)
            thumb(canvas, area.left + hsv[1] * area.width(), area.top + (1f - hsv[2]) * area.height())
        }
    }

    private class HueBar(context: Context) : Pad(context) {
        override fun pick(x: Float, y: Float) {
            hsv[0] = ((x - dp(14f)) / (width - dp(28f))).coerceIn(0f, 1f) * 359.9f
            // desde un gris o negro, al tocar el arcoíris aparece el color
            if (hsv[1] < 0.15f) hsv[1] = 0.8f
            if (hsv[2] < 0.15f) hsv[2] = 0.9f
        }

        override fun onDraw(canvas: Canvas) {
            val box = RectF(dp(14f), height / 2f - dp(9f), width - dp(14f), height / 2f + dp(9f))
            val colors = IntArray(7) { ColorMath.fromHsv(it * 60f, 1f, 1f) }
            paint.color = 0xFF000000.toInt()
            paint.shader = LinearGradient(box.left, 0f, box.right, 0f, colors, null, Shader.TileMode.CLAMP)
            canvas.drawRoundRect(box, dp(9f), dp(9f), paint)
            thumb(canvas, box.left + hsv[0] / 360f * box.width(), height / 2f)
        }
    }
}
