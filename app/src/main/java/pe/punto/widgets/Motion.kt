package pe.punto.widgets

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.StateListAnimator
import android.animation.TimeInterpolator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.PathInterpolator
import android.widget.LinearLayout
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.min

/** Animaciones de la app. Todas terminan solas y respetan el ajuste de la persona y el del teléfono. */
object Motion {
    enum class Level(val title: String, val detail: String) {
        FULL("Completas", "Entradas en cascada, títulos que se encienden punto por punto y efectos en la vista previa."),
        SOFT("Sutiles", "Solo transiciones suaves y respuesta al tocar."),
        NONE("Ninguna", "Todo cambia al instante."),
    }

    /** arranca rápido y llega suave */
    val EASE: TimeInterpolator = PathInterpolator(0.2f, 0f, 0f, 1f)

    /** se pasa un poco y vuelve */
    val BOUNCE: TimeInterpolator = OvershootInterpolator(2.2f)

    private const val KEY = "animaciones"

    /** lo que eligió la persona en Ajustes */
    fun chosen(ctx: Context): Level = Level.values().getOrElse(Store.prefs(ctx).getInt(KEY, 0)) { Level.FULL }

    fun choose(ctx: Context, level: Level) = Store.prefs(ctx).edit().putInt(KEY, level.ordinal).apply()

    /** lo que se aplica de verdad: si el teléfono quita las animaciones, no hay ninguna */
    fun level(ctx: Context): Level = if (ValueAnimator.areAnimatorsEnabled()) chosen(ctx) else Level.NONE

    fun on(ctx: Context) = level(ctx) != Level.NONE

    fun full(ctx: Context) = level(ctx) == Level.FULL

    // ---------- memoria entre redibujos
    private val memory = HashMap<String, Any>()

    private fun scope(ctx: Context) = "${System.identityHashCode(ctx)}/"

    /**
     * Anota [now] y devuelve el valor anterior de [key] en esta pantalla, solo si era distinto.
     * Así una pieza recién creada puede animarse desde como estaba la que reemplaza.
     */
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> previous(ctx: Context, key: String, now: T): T? {
        val old = memory.put(scope(ctx) + key, now)
        return if (old != null && old != now) old as T else null
    }

    fun forget(ctx: Context) {
        val prefix = scope(ctx)
        memory.keys.removeAll { it.startsWith(prefix) }
    }

    // ---------- efectos
    /** un valor que avanza de [from] a [to] y avisa en cada cuadro */
    fun run(
        from: Float, to: Float, time: Long, delay: Long = 0, curve: TimeInterpolator = EASE,
        onValue: (Float) -> Unit,
    ): ValueAnimator = ValueAnimator.ofFloat(from, to).apply {
        duration = time
        startDelay = delay
        interpolator = curve
        addUpdateListener { onValue(it.animatedValue as Float) }
        start()
    }

    /** el elemento se hunde al tocarlo y rebota al soltarlo */
    fun press(view: View, depth: Float = 0.95f) {
        if (!on(view.context)) return
        fun scale(value: Float, time: Long, curve: TimeInterpolator) = ObjectAnimator.ofPropertyValuesHolder(
            view, PropertyValuesHolder.ofFloat(View.SCALE_X, value), PropertyValuesHolder.ofFloat(View.SCALE_Y, value),
        ).apply {
            duration = time
            interpolator = curve
        }
        view.stateListAnimator = StateListAnimator().apply {
            addState(intArrayOf(android.R.attr.state_pressed), scale(depth, 90, EASE))
            addState(intArrayOf(), scale(1f, 260, BOUNCE))
        }
    }

    /** las piezas aparecen; con animaciones completas suben una detrás de otra (o llegan de lado, [dx] en dp) */
    fun enter(views: List<View>, dx: Int = 0, rise: Int = 22, delay: Long = 0) {
        val ctx = views.firstOrNull()?.context ?: return
        if (!on(ctx)) return
        val full = full(ctx)
        views.forEachIndexed { i, view ->
            view.alpha = 0f
            view.translationX = if (full) Ui.dp(ctx, dx).toFloat() else 0f
            view.translationY = if (full && dx == 0) Ui.dp(ctx, rise).toFloat() else 0f
            view.animate().alpha(1f).translationX(0f).translationY(0f)
                .setStartDelay(if (full) delay + min(i, 9) * 38L else 0L)
                .setDuration(if (full) 380L else 180L).setInterpolator(EASE)
        }
    }

    /** la pieza recién elegida salta a su sitio */
    fun pop(view: View) {
        if (!on(view.context)) return
        view.scaleX = 0.82f
        view.scaleY = 0.82f
        view.alpha = 0.4f
        view.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(320).setInterpolator(BOUNCE)
    }

