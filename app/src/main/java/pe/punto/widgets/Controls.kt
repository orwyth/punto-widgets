package pe.punto.widgets

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Checkable
import android.widget.LinearLayout
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

private fun View.px(v: Float) = v * resources.displayMetrics.density

/** Deslizador de puntos. [onMove] se llama mientras se arrastra y al tocar. */
class DotSlider(
    context: Context, private val low: Int, private val high: Int, start: Int,
    private val onMove: (Int) -> Unit,
) : View(context) {
    private var value = start.coerceIn(low, high)
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var shown = value.toFloat()
    private var grow = 0f
    private var mover: android.animation.ValueAnimator? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        isFocusable = true
    }

    /** al entrar en una pestaña el relleno avanza desde cero */
    fun fillIn() {
        if (!Motion.full(context)) return
        mover?.cancel()
        val end = value.toFloat()
        shown = low.toFloat()
        mover = Motion.run(low.toFloat(), end, 520, 120) {
            shown = it
            invalidate()
        }
    }

    private fun follow() {
        if (dragging || !Motion.on(context)) {
            mover?.cancel()
            shown = value.toFloat()
            invalidate()
            return
        }
        mover?.cancel()
        mover = Motion.run(shown, value.toFloat(), 220) {
            shown = it
            invalidate()
        }
    }

    private fun lift(up: Boolean) {
        if (!Motion.on(context)) return
        Motion.run(grow, if (up) 1f else 0f, 160) {
            grow = it
            invalidate()
        }
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) =
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), px(44f).toInt())

    override fun onDraw(canvas: Canvas) {
        val edge = px(14f)
        val room = width - 2 * edge
        val count = (room / px(9f)).toInt().coerceIn(10, 48)
        val at = ((shown - low) / (high - low).toFloat()).coerceIn(0f, 1f)
        for (i in 0 until count) {
            val x = edge + room * i / (count - 1f)
            paint.color = if (i / (count - 1f) <= at) Ui.TEXT else Ui.STROKE
            canvas.drawCircle(x, height / 2f, px(2.6f), paint)
        }
        val x = edge + room * at
        paint.color = Ui.BG
        canvas.drawCircle(x, height / 2f, px(13f + 2f * grow), paint)
        paint.color = Ui.TEXT
        canvas.drawCircle(x, height / 2f, px(10f + 2f * grow), paint)
        paint.color = Ui.RED
        canvas.drawCircle(x, height / 2f, px(3.5f), paint)
    }

    private fun set(new: Int) {
        val v = new.coerceIn(low, high)
        if (v == value) return
        value = v
        follow()
        onMove(v)
    }

    private fun setAt(x: Float) {
        val edge = px(14f)
        set(low + ((x - edge) / (width - 2 * edge) * (high - low)).roundToInt())
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                dragging = false
            }
            MotionEvent.ACTION_MOVE -> {
                // solo se arrastra en horizontal: así no se cambia al desplazar la pantalla
                val slop = ViewConfiguration.get(context).scaledTouchSlop
                if (!dragging && abs(event.x - downX) > slop && abs(event.x - downX) > abs(event.y - downY)) {
                    dragging = true
                    lift(true)
                    parent.requestDisallowInterceptTouchEvent(true)
                }
                if (dragging) setAt(event.x)
            }
            MotionEvent.ACTION_UP -> {
                setAt(event.x)
                if (dragging) lift(false)
                dragging = false
                follow()
                performClick()
            }
            MotionEvent.ACTION_CANCEL -> {
                if (dragging) lift(false)
                dragging = false
            }
        }
        return true
    }

    override fun performClick(): Boolean = super.performClick()

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = "android.widget.SeekBar"
        info.rangeInfo = AccessibilityNodeInfo.RangeInfo.obtain(
            AccessibilityNodeInfo.RangeInfo.RANGE_TYPE_INT, low.toFloat(), high.toFloat(), value.toFloat(),
        )
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD)
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD)
    }

    override fun performAccessibilityAction(action: Int, arguments: Bundle?): Boolean {
        val step = ((high - low) / 10).coerceAtLeast(1)
        return when (action) {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD -> { set(value + step); true }
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD -> { set(value - step); true }
            else -> super.performAccessibilityAction(action, arguments)
        }
    }
}

