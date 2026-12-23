package pe.punto.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.Settings
import android.widget.RemoteViews
import kotlin.math.sqrt

/** Tipos de widget. [w] y [h] son las medidas por defecto en dp. */
enum class Kind(val title: String, val description: String, val provider: Class<out BaseWidget>, val w: Int, val h: Int) {
    CLOCK("Hora", "Reloj de puntos en cualquier zona horaria", ClockWidget::class.java, 170, 170),
    DATE("Fecha", "El día y el mes entero en puntos", DateWidget::class.java, 340, 110),
    MUSIC("Música", "Controla lo que suena en otra app", MusicWidget::class.java, 340, 130),
    BUDS("Auriculares", "Dibujo y batería de tus auriculares", BudsWidget::class.java, 340, 110),
    IMAGE("Imagen", "Una foto en puntos o normal", ImageWidget::class.java, 170, 170),
    PLUGIN("Plugin", "Diseños añadidos por plugins", PluginWidget::class.java, 170, 170);

    fun component(ctx: Context) = ComponentName(ctx, provider)

    fun ids(ctx: Context): IntArray = AppWidgetManager.getInstance(ctx).getAppWidgetIds(component(ctx))

    companion object {
        fun of(ctx: Context, id: Int): Kind? {
            val info = AppWidgetManager.getInstance(ctx).getAppWidgetInfo(id) ?: return null
            if (info.provider.packageName != ctx.packageName) return null
            return values().firstOrNull { it.provider.name == info.provider.className }
        }
    }
}

/** tamaño en dp y su versión en píxeles, limitada para no enviar imágenes enormes al launcher */
class Size(val wDp: Int, val hDp: Int, density: Float) {
    val d: Float = density.let {
        val pixels = wDp * it * hDp * it
        if (pixels > 500_000f) it * sqrt(500_000f / pixels) else it
    }
    val w = (wDp * d).toInt().coerceAtLeast(1)
    val h = (hDp * d).toInt().coerceAtLeast(1)

    companion object {
        fun of(ctx: Context, wDp: Int, hDp: Int) = Size(wDp, hDp, ctx.resources.displayMetrics.density)

        /** tamaño actual en vertical: ancho mínimo y alto máximo */
        fun ofWidget(ctx: Context, id: Int, kind: Kind): Size {
            val o = AppWidgetManager.getInstance(ctx).getAppWidgetOptions(id)
            val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: kind.w
            val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: kind.h
            return of(ctx, w, h)
        }
    }
}

