package pe.punto.widgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/** Ejecuta en el motor real los ejemplos incluidos y los de las guías. Se ejecuta desde la carpeta app/. */
class PluginTest {
    private val sizes = listOf(170 to 170, 340 to 170, 340 to 80, 170 to 80, 110 to 220, 80 to 80)

    private val theme = mapOf(
        "fg" to "#FFF2F2F2", "dim" to "#9EF2F2F2", "off" to "#26F2F2F2", "accent" to "#FFD71921",
        "bg" to "#FF101012", "plate" to "#FF1C1C20",
    )

    /** lo que llega sin ningún permiso */
    private val time: Map<String, Any> = mapOf(
        "hora" to "20", "minuto" to "47", "ampm" to "PM", "dia" to "01", "diaDelMes" to 1, "mes" to "12",
        "año" to 2026, "diaSemana" to "MIÉRCOLES", "diaSemanaCorto" to "MIÉ", "mesNombre" to "DICIEMBRE",
        "mesCorto" to "DIC", "diasDelMes" to 31, "diaDelAño" to 335, "diasDelAño" to 365, "semana" to 48,
        "porcentajeDia" to 86, "porcentajeAño" to 92, "ciudad" to "Ciudad de México",
    )

    private val everything: Map<String, Any> = time + mapOf(
        "bateria" to 76, "cargando" to "", "cancion" to "Una canción con un nombre bastante largo",
        "artista" to "Artista", "progresoMusica" to 40, "audifonos" to "MIS AUDÍFONOS", "audifonosBateria" to 80,
    )

    private val measure: Measure = { text, size, _, _ -> text.length * size * 0.5f }

    private fun draw(
        source: String, w: Int = 170, h: Int = 170, layout: Int = 0,
        data: Map<String, Any> = everything, own: Boolean = false,
    ) = JsEngine.draw(source, w, h, layout, data, theme, 26f, own, measure)

    private fun parse(source: String) = PluginRules.parseCode(JsEngine.meta(source), source)

    private fun ops(drawing: Drawing) = drawing.commands.map { (it as Map<*, *>)["op"] }

    private fun plugin(body: String, extra: String = "") =
        "export default {\n id: 'prueba.motor', name: 'Prueba', $extra\n script: (w, data, theme) => {\n $body\n }\n}"

    private fun error(source: String): PluginError {
        try {
            draw(source)
        } catch (e: PluginError) {
            return e
        }
        throw AssertionError("debía fallar: $source")
    }

    /** en todos los tamaños y distribuciones, con y sin datos protegidos */
    private fun works(name: String, source: String) {
        try {
            val plugin = parse(source)
            val backgrounds = if (plugin.ownBackground) listOf(true, false) else listOf(false)
            for ((w, h) in sizes) for (layout in 0..plugin.layouts.size) {
                for (data in listOf(everything, time)) for (own in backgrounds) {
                    val drawing = draw(source, w, h, layout, data, own)
                    assertTrue("$name no dibujó nada en ${w}x$h", drawing.commands.isNotEmpty())
                    assertTrue("$name: ${drawing.logs}", drawing.logs.none { "no hace nada" in it })
                }
            }
        } catch (e: PluginError) {
            fail("$name: ${e.message}")
        }
    }

    private fun examples(file: String) = Regex("```js\\n([\\s\\S]*?)```").findAll(File(file).readText())
        .map { it.groupValues[1] }.filter { "export default" in it }.toList()

    @Test
    fun ejemplosDeLasGuias() {
        for (file in listOf("../PLUGINS.md", "src/main/assets/guia-ia.md")) {
            val found = examples(file)
            assertTrue("$file no tiene ejemplos", found.isNotEmpty())
            found.forEachIndexed { i, source -> works("$file, ejemplo ${i + 1}", source) }
        }
    }

    @Test
    fun pluginsIncluidos() {
        val files = File("src/main/assets/plugins").listFiles().orEmpty().filter { it.extension == "js" } +
            File("../ejemplos").listFiles().orEmpty().filter { it.extension == "js" } +
            File("src/main/assets/plantilla.js")
        assertTrue(files.size >= 4)
        files.forEach { works(it.name, it.readText()) }
    }

    @Test
    fun fondoPropio() {
        val body = "w.fill(['#111111', '#222222']); w.border('#FFFFFF'); w.rect(0, 0, 1, 1);" +
            "console.log(w.ownBackground, w.radius);"
        val source = plugin(body, "background: 'plugin',")
        assertTrue(parse(source).ownBackground)
        val on = draw(source, own = true)
        assertEquals(listOf("fill", "border", "rect"), ops(on))
        assertEquals(listOf("true 26"), on.logs)
        assertEquals(listOf("#FFFFFF"), (on.commands[1] as Map<*, *>)["colors"])
        // apagado por la persona: el plugin se entera y la app ignora esas órdenes al pintar
        assertEquals(listOf("false 26"), draw(source, own = false).logs)

        val plain = draw(plugin(body))
        assertEquals(listOf("rect"), ops(plain))
        assertEquals(1, plain.logs.count { "no hace nada" in it })
    }