/** Interruptor propio. */
class Toggle(
    context: Context, start: Boolean, private val key: String = "", private val onChange: (Boolean) -> Unit,
) : View(context), Checkable {
    private var on = start
    private var progress = if (start) 1f else 0f
    private var animator: android.animation.ValueAnimator? = null
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        isClickable = true
        isFocusable = true
        // si la pantalla se redibujó, este interruptor arranca desde como estaba el anterior
        if (key.isNotEmpty() && Motion.previous(context, "toggle/$key", start) != null) {
            progress = if (start) 0f else 1f
            slide()
        }
    }

    private fun slide() {
        animator?.cancel()
        val to = if (on) 1f else 0f
        if (!Motion.on(context)) {
            progress = to
            invalidate()
            return
        }
        animator = Motion.run(progress, to, 300, curve = Motion.BOUNCE) {
            progress = it
            invalidate()
        }
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) =
        setMeasuredDimension(px(56f).toInt(), px(40f).toInt())

    override fun onDraw(canvas: Canvas) {
        val h = px(30f)
        val top = (height - h) / 2f
        val t = progress.coerceIn(0f, 1f)
        val argb = android.animation.ArgbEvaluator()
        paint.color = argb.evaluate(t, Ui.STROKE, Ui.RED) as Int
        canvas.drawRoundRect(RectF(px(2f), top, width - px(2f), top + h), h / 2f, h / 2f, paint)
        paint.color = argb.evaluate(t, Ui.DIM, 0xFFFFFFFF.toInt()) as Int
        val from = px(2f) + h / 2f
        val to = width - px(2f) - h / 2f
        canvas.drawCircle(from + (to - from) * progress, height / 2f, h / 2f - px(4f), paint)
    }

    override fun performClick(): Boolean {
        toggle()
        return super.performClick()
    }

    override fun isChecked() = on

    override fun setChecked(checked: Boolean) {
        if (checked == on) return
        on = checked
        slide()
        if (key.isNotEmpty()) Motion.previous(context, "toggle/$key", checked)
        onChange(on)
    }

    override fun toggle() = setChecked(!on)

    override fun onInitializeAccessibilityNodeInfo(info: AccessibilityNodeInfo) {
        super.onInitializeAccessibilityNodeInfo(info)
        info.className = "android.widget.Switch"
        info.isCheckable = true
        info.isChecked = on
    }

    companion object {
        /** fila con título, explicación e interruptor */
        fun row(
            ctx: Context, title: String, detail: String, start: Boolean, key: String = title,
            onChange: (Boolean) -> Unit,
        ): LinearLayout {
            val line = Ui.row(ctx).apply { minimumHeight = Ui.dp(ctx, 56) }
            val texts = Ui.column(ctx)
            texts.addView(Ui.text(ctx, title, 15f))
            if (detail.isNotEmpty()) texts.addView(Ui.text(ctx, detail, 12f, Ui.DIM))
            line.addView(texts, Ui.params(ctx, 0, end = 12, weight = 1f))
            val toggle = Toggle(ctx, start, key, onChange)
            toggle.contentDescription = title
            line.addView(toggle)
            line.setOnClickListener { toggle.toggle() }
            return line
        }
    }
}

/** Iconos de 7x7 puntos para la navegación. */
class DotIcon(context: Context, private val rows: List<String>, private var color: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** cambia de color con un pequeño rebote */
    fun show(new: Int) {
        val old = color
        color = new
        if (!Motion.on(context) || old == new) {
            invalidate()
            return
        }
        val argb = android.animation.ArgbEvaluator()
        Motion.run(0f, 1f, 320, curve = Motion.BOUNCE) {
            color = argb.evaluate(it.coerceIn(0f, 1f), old, new) as Int
            scaleX = 0.85f + 0.15f * it
            scaleY = scaleX
            invalidate()
        }
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) =
        setMeasuredDimension(px(21f).toInt(), px(21f).toInt())

    override fun onDraw(canvas: Canvas) {
        val step = width / 7f
        paint.color = color
        rows.forEachIndexed { y, row ->
            row.forEachIndexed { x, ch ->
                if (ch == '#') canvas.drawCircle((x + 0.5f) * step, (y + 0.5f) * step, step * 0.42f, paint)
            }
        }
    }

    companion object {
        val WIDGETS = listOf("###.###", "###.###", "###.###", ".......", "###.###", "###.###", "###.###")
        val MINE = listOf(".......", ".##.##.", "#######", "#######", ".#####.", "..###..", "...#...")
        val PLUGINS = listOf("..###..", "..###..", "#######", "###.###", "#######", "..###..", "..###..")
        val SETTINGS = listOf(".##....", "#######", ".##....", ".......", "....##.", "#######", "....##.")
    }
}