object Widgets {
    private fun open(ctx: Context, code: Int, intent: Intent): PendingIntent = PendingIntent.getActivity(
        ctx, code, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun face(ctx: Context, bmp: Bitmap, tap: PendingIntent?, description: String) =
        RemoteViews(ctx.packageName, R.layout.widget_face).apply {
            setImageViewBitmap(R.id.face, bmp)
            setContentDescription(R.id.face, description)
            if (tap != null) setOnClickPendingIntent(R.id.face, tap)
        }

    /** la misma vista sirve para el inicio, la vista previa de la app y el diálogo de añadir. [id] 0 = vista previa */
    fun views(ctx: Context, kind: Kind, config: Config, size: Size, id: Int): RemoteViews {
        val style = config.style(ctx)
        Fonts.begin(ctx, config.font)
        return when (kind) {
            Kind.CLOCK -> {
                val t = Time.now(config.zone)
                val hh = Time.hour(ctx, t, config.hours)
                val mm = Time.minute(t)
                val bmp = Faces.clock(
                    size.w, size.h, style, size.d, hh, mm, Time.caption(ctx, t, config), config.layout,
                )
                face(ctx, bmp, open(ctx, 1, Intent(AlarmClock.ACTION_SHOW_ALARMS)), "$hh:$mm")
            }
            Kind.DATE -> {
                val day = Time.day(Time.now(config.zone), config)
                val calendar = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
                val bmp = Faces.date(size.w, size.h, style, size.d, day, config.layout)
                face(ctx, bmp, open(ctx, 2, calendar), "${day.weekday} ${day.day} ${day.month}")
            }
            Kind.BUDS -> {
                val bmp = Faces.buds(size.w, size.h, style, size.d, earbuds(ctx, id), config.icon, config.layout)
                face(ctx, bmp, open(ctx, 3, Intent(Settings.ACTION_BLUETOOTH_SETTINGS)), "Batería de auriculares")
            }
            Kind.MUSIC -> Media.views(ctx, size, style, config.layout, sample = id == 0)
            Kind.IMAGE -> {
                val bmp = Faces.picture(size.w, size.h, style, size.d, config.image?.let { Photos.load(ctx, it) }?.let { config.edited(it) }, config)
                face(ctx, bmp, null, "Imagen")
            }
            Kind.PLUGIN -> plugin(ctx, config, style, size, id)
        }
    }

    /** en las vistas previas, si no hay nada conectado se muestra un ejemplo */
    private fun earbuds(ctx: Context, id: Int): Faces.Earbuds {
        val real = Buds.read(ctx)
        return if (id == 0 && real.name == null) Faces.Earbuds("Mis audífonos", null, 80, 75, 40) else real
    }

    private val SAMPLE = mapOf(
        "bateria" to "76", "cargando" to "", "cancion" to "Nombre de la canción", "artista" to "Artista",
        "progresoMusica" to "40", "audifonos" to "MIS AUDÍFONOS", "audifonosBateria" to "80",
        "evento" to "Reunión de equipo", "eventoHora" to "15:30", "eventoDia" to "HOY", "eventosHoy" to "3",
        "almacenamientoLibre" to "48.2", "almacenamientoTotal" to "128", "almacenamientoUso" to "62",
        "memoriaLibre" to "3.1", "memoriaUso" to "58", "notificaciones" to "4", "pasos" to "6240",
    )

    /** datos para vistas previas: los reales si hay permiso y, si no, de ejemplo */
    private fun sampled(ctx: Context, plugin: Plugin, config: Config): Map<String, String> {
        val values = HashMap(Time.variables(ctx, config))
        values.putAll(SAMPLE.filterKeys { PluginRules.VARIABLES[it] in plugin.permissions })
        values.putAll(data(ctx, plugin, config))
        return values
    }

    /** vista previa de un plugin, esté o no instalado */
    fun preview(ctx: Context, plugin: Plugin, config: Config, size: Size): RemoteViews {
        val bmp = paint(ctx, plugin, config, config.style(ctx), size, sampled(ctx, plugin, config))
        return face(ctx, bmp, null, plugin.name)
    }

    /** ejecuta un plugin de código y lanza el error si falla; null si es un plugin de datos */
    fun test(ctx: Context, plugin: Plugin, config: Config, size: Size): Drawing? {
        if (plugin.code == null) return null
        return execute(plugin, config, config.style(ctx), size, sampled(ctx, plugin, config))
    }

    /** el plugin pinta su fondo si lo declara y la persona no lo ha apagado */
    private fun own(plugin: Plugin, config: Config) = plugin.ownBackground && config.pluginBackground

    private fun execute(
        plugin: Plugin, config: Config, style: Style, size: Size, values: Map<String, String>,
    ): Drawing = JsEngine.draw(
        plugin.code.orEmpty(), size.wDp, size.hDp, config.layout, typed(values), CodeFace.theme(style),
        Faces.radius(size.w, size.h, size.d, style) / size.d, own(plugin, config), CodeFace.measurer(size.d),
    )

    /** dibuja un plugin; si su código falla, el widget muestra el motivo */
    private fun paint(
        ctx: Context, plugin: Plugin, config: Config, style: Style, size: Size, values: Map<String, String>,
    ): Bitmap {
        if (plugin.code == null) {
            val design = plugin.designFor(size.w / size.h.toFloat(), config.layout)
            return PluginFace.draw(size.w, size.h, style, size.d, design, values, config.icon)
        }
        return try {
            val drawing = execute(plugin, config, style, size, values)
            android.util.Log.d("Punto", "plugin ${plugin.id}: ${drawing.commands.size} órdenes")
            drawing.logs.forEach { android.util.Log.d("Punto", "plugin ${plugin.id} · $it") }
            CodeFace.draw(size.w, size.h, style, size.d, drawing.commands, config.icon, own(plugin, config))
        } catch (e: Exception) {
            android.util.Log.w("Punto", "plugin ${plugin.id}: ${e.message}")
            CodeFace.error(size.w, size.h, style, size.d, e.message ?: "Error en el código")
        }
    }

    private fun typed(values: Map<String, String>): Map<String, Any> = values.mapValues { (key, value) ->
        if (key in NUMBERS) value.toIntOrNull() ?: value else value
    }

    /** datos que los plugins de código reciben como número */
    private val NUMBERS = setOf(
        "bateria", "audifonosBateria", "progresoMusica", "porcentajeDia", "porcentajeAño", "diaDelMes",
        "diasDelMes", "diaDelAño", "diasDelAño", "semana", "año", "almacenamientoUso", "memoriaUso",
        "notificaciones", "pasos", "eventosHoy",
    )

    private fun plugin(ctx: Context, config: Config, style: Style, size: Size, id: Int): RemoteViews {
        val plugin = config.plugin?.let { PluginStore.get(ctx, it) }
        if (plugin == null) {
            val bmp = Faces.background(size.w, size.h, style, size.d)
            val c = android.graphics.Canvas(bmp)
            val text = 13 * size.d
            Faces.label(c, "TOCA PARA", size.w / 2f, size.h / 2f - 3 * size.d, text, style.fg, size.w * 0.85f, Align.CENTER, true)
            Faces.label(c, "ELEGIR PLUGIN", size.w / 2f, size.h / 2f + text, text, style.dim, size.w * 0.85f, Align.CENTER)
            val edit = Intent(ctx, EditorActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).setData(Uri.parse("punto://widget/$id"))
            return face(ctx, bmp, if (id == 0) null else open(ctx, id, edit), "Elegir plugin")
        }
        if (id == 0) return preview(ctx, plugin, config, size)
        val bmp = paint(ctx, plugin, config, style, size, data(ctx, plugin, config))
        val tap = when (plugin.tap) {
            "reloj" -> Intent(AlarmClock.ACTION_SHOW_ALARMS)
            "calendario" -> Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
            "bluetooth" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
            "bateria" -> Intent(Intent.ACTION_POWER_USAGE_SUMMARY)
            else -> null
        }
        return face(ctx, bmp, tap?.let { open(ctx, 20 + plugin.tap.hashCode() % 1000, it) }, plugin.name)
    }

    /** solo se entregan los datos de los permisos concedidos */
    private fun data(ctx: Context, plugin: Plugin, config: Config): Map<String, String> {
        val values = HashMap(Time.variables(ctx, config))
        val granted = PluginStore.granted(ctx, plugin)
        if (Permission.BATTERY in granted) Battery.read(ctx)?.let {
            values["bateria"] = it.percent.toString()
            values["cargando"] = if (it.charging) "⚡" else ""
        }
        if (Permission.MUSIC in granted) values.putAll(Media.variables(ctx))
        if (Permission.EARBUDS in granted) {
            val buds = Buds.read(ctx)
            buds.name?.let { values["audifonos"] = it.uppercase() }
            buds.main?.let { values["audifonosBateria"] = it.toString() }
        }
        if (Permission.CALENDAR in granted) Agenda.next(ctx)?.let {
            values["evento"] = it.title
            values["eventoHora"] = it.time
            values["eventoDia"] = it.when_
            values["eventosHoy"] = it.today.toString()
        }
        if (Permission.STORAGE in granted) values.putAll(Device.variables(ctx))
        if (Permission.NOTIFICATIONS in granted) MediaService.count(ctx)?.let { values["notificaciones"] = it.toString() }
        if (Permission.STEPS in granted) Steps.today(ctx)?.let { values["pasos"] = it.toString() }
        return values
    }

    fun update(ctx: Context, kind: Kind, id: Int) {
        if (kind == Kind.MUSIC) {
            Media.render(ctx)
            return
        }
        try {
            val views = views(ctx, kind, Store.config(ctx, id), Size.ofWidget(ctx, id, kind), id)
            AppWidgetManager.getInstance(ctx).updateAppWidget(id, views)
        } catch (e: Exception) {
            android.util.Log.w("Punto", "no se pudo dibujar $kind", e)
        }
    }

    fun update(ctx: Context, kind: Kind) {
        if (kind == Kind.MUSIC) Media.render(ctx) else kind.ids(ctx).forEach { update(ctx, kind, it) }
    }

    /** redibuja solo los plugins que usan [permission] */
    fun updatePlugins(ctx: Context, permission: Permission) {
        for (id in Kind.PLUGIN.ids(ctx)) {
            val plugin = Store.config(ctx, id).plugin?.let { PluginStore.get(ctx, it) } ?: continue
            if (permission in PluginStore.granted(ctx, plugin)) update(ctx, Kind.PLUGIN, id)
        }
    }

    fun updateAll(ctx: Context) {
        Media.start(ctx)
        Steps.start(ctx)
        Kind.values().forEach { update(ctx, it) }
        Ticker.arm(ctx)
    }
}

abstract class BaseWidget : AppWidgetProvider() {
    protected fun redraw(ctx: Context, ids: IntArray) {
        Media.start(ctx)
        for (id in ids) Kind.of(ctx, id)?.let { Widgets.update(ctx, it, id) }
        Ticker.arm(ctx)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = redraw(context, ids)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        redraw(context, intArrayOf(id))

    override fun onDeleted(context: Context, ids: IntArray) = ids.forEach { Store.delete(context, it) }

    override fun onDisabled(context: Context) = Ticker.arm(context)
}

class ClockWidget : BaseWidget()
class DateWidget : BaseWidget()
class BudsWidget : BaseWidget()
class ImageWidget : BaseWidget()
class PluginWidget : BaseWidget()

/** recibe el identificador del widget recién añadido desde la app y le aplica lo elegido en el editor */
class PinReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val kind = Kind.of(context, id) ?: return
        Store.save(context, id, Config.fromJson(intent.getStringExtra(CONFIG)))
        Media.start(context)
        Widgets.update(context, kind, id)
        Ticker.arm(context)
    }

    companion object {
        const val CONFIG = "config"
    }
}
