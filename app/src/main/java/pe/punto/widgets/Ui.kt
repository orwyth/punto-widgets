package pe.punto.widgets

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.RemoteViews
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.min

/** Piezas visuales de la app, sin librerías externas. */
object Ui {
    val BG = 0xFF050506.toInt()
    val CARD = 0xFF101013.toInt()
    val RAISED = 0xFF1B1B20.toInt()
    val STROKE = 0xFF25252C.toInt()
    val TEXT = 0xFFF4F4F5.toInt()
    val DIM = 0xFF8E8E97.toInt()
    val RED = 0xFFD71921.toInt()

    const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    enum class Look { PRIMARY, SECONDARY, GHOST, DANGER }

    fun dp(ctx: Context, v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

    fun shape(ctx: Context, color: Int, radius: Int, stroke: Int = 0) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(ctx, radius).toFloat()
        if (stroke != 0) setStroke(dp(ctx, 1), stroke)
    }

    fun touchable(view: View, content: GradientDrawable) {
        val mask = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = content.cornerRadius
            shape = content.shape
        }
        view.background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, mask)
    }

    fun column(ctx: Context) = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

    fun row(ctx: Context) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    /** márgenes en dp; solo se asignan los distintos de cero para no anular los puestos con setMargins */
    fun params(
        ctx: Context, width: Int = MATCH, height: Int = WRAP, top: Int = 0, end: Int = 0, weight: Float = 0f,
    ) = LinearLayout.LayoutParams(width, height, weight).apply {
        if (top != 0) topMargin = dp(ctx, top)
        if (end != 0) marginEnd = dp(ctx, end)
    }

    fun text(ctx: Context, value: String, size: Float = 14f, color: Int = TEXT, bold: Boolean = false) =
        TextView(ctx).apply {
            text = value
            textSize = size
            setTextColor(color)
            typeface = Typeface.create(if (bold) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
        }

    /** texto dibujado en matriz de puntos, con [pitch] dp entre puntos */
    fun dotText(ctx: Context, value: String, pitch: Float, color: Int = TEXT) = DotText(ctx, value, pitch, color)

    /** encabezado de sección: punto rojo y texto en monoespaciada */
    fun section(ctx: Context, value: String): LinearLayout {
        val line = row(ctx)
        val dot = View(ctx).apply { background = oval(RED) }
        line.addView(dot, params(ctx, dp(ctx, 6), dp(ctx, 6), end = 8))
        line.addView(text(ctx, value.uppercase(), 12f, DIM).apply {
            typeface = Typeface.MONOSPACE
            letterSpacing = 0.14f
        })
        line.setPadding(dp(ctx, 4), dp(ctx, 22), 0, dp(ctx, 10))
        return line
    }

    fun oval(color: Int, stroke: Int = 0, strokePx: Int = 0) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
        if (strokePx > 0) setStroke(strokePx, stroke)
    }

    fun card(ctx: Context, onClick: (() -> Unit)? = null) = column(ctx).apply {
        val pad = dp(ctx, 16)
        setPadding(pad, pad, pad, pad)
        val content = shape(ctx, CARD, 28, STROKE)
        if (onClick == null) {
            background = content
        } else {
            touchable(this, content)
            setOnClickListener { onClick() }
            Motion.press(this, 0.975f)
        }
    }

    fun button(ctx: Context, label: String, look: Look = Look.SECONDARY, onClick: () -> Unit): TextView {
        val color = when (look) { Look.PRIMARY -> Color.BLACK; Look.DANGER -> 0xFFFF6B70.toInt(); else -> TEXT }
        val fill = when (look) { Look.PRIMARY -> TEXT; Look.GHOST -> 0; Look.DANGER -> 0xFF241012.toInt(); else -> RAISED }
        val stroke = when (look) { Look.SECONDARY -> STROKE; Look.DANGER -> 0xFF4A1C20.toInt(); else -> 0 }
        return text(ctx, label, 14f, color, true).apply {
            gravity = Gravity.CENTER
            minHeight = dp(ctx, 48)
            minWidth = dp(ctx, 48)
            setPadding(dp(ctx, 18), dp(ctx, 8), dp(ctx, 18), dp(ctx, 8))
            touchable(this, shape(ctx, fill, 24, stroke))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
            Motion.press(this)
        }
    }

    private val scrolls = HashMap<String, Int>()

    /** fila deslizable que recuerda su posición al redibujar la pantalla */
    fun strip(ctx: Context, key: String, views: List<View>, gap: Int = 8): HorizontalScrollView {
        val line = row(ctx)
        views.forEach {
            val old = it.layoutParams
            val p = params(ctx, old?.width ?: WRAP, old?.height ?: WRAP, end = gap)
            line.addView(it, p)
        }
        return HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            addView(line)
            setOnScrollChangeListener { _, x, _, _, _ -> scrolls[key] = x }
            post { scrollTo(scrolls[key] ?: 0, 0) }
        }
    }

    /** opciones en píldoras; la elegida queda en blanco */
    fun chips(ctx: Context, key: String, labels: List<String>, selected: Int, onPick: (Int) -> Unit): View {
        val changed = Motion.previous(ctx, "chips/$key", selected) != null
        return strip(ctx, key, labels.mapIndexed { i, label ->
            button(ctx, label, if (i == selected) Look.PRIMARY else Look.SECONDARY) { onPick(i) }.apply {
                textSize = 13f
                minHeight = dp(ctx, 40)
                isSelected = i == selected
                if (changed && i == selected) Motion.pop(this)
            }
        })
    }

    /**
     * Muestra un widget tal como se verá, sin que responda a toques. Se dibuja a su tamaño real
     * y, si no cabe en [maxW] x [maxH] dp, se reduce entero, como una foto.
     */
    fun preview(ctx: Context, wDp: Int, hDp: Int, maxW: Int, maxH: Int, make: (Size) -> RemoteViews): FrameLayout {
        val scale = min(1f, min(maxW / wDp.toFloat(), maxH / hDp.toFloat()))
        val size = Size.of(ctx, wDp, hDp)
        val fullW = dp(ctx, wDp)
        val fullH = dp(ctx, hDp)
        val box = FrameLayout(ctx)
        try {
            box.addView(make(size).apply(ctx, box), FrameLayout.LayoutParams(MATCH, MATCH))
        } catch (e: Exception) {
            android.util.Log.w("Punto", "vista previa", e)
            box.addView(text(ctx, "Sin vista previa", 12f, DIM))
        }
        box.scaleX = scale
        box.scaleY = scale
        val holder = object : FrameLayout(ctx) {
            override fun onInterceptTouchEvent(event: MotionEvent) = true
            override fun onTouchEvent(event: MotionEvent) = false

            override fun onMeasure(widthSpec: Int, heightSpec: Int) {
                box.measure(
                    View.MeasureSpec.makeMeasureSpec(fullW, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(fullH, View.MeasureSpec.EXACTLY),
                )
                setMeasuredDimension(
                    View.resolveSize((fullW * scale).toInt(), widthSpec),
                    View.resolveSize((fullH * scale).toInt(), heightSpec),
                )
            }

            // el hijo queda centrado; la escala se aplica alrededor de su centro
            override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
                val x = (right - left - fullW) / 2
                val y = (bottom - top - fullH) / 2
                box.layout(x, y, x + fullW, y + fullH)
            }
        }
        holder.addView(box)
        return holder
    }

    /** panel inferior con el estilo de la app. [body] recibe el contenedor y una función para cerrarlo. */
    fun sheet(activity: Activity, title: String, body: (LinearLayout, () -> Unit) -> Unit): Dialog {
        val dialog = Dialog(activity, android.R.style.Theme_Material_Dialog)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val root = column(activity).apply {
            setPadding(dp(activity, 20), dp(activity, 10), dp(activity, 20), dp(activity, 20))
            background = GradientDrawable().apply {
                setColor(CARD)
                setStroke(dp(activity, 1), STROKE)
                val r = dp(activity, 32).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            }
        }
        val handle = View(activity).apply { background = shape(activity, STROKE, 3) }
        root.addView(handle, params(activity, dp(activity, 40), dp(activity, 5)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        root.addView(text(activity, title, 20f, TEXT, true), params(activity, top = 14))
        val content = column(activity)
        body(content) { dialog.dismiss() }
        root.addView(content, params(activity, height = WRAP, weight = 1f))
        dialog.setContentView(root)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            decorView.setPadding(0, 0, 0, 0)
            setGravity(Gravity.BOTTOM)
            setLayout(MATCH, WRAP)
            setDimAmount(0.45f)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        dialog.window?.setWindowAnimations(if (Motion.on(activity)) R.style.Motion_Sheet else R.style.Motion_Still)
        dialog.show()
        if (Motion.full(activity)) Motion.enter(content.pieces(), rise = 16, delay = 120)
        return dialog
    }

    /** pregunta o aviso. Sin [ok] solo tiene el botón de cerrar. */
    fun ask(
        activity: Activity, title: String, message: String, ok: String? = null,
        look: Look = Look.PRIMARY, onOk: () -> Unit = {},
    ) = sheet(activity, title) { body, close ->
        val scroll = ScrollView(activity)
        scroll.addView(text(activity, message, 14f, DIM).apply { setLineSpacing(0f, 1.2f) })
        body.addView(scroll, params(activity, top = 10, weight = 1f))
        val actions = row(activity)
        actions.addView(
            button(activity, if (ok == null) "Entendido" else "Cancelar") { close() },
            params(activity, 0, end = if (ok == null) 0 else 10, weight = 1f),
        )
        if (ok != null) actions.addView(button(activity, ok, look) {
            close()
            onOk()
        }, params(activity, 0, weight = 1f))
        body.addView(actions, params(activity, top = 20))
    }

    /** ancho útil de la pantalla en dp */
    fun screenWidth(ctx: Context) = ctx.resources.configuration.screenWidthDp

    /** deja libre el espacio de las barras del sistema y del teclado */
    fun fitSystem(activity: Activity, root: View, onKeyboard: (Boolean) -> Unit = {}) {
        root.setBackgroundColor(BG)
        root.setOnApplyWindowInsetsListener { v, insets ->
            val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            onKeyboard(insets.isVisible(WindowInsets.Type.ime()))
            insets
        }
    }

    /** barra superior con botón de volver y, si se pide, una acción a la derecha */
    fun topBar(activity: Activity, title: String, action: String? = null, onAction: () -> Unit = {}): LinearLayout {
        val bar = row(activity).apply {
            setPadding(dp(activity, 16), dp(activity, 10), dp(activity, 16), dp(activity, 12))
        }
        bar.addView(button(activity, "‹") { activity.finish() }.apply {
            contentDescription = "Volver"
            textSize = 20f
            setPadding(0, 0, 0, dp(activity, 4))
        }, params(activity, dp(activity, 48), dp(activity, 48), end = 14))
        bar.addView(dotText(activity, title, if (title.length > 9) 2.4f else 3f).apply { play(150) }, params(activity, WRAP))
        bar.addView(View(activity), params(activity, 0, 1, weight = 1f))
        if (action != null) bar.addView(button(activity, action, Look.GHOST) { onAction() }.apply { setTextColor(DIM) },
            params(activity, WRAP))
        return bar
    }

}