/** Círculo de color; null dibuja un arcoíris con un "+" para abrir el selector. */
class Swatch(context: Context, private val color: Int?, private val chosen: Boolean) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        layoutParams = LinearLayout.LayoutParams(px(44f).toInt(), px(44f).toInt())
        isSelected = chosen
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) =
        setMeasuredDimension(px(44f).toInt(), px(44f).toInt())

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val r = min(cx, cy)
        paint.style = Paint.Style.FILL
        if (color == null) {
            paint.color = 0xFF000000.toInt()
            paint.shader = SweepGradient(cx, cy, RAINBOW, null)
            canvas.drawCircle(cx, cy, r - px(1f), paint)
            paint.shader = null
            paint.color = Ui.BG
            canvas.drawCircle(cx, cy, r * 0.52f, paint)
            paint.color = Ui.TEXT
            canvas.drawRoundRect(RectF(cx - px(7f), cy - px(1.2f), cx + px(7f), cy + px(1.2f)), px(1f), px(1f), paint)
            canvas.drawRoundRect(RectF(cx - px(1.2f), cy - px(7f), cx + px(1.2f), cy + px(7f)), px(1f), px(1f), paint)
            return
        }
        paint.color = color
        canvas.drawCircle(cx, cy, if (chosen) r - px(6f) else r - px(3f), paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = px(if (chosen) 2.5f else 1f)
        paint.color = if (chosen) Ui.TEXT else 0x33FFFFFF
        canvas.drawCircle(cx, cy, if (chosen) r - px(1.5f) else r - px(3f), paint)
    }

    companion object {
        val RAINBOW = intArrayOf(
            0xFFFF3B30.toInt(), 0xFFFFCC00.toInt(), 0xFF34C759.toInt(), 0xFF32ADE6.toInt(),
            0xFF5856D6.toInt(), 0xFFFF2D92.toInt(), 0xFFFF3B30.toInt(),
        )
    }
}

/** Fondo de la vista previa: degradado con trama de puntos, para apreciar la transparencia. */
class Stage(context: Context) : android.widget.FrameLayout(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    var look = 0
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }
    private var wave = -1f
    private var waving: android.animation.ValueAnimator? = null

    /** una onda de puntos recorre el fondo desde el centro */
    fun pulse() {
        if (!Motion.full(context)) return
        waving?.cancel()
        waving = Motion.run(0f, 1f, 700, curve = android.view.animation.LinearInterpolator()) {
            wave = if (it >= 1f) -1f else it
            invalidate()
        }
    }

    init {
        setWillNotDraw(false)
    }

    override fun onDraw(canvas: Canvas) {
        val colors = LOOKS[look.mod(LOOKS.size)]
        val box = RectF(0f, 0f, width.toFloat(), height.toFloat())
        paint.color = 0xFF000000.toInt()
        paint.shader = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), colors, null, Shader.TileMode.CLAMP)
        canvas.drawRoundRect(box, px(30f), px(30f), paint)
        paint.shader = null
        paint.color = if (look.mod(LOOKS.size) == 2) 0x22000000 else 0x1CFFFFFF
        val step = px(14f)
        var y = step
        while (y < height - step / 2) {
            var x = step
            while (x < width - step / 2) {
                var r = px(1.1f)
                if (wave >= 0f) {
                    val d = Math.hypot((x - width / 2f).toDouble(), (y - height / 2f).toDouble()).toFloat() /
                        Math.hypot(width / 2.0, height / 2.0).toFloat()
                    val k = 1f - min(1f, Math.abs(d - wave * 1.3f) * 5f)
                    r += px(1.6f) * k
                }
                canvas.drawCircle(x, y, r, paint)
                x += step
            }
            y += step
        }
    }

    companion object {
        val LOOKS = listOf(
            intArrayOf(0xFF223049.toInt(), 0xFF47304F.toInt(), 0xFF1B3838.toInt()),
            intArrayOf(0xFF0B0B0E.toInt(), 0xFF15151A.toInt()),
            intArrayOf(0xFFDADDE6.toInt(), 0xFFB9C4D6.toInt()),
        )
    }
}