    /** sacudida para señalar un error */
    fun shake(view: View) {
        if (!full(view.context)) return
        val step = Ui.dp(view.context, 8).toFloat()
        ObjectAnimator.ofFloat(view, View.TRANSLATION_X, 0f, -step, step, -step * 0.6f, step * 0.4f, 0f)
            .setDuration(380).start()
    }

    /** transición al abrir y cerrar una pantalla; se llama en su onCreate */
    fun screen(activity: Activity) {
        if (!on(activity)) return
        if (Build.VERSION.SDK_INT >= 34) {
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_OPEN, R.anim.screen_in, R.anim.screen_behind_out)
            activity.overrideActivityTransition(Activity.OVERRIDE_TRANSITION_CLOSE, R.anim.screen_behind_in, R.anim.screen_out)
        } else {
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(R.anim.screen_in, R.anim.screen_behind_out)
        }
    }

    /** en Android 13 o anterior la salida se pide al cerrar */
    fun leave(activity: Activity) {
        if (Build.VERSION.SDK_INT < 34 && on(activity)) {
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(R.anim.screen_behind_in, R.anim.screen_out)
        }
    }
}

fun ViewGroup.pieces(): List<View> = (0 until childCount).map { getChildAt(it) }

/** Texto en matriz de puntos que puede encenderse punto por punto. [pitch] en dp entre puntos. */
class DotText(context: Context, value: String, pitch: Float, private val color: Int = Ui.TEXT) : View(context) {
    private val text = value.uppercase()
    private val step = pitch * resources.displayMetrics.density
    private val columns = Faces.columns(text)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val off = Style().off
    private var progress = 1f
    private var animator: ValueAnimator? = null

    init {
        contentDescription = value
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) = setMeasuredDimension(
        resolveSize(ceil(columns * step).toInt(), widthSpec), resolveSize(ceil(7 * step).toInt(), heightSpec),
    )

    /** cada punto prende en rojo, de izquierda a derecha y con algo de azar, y luego toma su color */
    fun play(delay: Long = 0) {
        if (!Motion.full(context)) return
        animator?.cancel()
        progress = 0f
        animator = Motion.run(0f, 1f, 750, delay, LinearInterpolator()) {
            progress = it
            invalidate()
        }.apply {
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    android.util.Log.d("Punto", "efecto: título $text")
                }
            })
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        var x = (width - columns * step) / 2f
        val y = (height - 7 * step) / 2f
        var column = 0
        for (ch in text) {
            val glyph = Glyphs.of(ch) ?: continue
            for (row in 0 until 7) for (col in glyph[row].indices) {
                val cx = x + (col + 0.5f) * step
                val cy = y + (row + 0.5f) * step
                paint.color = off
                canvas.drawCircle(cx, cy, step * 0.36f, paint)
                if (glyph[row][col] != '#') continue
                val noise = ((column + col) * 73 + row * 151) % 97 / 97f
                val age = (progress - 0.6f * (column + col) / columns - 0.25f * noise) / 0.15f
                if (age < 0f && progress < 1f) continue
                val young = if (progress < 1f) (1f - age).coerceIn(0f, 1f) else 0f
                paint.color = blend(color, Ui.RED, young)
                canvas.drawCircle(cx, cy, step * (0.36f + 0.16f * young), paint)
            }
            x += (glyph[0].length + 1) * step
            column += glyph[0].length + 1
        }
    }

    private fun blend(from: Int, to: Int, t: Float) = android.animation.ArgbEvaluator().evaluate(t, from, to) as Int

    override fun onDetachedFromWindow() {
        animator?.cancel()
        progress = 1f
        super.onDetachedFromWindow()
    }
}

/** Fila con un indicador, pintado por [mark], que se desliza hasta la opción elegida. */
class SlideBar(context: Context, private val mark: (Canvas, RectF, Paint) -> Unit) : LinearLayout(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val area = RectF()
    private var target = -1
    private var position = 0f
    private var animator: ValueAnimator? = null

    init {
        orientation = HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        setWillNotDraw(false)
    }

    fun select(index: Int) {
        if (index == target) return
        val first = target < 0
        target = index
        animator?.cancel()
        if (first || !Motion.on(context)) {
            position = index.toFloat()
            invalidate()
            return
        }
        animator = Motion.run(position, index.toFloat(), 340) {
            position = it
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        if (target < 0 || childCount == 0) return
        val a = getChildAt(floor(position).toInt().coerceIn(0, childCount - 1))
        val b = getChildAt(ceil(position).toInt().coerceIn(0, childCount - 1))
        val t = position - floor(position)
        fun mix(from: Int, to: Int) = from + (to - from) * t
        area.set(mix(a.left, b.left), mix(a.top, b.top), mix(a.right, b.right), mix(a.bottom, b.bottom))
        mark(canvas, area, paint)
    }
}
