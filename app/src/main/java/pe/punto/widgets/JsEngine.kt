package pe.punto.widgets

import org.mozilla.javascript.Context
import org.mozilla.javascript.ContextFactory
import org.mozilla.javascript.Function
import org.mozilla.javascript.NativeArray
import org.mozilla.javascript.RhinoException
import org.mozilla.javascript.Scriptable
import org.mozilla.javascript.ScriptableObject
import org.mozilla.javascript.Undefined
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.ThreadFactory
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * Ejecuta plugins de JavaScript aislados: sin acceso a Java, archivos ni red, con límite de tiempo.
 * El código no dibuja directamente: genera una lista de órdenes que la app valida y pinta.
 */
object JsEngine {
    private const val LIMIT_MS = 700L

    private class Stop : Error("tiempo agotado")

    private val deadline = ThreadLocal<Long>()

    private val factory = object : ContextFactory() {
        override fun makeContext(): Context {
            val cx = super.makeContext()
            cx.optimizationLevel = -1                // intérprete: Android no admite bytecode generado
            cx.languageVersion = Context.VERSION_ES6
            cx.instructionObserverThreshold = 5_000
            cx.maximumInterpreterStackDepth = 400
            cx.setClassShutter { false }             // ninguna clase de Java es visible
            return cx
        }

        override fun observeInstructionCount(cx: Context, instructionCount: Int) {
            val end = deadline.get()
            if (end != null && System.nanoTime() > end) throw Stop()
        }
    }

    private var worker = newWorker()

    private fun newWorker() = Executors.newSingleThreadExecutor(ThreadFactory { task ->
        Thread(null, task, "plugin", 1024L * 1024L).apply { isDaemon = true }
    })

    private val EXPORT = Regex("(?m)^[ \\t]*export[ \\t]+default[ \\t]*")

    /** API que ven los plugins. Cada método anota una orden de dibujo. */
    private val PRELUDE = """
        var __c = [];
        function __add(op, base, extra) {
            if (__c.length >= 1500) throw new Error('demasiadas órdenes de dibujo (máximo 1500)');
            var o = { op: op }, k;
            for (k in base) o[k] = base[k];
            if (extra) for (k in extra) if (!(k in o)) o[k] = extra[k];
            __c.push(o);
        }
        var __widget = {
            width: 0, height: 0,
            rect: function (x, y, w, h, s) { __add('rect', { x: x, y: y, w: w, h: h }, s); },
            circle: function (x, y, r, s) { __add('circle', { x: x, y: y, r: r }, s); },
            line: function (x1, y1, x2, y2, s) { __add('line', { x: x1, y: y1, x2: x2, y2: y2 }, s); },
            arc: function (x, y, r, start, sweep, s) { __add('arc', { x: x, y: y, r: r, start: start, sweep: sweep }, s); },
            path: function (points, s) { __add('path', { points: points }, s); },
            gradient: function (x, y, w, h, colors, s) { __add('gradient', { x: x, y: y, w: w, h: h, colors: colors }, s); },
            text: function (value, x, y, s) { __add('text', { text: String(value), x: x, y: y }, s); },
            dots: function (value, x, y, w, h, s) { __add('dots', { text: String(value), x: x, y: y, w: w, h: h }, s); },
            matrix: function (rows, x, y, w, h, s) { __add('matrix', { rows: rows, x: x, y: y, w: w, h: h }, s); },
            ring: function (x, y, r, percent, s) { __add('ring', { x: x, y: y, r: r, percent: percent }, s); },
            earbuds: function (x, y, w, h, s) { __add('earbuds', { x: x, y: y, w: w, h: h }, s); }
        };
    """

