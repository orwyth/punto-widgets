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
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        isFocusable = true
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) =
        setMeasuredDimension(MeasureSpec.getSize(widthSpec), px(44f).toInt())

    override fun onDraw(canvas: Canvas) {
        val edge = px(14f)
        val room = width - 2 * edge
        val count = (room / px(9f)).toInt().coerceIn(10, 48)
        val at = (value - low) / (high - low).toFloat()
        for (i in 0 until count) {
            val x = edge + room * i / (count - 1f)
            paint.color = if (i / (count - 1f) <= at) Ui.TEXT else Ui.STROKE
            canvas.drawCircle(x, height / 2f, px(2.6f), paint)
        }
        val x = edge + room * at
        paint.color = Ui.BG
        canvas.drawCircle(x, height / 2f, px(13f), paint)
        paint.color = Ui.TEXT
        canvas.drawCircle(x, height / 2f, px(10f), paint)
        paint.color = Ui.RED
        canvas.drawCircle(x, height / 2f, px(3.5f), paint)
    }

    private fun set(new: Int) {
        val v = new.coerceIn(low, high)
        if (v == value) return
        value = v
        invalidate()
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
                    parent.requestDisallowInterceptTouchEvent(true)
                }
                if (dragging) setAt(event.x)
            }
            MotionEvent.ACTION_UP -> {
                setAt(event.x)
                performClick()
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
class Toggle(context: Context, start: Boolean, private val onChange: (Boolean) -> Unit) : View(context), Checkable {
    private var on = start
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        isClickable = true
        isFocusable = true
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) =
        setMeasuredDimension(px(56f).toInt(), px(40f).toInt())

    override fun onDraw(canvas: Canvas) {
        val h = px(30f)
        val top = (height - h) / 2f
        paint.color = if (on) Ui.RED else Ui.STROKE
        canvas.drawRoundRect(RectF(px(2f), top, width - px(2f), top + h), h / 2f, h / 2f, paint)
        paint.color = if (on) 0xFFFFFFFF.toInt() else Ui.DIM
        canvas.drawCircle(if (on) width - px(2f) - h / 2f else px(2f) + h / 2f, height / 2f, h / 2f - px(4f), paint)
    }

    override fun performClick(): Boolean {
        toggle()
        return super.performClick()
    }

    override fun isChecked() = on

    override fun setChecked(checked: Boolean) {
        if (checked == on) return
        on = checked
        invalidate()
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
        fun row(ctx: Context, title: String, detail: String, start: Boolean, onChange: (Boolean) -> Unit): LinearLayout {
            val line = Ui.row(ctx).apply { minimumHeight = Ui.dp(ctx, 56) }
            val texts = Ui.column(ctx)
            texts.addView(Ui.text(ctx, title, 15f))
            if (detail.isNotEmpty()) texts.addView(Ui.text(ctx, detail, 12f, Ui.DIM))
            line.addView(texts, Ui.params(ctx, 0, end = 12, weight = 1f))
            val toggle = Toggle(ctx, start, onChange)
            toggle.contentDescription = title
            line.addView(toggle)
            line.setOnClickListener { toggle.toggle() }
            return line
        }
    }
}

/** Iconos de 7x7 puntos para la navegación. */
class DotIcon(context: Context, private val rows: List<String>, private val color: Int) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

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
            field = value
            invalidate()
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
                canvas.drawCircle(x, y, px(1.1f), paint)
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
