package pe.punto.widgets

/** Un plugin es solo datos: describe un diseño. No ejecuta código ni usa Internet. Guía: PLUGINS.md */
enum class Permission(val key: String, val title: String, val detail: String) {
    BATTERY("bateria", "Batería", "Nivel de batería y si está cargando"),
    MUSIC("musica", "Música", "Título, artista y avance de lo que suena"),
    EARBUDS("auriculares", "Auriculares", "Nombre y batería de los auriculares conectados"),
    CALENDAR("calendario", "Calendario", "Título y hora de tu próximo evento (pide además el permiso de Android)"),
    STORAGE("almacenamiento", "Almacenamiento y memoria", "Espacio libre del teléfono y memoria en uso"),
    NOTIFICATIONS("notificaciones", "Notificaciones", "Cuántas hay; nunca su contenido (usa el acceso de Música)"),
    STEPS("pasos", "Pasos", "Pasos de hoy (pide además el permiso de Android)"),
}

class Element(
    val type: String, val x: Float, val y: Float, val w: Float, val h: Float,
    val text: String, val value: String, val total: String, val color: String, val current: String,
    val align: Align, val bold: Boolean, val count: Int, val rows: List<String>,
)

class Design(val minRatio: Float, val elements: List<Element>, val name: String)

class Plugin(
    val id: String, val name: String, val author: String, val version: Int, val description: String,
    val permissions: Set<Permission>, val tap: String, val designs: List<Design>,
    val code: String? = null,                 // plugin de JavaScript
    val layouts: List<String> = emptyList(),  // formas que se pueden forzar
    val ownBackground: Boolean = false,       // pinta su propio fondo y borde
) {
    /**
     * [forced] 1..n elige un diseño; 0 usa el pensado para la proporción ancho/alto más cercana por debajo
     */
    fun designFor(ratio: Float, forced: Int = 0): Design = designs.getOrNull(forced - 1)
        ?: designs.filter { it.minRatio <= ratio }.maxByOrNull { it.minRatio }
        ?: designs.minByOrNull { it.minRatio }!!
}

/** [logs] son los mensajes que el plugin escribió antes de fallar */
class PluginError(message: String, val logs: List<String> = emptyList()) : Exception(message)

object PluginRules {
    const val MAX_BYTES = 64 * 1024
    private const val MAX_DESIGNS = 6
    private const val MAX_ELEMENTS = 60
    private const val MAX_MATRIX = 32

    val TYPES = setOf("puntos", "texto", "barra", "anillo", "rejilla", "punto", "matriz", "icono")
    val COLORS = setOf("texto", "tenue", "apagado", "acento")
    val TAPS = setOf("nada", "reloj", "calendario", "bluetooth", "bateria")
    val ICONS = setOf("auriculares")

    /** variable -> permiso que necesita (null = libre) */
    val VARIABLES: Map<String, Permission?> = listOf(
        "hora", "minuto", "ampm", "dia", "mes", "año", "diaSemana", "diaSemanaCorto", "mesNombre",
        "mesCorto", "diaDelMes", "diasDelMes", "diaDelAño", "diasDelAño", "semana", "porcentajeDia",
        "porcentajeAño", "ciudad",
    ).associateWith<String, Permission?> { null } + mapOf(
        "bateria" to Permission.BATTERY, "cargando" to Permission.BATTERY,
        "cancion" to Permission.MUSIC, "artista" to Permission.MUSIC, "progresoMusica" to Permission.MUSIC,
        "audifonos" to Permission.EARBUDS, "audifonosBateria" to Permission.EARBUDS,
        "evento" to Permission.CALENDAR, "eventoHora" to Permission.CALENDAR, "eventoDia" to Permission.CALENDAR,
        "eventosHoy" to Permission.CALENDAR,
        "almacenamientoLibre" to Permission.STORAGE, "almacenamientoTotal" to Permission.STORAGE,
        "almacenamientoUso" to Permission.STORAGE, "memoriaLibre" to Permission.STORAGE,
        "memoriaUso" to Permission.STORAGE,
        "notificaciones" to Permission.NOTIFICATIONS, "pasos" to Permission.STEPS,
    )

    private val ID = Regex("[a-z0-9][a-z0-9_.-]{2,59}")
    val VARIABLE = Regex("\\{([^{}]*)\\}")

    /** sustituye {variable}; lo que no esté disponible se muestra como -- */
    fun resolve(template: String, values: Map<String, String>): String =
        VARIABLE.replace(template) { values[it.groupValues[1]] ?: "--" }

    private fun fail(message: String): Nothing = throw PluginError(message)

    private fun Map<*, *>.text(key: String, default: String? = null, max: Int = 80): String {
        val v = this[key] ?: default ?: fail("Falta \"$key\"")
        if (v !is String && v !is Number) fail("\"$key\" debe ser texto")
        val s = v.toString()
        if (s.length > max) fail("\"$key\" es demasiado largo (máximo $max)")
        return s
    }

    private fun Map<*, *>.number(key: String, default: Float? = null): Float {
        val v = this[key] ?: return default ?: fail("Falta \"$key\"")
        return (v as? Number)?.toFloat()?.takeIf { it.isFinite() } ?: fail("\"$key\" debe ser un número")
    }

    private fun Map<*, *>.list(key: String): List<*> = this[key] as? List<*> ?: fail("\"$key\" debe ser una lista")

    private fun identity(id: String, name: String) {
        if (!ID.matches(id)) fail("\"id\" solo admite minúsculas, números, punto, guion (3 a 60)")
        if (name.isBlank()) fail("el nombre está vacío")
    }

    private fun permissions(keys: List<*>): Set<Permission> = keys.map { key ->
        Permission.values().firstOrNull { it.key == key?.toString() } ?: fail("Permiso desconocido: $key")
    }.toSet()