    private fun <T> run(block: (Context, Scriptable) -> T): T {
        val task = worker.submit(Callable {
            deadline.remove()
            val cx = factory.enterContext()
            try {
                val scope = cx.initSafeStandardObjects()
                cx.evaluateString(scope, PRELUDE, "api", 1, null)
                // el límite cuenta desde aquí: preparar el motor la primera vez puede tardar
                deadline.set(System.nanoTime() + LIMIT_MS * 1_000_000)
                block(cx, scope)
            } finally {
                Context.exit()
            }
        })
        return try {
            task.get(LIMIT_MS * 6, TimeUnit.MILLISECONDS)
        } catch (e: TimeoutException) {
            task.cancel(true)
            worker.shutdownNow()
            worker = newWorker()
            throw PluginError("El código tarda demasiado")
        } catch (e: ExecutionException) {
            throw PluginError(describe(e.cause ?: e))
        }
    }

    private fun describe(e: Throwable): String = when (e) {
        is PluginError -> e.message.orEmpty()
        is Stop -> "El código tarda demasiado (¿un bucle sin fin?)"
        is RhinoException -> "Línea ${e.lineNumber()}: ${e.details()}"
        is StackOverflowError -> "Demasiadas llamadas anidadas"
        is OutOfMemoryError -> "El código usa demasiada memoria"
        else -> e.javaClass.simpleName + ": " + e.message
    }

    private fun load(cx: Context, scope: Scriptable, source: String): Scriptable {
        val match = EXPORT.find(source) ?: throw PluginError("Falta \"export default { ... }\"")
        val code = source.replaceRange(match.range, "var __plugin = ")
        cx.evaluateString(scope, code, "plugin", 1, null)
        val plugin = ScriptableObject.getProperty(scope, "__plugin") as? Scriptable
            ?: throw PluginError("export default debe ser un objeto")
        if (ScriptableObject.getProperty(plugin, "script") !is Function) {
            throw PluginError("Falta la función \"script\"")
        }
        return plugin
    }

    private val META = listOf("id", "name", "author", "version", "description", "permissions", "tap", "layouts", "category")

    /** los datos declarados por el plugin (todo menos la función) */
    fun meta(source: String): Map<String, Any?> = run { cx, scope ->
        val plugin = load(cx, scope, source)
        META.filter { ScriptableObject.hasProperty(plugin, it) }
            .associateWith { plain(ScriptableObject.getProperty(plugin, it), 0) }
    }

    /** llama a script(widget, data, theme) y devuelve las órdenes de dibujo */
    fun draw(
        source: String, width: Int, height: Int, layout: Int,
        data: Map<String, Any>, theme: Map<String, String>,
    ): List<Any?> = run { cx, scope ->
        val plugin = load(cx, scope, source)
        val widget = ScriptableObject.getProperty(scope, "__widget") as Scriptable
        ScriptableObject.putProperty(widget, "width", width)
        ScriptableObject.putProperty(widget, "height", height)
        ScriptableObject.putProperty(widget, "layout", layout)
        fun js(map: Map<String, Any>): Scriptable {
            val o = cx.newObject(scope)
            for ((key, value) in map) ScriptableObject.putProperty(o, key, value)
            return o
        }
        val script = ScriptableObject.getProperty(plugin, "script") as Function
        script.call(cx, scope, plugin, arrayOf<Any>(widget, js(data), js(theme)))
        plain(ScriptableObject.getProperty(scope, "__c"), 0) as? List<Any?> ?: emptyList()
    }

    /** convierte valores de JavaScript a tipos simples, con límites */
    private fun plain(value: Any?, depth: Int): Any? {
        if (depth > 5) throw PluginError("datos demasiado anidados")
        return when (value) {
            null, is Undefined, Scriptable.NOT_FOUND -> null
            is CharSequence -> value.toString().take(300)
            is Number -> value.toDouble()
            is Boolean -> value
            is NativeArray -> {
                if (value.length > 1500) throw PluginError("lista demasiado larga")
                (0 until value.length.toInt()).map { plain(ScriptableObject.getProperty(value, it), depth + 1) }
            }
            is Function -> null
            is Scriptable -> value.ids.take(40).associate { key ->
                val item = if (key is Int) ScriptableObject.getProperty(value, key)
                else ScriptableObject.getProperty(value, key.toString())
                key.toString() to plain(item, depth + 1)
            }
            else -> null
        }
    }
}
