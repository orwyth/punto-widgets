package pe.punto.widgets

import android.Manifest
import android.app.ActivityManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Environment
import android.os.StatFs
import android.provider.CalendarContract
import android.text.format.DateFormat
import java.util.Calendar
import java.util.Locale

/** Datos de los permisos "de Android": calendario, almacenamiento y memoria, notificaciones y pasos. */
object Agenda {
    fun allowed(ctx: Context) = ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    class Next(val title: String, val time: String, val when_: String, val today: Int)

    /** el próximo evento (o el que está en curso) de los siguientes 7 días, y cuántos quedan hoy */
    fun next(ctx: Context, now: Long = System.currentTimeMillis()): Next? {
        if (!allowed(ctx)) return null
        return try {
            val end = now + 7 * 86_400_000L
            val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            android.content.ContentUris.appendId(uri, now)
            android.content.ContentUris.appendId(uri, end)
            val cursor = ctx.contentResolver.query(
                uri.build(),
                arrayOf(
                    CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
                    CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY,
                ),
                null, null, CalendarContract.Instances.BEGIN + " ASC",
            ) ?: return null
            val midnight = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59)
            }.timeInMillis
            var first: Next? = null
            var today = 0
            cursor.use {
                while (it.moveToNext()) {
                    val begin = it.getLong(1)
                    if (it.getLong(2) <= now) continue
                    if (begin <= midnight) today++
                    if (first == null) first = describe(ctx, it.getString(0).orEmpty(), begin, it.getInt(3) == 1, now)
                }
            }
            first?.let { Next(it.title, it.time, it.when_, today) }
        } catch (e: Exception) {
            android.util.Log.w("Punto", "calendario", e)
            null
        }
    }

    private fun describe(ctx: Context, title: String, begin: Long, allDay: Boolean, now: Long): Next {
        val start = Calendar.getInstance().apply { timeInMillis = maxOf(begin, now) }
        val today = Calendar.getInstance()
        val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        fun same(a: Calendar, b: Calendar) = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
        val day = when {
            same(start, today) -> "HOY"
            same(start, tomorrow) -> "MAÑANA"
            else -> start.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, Locale("es"))?.uppercase().orEmpty().trimEnd('.')
        }
        val time = if (allDay) "TODO EL DÍA" else DateFormat.format(if (DateFormat.is24HourFormat(ctx)) "HH:mm" else "h:mm a", begin).toString()
        return Next(title.ifBlank { "Sin título" }.take(40), time, day, 0)
    }
}

object Device {
    /** espacio y memoria; no necesita ningún permiso de Android */
    fun variables(ctx: Context): Map<String, String> {
        val values = HashMap<String, String>()
        try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes.toDouble()
            val free = stat.availableBytes.toDouble()
            values["almacenamientoLibre"] = "%.1f".format(Locale.US, free / 1e9)
            values["almacenamientoTotal"] = "%.0f".format(Locale.US, total / 1e9)
            values["almacenamientoUso"] = (((total - free) / total) * 100).toInt().toString()
            val info = ActivityManager.MemoryInfo()
            ctx.getSystemService(ActivityManager::class.java)?.getMemoryInfo(info)
            if (info.totalMem > 0) {
                values["memoriaLibre"] = "%.1f".format(Locale.US, info.availMem / 1e9)
                values["memoriaUso"] = ((1.0 - info.availMem.toDouble() / info.totalMem) * 100).toInt().toString()
            }
        } catch (e: Exception) {
            android.util.Log.w("Punto", "almacenamiento", e)
        }
        return values
    }
}

/** pasos de hoy: el sensor cuenta desde que arrancó el teléfono, así que se anota con qué número empezó el día */
object Steps : SensorEventListener {
    private var started = false
    private var lastUpdate = 0L
    private lateinit var app: Context

    fun allowed(ctx: Context) =
        ctx.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    fun start(ctx: Context) {
        if (started || !allowed(ctx)) return
        app = ctx.applicationContext
        val manager = app.getSystemService(SensorManager::class.java) ?: return
        val sensor = manager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return
        // el sistema agrupa los avisos (hasta un minuto) para gastar poca batería
        started = manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL, 60_000_000)
    }

    private fun today() = Calendar.getInstance().let { "${it.get(Calendar.YEAR)}-${it.get(Calendar.DAY_OF_YEAR)}" }

    /** pasos contados hoy desde que se activó el permiso; null si no hay dato */
    fun today(ctx: Context): Int? {
        if (!allowed(ctx)) return null
        val p = Store.prefs(ctx)
        return if (p.getString("pasos_dia", null) == today()) p.getInt("pasos_total", 0) else if (p.contains("pasos_dia")) 0 else null
    }

    override fun onSensorChanged(event: SensorEvent) {
        val raw = event.values.firstOrNull()?.toInt() ?: return
        val p = Store.prefs(app)
        val day = today()
        var base = p.getInt("pasos_base", raw)
        var acc = p.getInt("pasos_acc", 0)
        val last = p.getInt("pasos_raw", raw)
        if (p.getString("pasos_dia", null) != day) {
            base = raw
            acc = 0
        } else if (raw < last) {   // el teléfono se reinició: el contador volvió a cero
            acc += last - base
            base = 0
        }
        val total = acc + raw - base
        p.edit().putString("pasos_dia", day).putInt("pasos_base", base).putInt("pasos_acc", acc)
            .putInt("pasos_raw", raw).putInt("pasos_total", total).apply()
        val now = System.currentTimeMillis()
        if (now - lastUpdate > 60_000) {
            lastUpdate = now
            Widgets.updatePlugins(app, Permission.STEPS)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
