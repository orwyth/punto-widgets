package pe.punto.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.Settings
import android.text.format.DateFormat
import android.widget.RemoteViews
import java.util.Calendar
import java.util.Locale
import kotlin.math.sqrt

/** tamaño del widget en píxeles, limitado para no enviar imágenes enormes al launcher */
class Size(val w: Int, val h: Int, val density: Float)

fun sizeOf(ctx: Context, id: Int, defaultW: Int, defaultH: Int): Size {
    val o = AppWidgetManager.getInstance(ctx).getAppWidgetOptions(id)
    // en vertical: ancho mínimo y alto máximo
    val w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: defaultW
    val h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: defaultH
    var d = ctx.resources.displayMetrics.density
    val pixels = w * d * h * d
    if (pixels > 600_000f) d *= sqrt(600_000f / pixels)
    return Size((w * d).toInt(), (h * d).toInt(), d)
}

fun idsOf(ctx: Context, provider: Class<*>): IntArray =
    AppWidgetManager.getInstance(ctx).getAppWidgetIds(ComponentName(ctx, provider))

private fun open(ctx: Context, code: Int, intent: Intent): PendingIntent = PendingIntent.getActivity(
    ctx, code, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE,
)

private fun face(ctx: Context, bmp: android.graphics.Bitmap, tap: PendingIntent, description: String) =
    RemoteViews(ctx.packageName, R.layout.widget_face).apply {
        setImageViewBitmap(R.id.face, bmp)
        setContentDescription(R.id.face, description)
        setOnClickPendingIntent(R.id.face, tap)
    }

abstract class BaseWidget : AppWidgetProvider() {
    abstract fun draw(ctx: Context)

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = draw(context)

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        draw(context)
}

class ClockWidget : BaseWidget() {
    override fun draw(ctx: Context) {
        update(ctx)
        Ticker.arm(ctx)
    }

    override fun onDisabled(context: Context) = Ticker.arm(context)

    companion object {
        fun bitmap(ctx: Context, size: Size, style: Style): android.graphics.Bitmap {
            val now = Calendar.getInstance()
            val pattern = if (DateFormat.is24HourFormat(ctx)) "HH" else "hh"
            return Faces.clock(
                size.w, size.h, style, size.density,
                DateFormat.format(pattern, now).toString(), DateFormat.format("mm", now).toString(),
            )
        }

        fun update(ctx: Context) {
            val ids = idsOf(ctx, ClockWidget::class.java)
            if (ids.isEmpty()) return
            val style = Prefs.style(ctx)
            for (id in ids) {
                val now = DateFormat.getTimeFormat(ctx).format(java.util.Date())
                val views = face(
                    ctx, bitmap(ctx, sizeOf(ctx, id, 180, 180), style),
                    open(ctx, 1, Intent(AlarmClock.ACTION_SHOW_ALARMS)), now,
                )
                AppWidgetManager.getInstance(ctx).updateAppWidget(id, views)
            }
        }
    }
}

class DateWidget : BaseWidget() {
    override fun draw(ctx: Context) {
        update(ctx)
        Ticker.arm(ctx)
    }

    override fun onDisabled(context: Context) = Ticker.arm(context)

    companion object {
        fun bitmap(size: Size, style: Style): android.graphics.Bitmap {
            val es = Locale("es", "PE")
            val now = Calendar.getInstance()
            val first = (now.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
            val column = (first.get(Calendar.DAY_OF_WEEK) + 5) % 7   // la semana empieza en lunes
            fun name(field: Int) = now.getDisplayName(field, Calendar.LONG, es).orEmpty().uppercase(es)
            return Faces.date(
                size.w, size.h, style, size.density, now.get(Calendar.DAY_OF_MONTH),
                name(Calendar.DAY_OF_WEEK), name(Calendar.MONTH), column,
                now.getActualMaximum(Calendar.DAY_OF_MONTH),
            )
        }

        fun update(ctx: Context) {
            val ids = idsOf(ctx, DateWidget::class.java)
            if (ids.isEmpty()) return
            val style = Prefs.style(ctx)
            val calendar = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)
            val today = DateFormat.getLongDateFormat(ctx).format(java.util.Date())
            for (id in ids) {
                val views = face(ctx, bitmap(sizeOf(ctx, id, 320, 100), style), open(ctx, 2, calendar), today)
                AppWidgetManager.getInstance(ctx).updateAppWidget(id, views)
            }
        }
    }
}

class BudsWidget : BaseWidget() {
    override fun draw(ctx: Context) = update(ctx)

    companion object {
        fun bitmap(ctx: Context, size: Size, style: Style): android.graphics.Bitmap {
            val b = Buds.read(ctx)
            return Faces.buds(
                size.w, size.h, style, size.density, b.name, b.level, b.left, b.right, b.case, b.message,
            )
        }

        fun update(ctx: Context) {
            val ids = idsOf(ctx, BudsWidget::class.java)
            if (ids.isEmpty()) return
            val style = Prefs.style(ctx)
            val tap = open(ctx, 3, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            for (id in ids) {
                val views = face(ctx, bitmap(ctx, sizeOf(ctx, id, 160, 100), style), tap, "Batería de auriculares")
                AppWidgetManager.getInstance(ctx).updateAppWidget(id, views)
            }
        }
    }
}

fun updateAll(ctx: Context) {
    ClockWidget.update(ctx)
    DateWidget.update(ctx)
    BudsWidget.update(ctx)
    Media.start(ctx)
    Media.render(ctx)
    Ticker.arm(ctx)
}
