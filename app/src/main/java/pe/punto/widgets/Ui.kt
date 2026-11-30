package pe.punto.widgets

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.RemoteViews
import android.widget.TextView
import kotlin.math.min

/** Piezas visuales de la app, sin librerías externas. */
object Ui {
    val BG = 0xFF050506.toInt()
    val CARD = 0xFF121215.toInt()
    val RAISED = 0xFF1C1C21.toInt()
    val STROKE = 0xFF2A2A31.toInt()
    val TEXT = 0xFFF4F4F5.toInt()
    val DIM = 0xFF8E8E97.toInt()
    val RED = 0xFFD71921.toInt()

    const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    fun dp(ctx: Context, v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

    fun shape(ctx: Context, color: Int, radius: Int, stroke: Int = 0) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(ctx, radius).toFloat()
        if (stroke != 0) setStroke(dp(ctx, 1), stroke)
    }

    private fun touchable(view: View, content: GradientDrawable) {
        view.background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, null)
    }

    fun column(ctx: Context) = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }

    fun row(ctx: Context) = LinearLayout(ctx).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    fun params(ctx: Context, width: Int = MATCH, height: Int = WRAP, top: Int = 0, end: Int = 0, weight: Float = 0f) =
        LinearLayout.LayoutParams(width, height, weight).apply {
            topMargin = dp(ctx, top)
            marginEnd = dp(ctx, end)
        }

    fun text(ctx: Context, value: String, size: Float = 14f, color: Int = TEXT, bold: Boolean = false) =
        TextView(ctx).apply {
            text = value
            textSize = size
            setTextColor(color)
            typeface = Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }

    /** encabezado de sección en monoespaciada */
    fun section(ctx: Context, value: String) = text(ctx, value.uppercase(), 12f, DIM).apply {
        typeface = Typeface.MONOSPACE
        letterSpacing = 0.12f
        setPadding(dp(ctx, 4), dp(ctx, 22), 0, dp(ctx, 10))
    }

    fun card(ctx: Context, onClick: (() -> Unit)? = null) = column(ctx).apply {
        val pad = dp(ctx, 14)
        setPadding(pad, pad, pad, pad)
        val content = shape(ctx, CARD, 24, STROKE)
        if (onClick == null) {
            background = content
        } else {
            touchable(this, content)
            setOnClickListener { onClick() }
        }
    }

    /** botón en forma de píldora */
    fun pill(ctx: Context, label: String, primary: Boolean = false, onClick: () -> Unit) =
        text(ctx, label, 14f, if (primary) Color.BLACK else TEXT, true).apply {
            gravity = Gravity.CENTER
            minHeight = dp(ctx, 46)
            setPadding(dp(ctx, 18), dp(ctx, 8), dp(ctx, 18), dp(ctx, 8))
            touchable(this, shape(ctx, if (primary) TEXT else RAISED, 23, if (primary) 0 else STROKE))
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }

    /** fila deslizable de opciones; la elegida queda en blanco */
    fun chips(ctx: Context, labels: List<String>, selected: Int, onPick: (Int) -> Unit): View {
        val line = row(ctx)
        labels.forEachIndexed { i, label ->
            line.addView(pill(ctx, label, i == selected) { onPick(i) }, params(ctx, WRAP, end = 8))
        }
        return HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            addView(line)
        }
    }

    fun swatches(ctx: Context, colors: Map<String, Int>, selected: Int?, onPick: (Int) -> Unit): View {
        val line = row(ctx)
        for ((name, value) in colors) {
            val dot = View(ctx)
            dot.contentDescription = name
            dot.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(value)
                setStroke(dp(ctx, if (value == selected) 3 else 1), if (value == selected) Color.WHITE else STROKE)
            }
            dot.setOnClickListener { onPick(value) }
            line.addView(dot, params(ctx, dp(ctx, 44), dp(ctx, 44), end = 12))
        }
        return HorizontalScrollView(ctx).apply {
            isHorizontalScrollBarEnabled = false
            addView(line)
        }
    }

    /** muestra un widget tal como se verá, dentro de [maxW] x [maxH] dp, sin que responda a toques */
    fun preview(ctx: Context, wDp: Int, hDp: Int, maxW: Int, maxH: Int, make: (Size) -> RemoteViews): FrameLayout {
        val scale = min(1f, min(maxW / wDp.toFloat(), maxH / hDp.toFloat()))
        val size = Size.of(ctx, (wDp * scale).toInt(), (hDp * scale).toInt())
        val holder = object : FrameLayout(ctx) {
            override fun onInterceptTouchEvent(event: MotionEvent) = true
        }
        val box = FrameLayout(ctx)
        try {
            box.addView(make(size).apply(ctx, box), FrameLayout.LayoutParams(MATCH, MATCH))
        } catch (e: Exception) {
            android.util.Log.w("Punto", "vista previa", e)
            box.addView(text(ctx, "Sin vista previa", 12f, DIM))
        }
        holder.addView(box, FrameLayout.LayoutParams(dp(ctx, size.wDp), dp(ctx, size.hDp), Gravity.CENTER))
        return holder
    }

    /** ancho útil de la pantalla en dp */
    fun screenWidth(ctx: Context) = ctx.resources.configuration.screenWidthDp

    /** deja libre el espacio de las barras del sistema y del teclado */
    fun fitSystem(activity: Activity, root: View) {
        activity.window.statusBarColor = BG
        activity.window.navigationBarColor = BG
        root.setBackgroundColor(BG)
        root.setOnApplyWindowInsetsListener { v, insets ->
            val b = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            v.setPadding(b.left, b.top, b.right, b.bottom)
            insets
        }
    }
}