    private fun tapOf(value: String): String {
        if (value !in TAPS) fail("la acción al tocar debe ser una de $TAPS")
        return value
    }

    /** datos de un plugin de código: lo que declara en su export default */
    fun parseCode(meta: Map<*, *>, source: String): Plugin {
        val id = meta.text("id", max = 60)
        val name = meta.text("name", max = 40).trim()
        identity(id, name)
        val declared = meta["permissions"]?.let { permissions(meta.list("permissions")) } ?: emptySet()
        val layouts = meta["layouts"]?.let { meta.list("layouts") }.orEmpty().map { it.toString().take(18) }
        if (layouts.size > MAX_DESIGNS) fail("máximo $MAX_DESIGNS layouts")
        val background = meta.text("background", "app", 10)
        if (background != "app" && background != "plugin") fail("\"background\" debe ser 'app' o 'plugin'")
        return Plugin(
            id, name, meta.text("author", "Anónimo", 40), meta.number("version", 1f).toInt(),
            meta.text("description", "", 160), declared, tapOf(meta.text("tap", "nada")), emptyList(),
            source, layouts, background == "plugin",
        )
    }

    fun parse(json: Map<*, *>): Plugin {
        if (json.number("formato").toInt() != 1) fail("Formato no compatible: se espera 1")
        val id = json.text("id", max = 60)
        val name = json.text("nombre", max = 40).trim()
        identity(id, name)
        val declared = json["permisos"]?.let { permissions(json.list("permisos")) } ?: emptySet()
        val tap = tapOf(json.text("tocar", "nada"))

        val rawDesigns = json.list("disenos")
        if (rawDesigns.isEmpty() || rawDesigns.size > MAX_DESIGNS) fail("Debe haber de 1 a $MAX_DESIGNS diseños")
        val designs = rawDesigns.mapIndexed { i, raw ->
            val map = raw as? Map<*, *> ?: fail("El diseño ${i + 1} no es un objeto")
            val elements = map.list("elementos")
            if (elements.isEmpty() || elements.size > MAX_ELEMENTS) fail("Diseño ${i + 1}: de 1 a $MAX_ELEMENTS elementos")
            val parsed = elements.mapIndexed { n, e ->
                try {
                    element(e as? Map<*, *> ?: fail("no es un objeto"), declared)
                } catch (error: PluginError) {
                    fail("Diseño ${i + 1}, elemento ${n + 1}: ${error.message}")
                }
            }
            // regla de la casa: un solo detalle de acento por diseño
            if (parsed.count { it.color == "acento" || it.current == "acento" } > 1) {
                fail("Diseño ${i + 1}: solo un elemento puede usar el color de acento")
            }
            Design(map.number("proporcionMinima", 0f), parsed, map.text("nombre", "Diseño ${i + 1}", 18))
        }
        return Plugin(
            id, name, json.text("autor", "Anónimo", 40), json.number("version", 1f).toInt(),
            json.text("descripcion", "", 160), declared, tap, designs, layouts = designs.map { it.name },
        )
    }

    private fun element(m: Map<*, *>, declared: Set<Permission>): Element {
        val type = m.text("tipo")
        if (type !in TYPES) fail("tipo desconocido \"$type\"")
        val x = m.number("x")
        val y = m.number("y")
        val w = m.number("ancho")
        val h = m.number("alto")
        if (x < 0 || y < 0 || w <= 0 || h <= 0 || x + w > 100.01f || y + h > 100.01f) {
            fail("la caja debe quedar dentro de 0 a 100")
        }
        val color = m.text("color", "texto")
        val current = m.text("actual", color)
        if (color !in COLORS || current !in COLORS) fail("color debe ser uno de $COLORS")
        val text = when (type) {
            "puntos", "texto" -> m.text("texto")
            "icono" -> m.text("nombre").also { if (it !in ICONS) fail("icono desconocido \"$it\"") }
            else -> ""
        }
        val value = if (type == "barra" || type == "anillo" || type == "rejilla") m.text("valor") else ""
        val total = if (type == "rejilla") m.text("total") else ""
        for (template in listOf(text, value, total)) {
            for (match in VARIABLE.findAll(template)) {
                val variable = match.groupValues[1]
                if (variable !in VARIABLES) fail("variable desconocida {$variable}")
                val needed = VARIABLES[variable]
                if (needed != null && needed !in declared) fail("{$variable} requiere el permiso \"${needed.key}\"")
            }
        }
        if (type == "icono" && Permission.EARBUDS !in declared) fail("el icono de auriculares requiere ese permiso")
        val rows = if (type != "matriz") emptyList() else {
            val list = m.list("filas")
            if (list.isEmpty() || list.size > MAX_MATRIX) fail("\"filas\": de 1 a $MAX_MATRIX")
            list.map { row ->
                (row as? String)?.takeIf { it.length in 1..MAX_MATRIX } ?: fail("cada fila: texto de 1 a $MAX_MATRIX")
            }
        }
        val align = when (m.text("alinear", "centro")) {
            "izquierda" -> Align.START
            "centro" -> Align.CENTER
            "derecha" -> Align.END
            else -> fail("\"alinear\": izquierda, centro o derecha")
        }
        val count = m.number("cantidad", if (type == "anillo") 36f else if (type == "rejilla") 7f else 10f).toInt()
        val columns = if (type == "rejilla") m.number("columnas", 7f).toInt() else count
        val limit = when (type) { "anillo" -> 8..90; "rejilla" -> 1..53; else -> 2..60 }
        if (columns !in limit) fail("cantidad o columnas fuera de rango ($limit)")
        return Element(
            type, x, y, w, h, text, value, total, color, current, align,
            m["negrita"] == true, columns, rows,
        )
    }
}