    @Test
    fun fondoDesconocido() {
        try {
            parse(plugin("", "background: 'otro',"))
            fail("debía rechazarlo")
        } catch (e: PluginError) {
            assertTrue(e.message.orEmpty(), "background" in e.message.orEmpty())
        }
    }

    @Test
    fun medirTexto() {
        val body = "console.log(w.measure('abcd', { size: 10 }), w.measure('ab'), w.measure(1234, { size: 10 }));"
        assertEquals(listOf("20 14 20"), draw(plugin(body)).logs)
    }

    @Test
    fun mensajes() {
        val drawing = draw(plugin("console.log('a', { b: 1 }, [1, 2]); console.warn('c'); console.error('d');"))
        assertEquals(listOf("a {\"b\":1} [1,2]", "aviso: c", "error: d"), drawing.logs)
        val many = draw(plugin("for (var i = 0; i < 100; i++) console.log(i);"))
        assertEquals(30, many.logs.size)
    }

    @Test
    fun errorConservaMensajes() {
        val failure = error(plugin("console.log('antes');\n var x = null; x.y();"))
        assertEquals(listOf("antes"), failure.logs)
        assertTrue(failure.message.orEmpty(), failure.message.orEmpty().startsWith("Línea"))
    }

    @Test
    fun aislamiento() {
        error(plugin("java.lang.System.exit(0);"))
        error(plugin("Packages.java.io.File('/');"))
        val endless = error(plugin("while (true) {}"))
        assertTrue(endless.message.orEmpty(), "tarda" in endless.message.orEmpty())
        // después de un bloqueo el motor sigue funcionando
        assertEquals(listOf("rect"), ops(draw(plugin("w.rect(0, 0, 1, 1);"))))
    }

    /** deja anotado qué partes de JavaScript admite el motor, para que la guía no se equivoque */
    @Test
    fun javascriptAdmitido() {
        val probes = linkedMapOf(
            "let en bucle" to "var f = []; for (let i = 0; i < 3; i++) f.push(i); return f.join('') === '012';",
            "funciones flecha y plantillas" to "var f = x => `n\${x}`; return f(1) === 'n1';",
            "map, filter y JSON" to "return JSON.stringify([1, 2, 3].map(x => x * 2).filter(x => x > 2)) === '[4,6]';",
            "const en bucle" to "var f = []; for (var i = 0; i < 3; i++) { const y = i * 2; f.push(y); } return f.join() === '0,2,4';",
            "desestructurar parámetros" to "var g = ({ a, b }) => a + b; return g({ a: 1, b: 2 }) === 3;",
            "desestructurar variables" to "var [a, b] = [1, 2]; var { c } = { c: 3 }; return a + b + c === 6;",
            "propiedad abreviada" to "var a = 1; var o = { a }; return o.a === 1;",
            "método abreviado" to "var o = { f() { return 2; } }; return o.f() === 2;",
            "for of" to "var t = 0; for (var v of [1, 2, 3]) t += v; return t === 6;",
            "spread" to "var a = [1, 2]; return Math.max(...a) === 2;",
            "parámetros rest" to "var f = function (...n) { return n.length; }; return f(1, 2) === 2;",
            "valores por defecto" to "var f = function (a = 4) { return a; }; return f() === 4;",
            "class" to "class A { f() { return 1; } } return new A().f() === 1;",
            "async" to "var f = async function () { return 1; }; return true;",
            "?." to "var o; return o?.a === undefined;",
            "??" to "var o; return (o ?? 5) === 5;",
            "padStart" to "return '5'.padStart(2, '0') === '05';",
            "includes" to "return [1, 2].includes(2) && 'abc'.includes('b');",
            "find" to "return [1, 2, 3].find(x => x > 1) === 2;",
            "Object.entries" to "return Object.entries({ a: 1 }).length === 1;",
        )
        val results = probes.mapValues { (_, body) ->
            try {
                draw(plugin("var ok = (function () { $body })(); console.log(ok ? 'si' : 'no');")).logs == listOf("si")
            } catch (e: PluginError) {
                false
            }
        }
        File("build").mkdirs()
        File("build/rhino-probe.txt").writeText(
            results.entries.joinToString("\n") { (name, ok) -> "${if (ok) "SÍ" else "NO"}  $name" },
        )
        // la guía promete estas
        for (name in listOf("let en bucle", "funciones flecha y plantillas", "map, filter y JSON")) {
            assertTrue(name, results.getValue(name))
        }
    }
}
