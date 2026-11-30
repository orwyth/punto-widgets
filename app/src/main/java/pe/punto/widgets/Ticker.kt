package pe.punto.widgets

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Redibuja hora y fecha en cada cambio de minuto. La alarma es de tipo RTC (no despierta el
 * teléfono): si está dormido, se entrega al despertar.
 */
object Ticker {
    fun arm(ctx: Context) {
        val alarms = ctx.getSystemService(AlarmManager::class.java) ?: return
        val pending = PendingIntent.getBroadcast(
            ctx, 10, Intent(ctx, TickReceiver::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        if (idsOf(ctx, ClockWidget::class.java).isEmpty() && idsOf(ctx, DateWidget::class.java).isEmpty()) {
            alarms.cancel(pending)
            return
        }
        val next = (System.currentTimeMillis() / 60_000 + 1) * 60_000
        if (alarms.canScheduleExactAlarms()) alarms.setExact(AlarmManager.RTC, next, pending)
        else alarms.set(AlarmManager.RTC, next, pending)
    }
}

/** minuto nuevo, cambio de hora o zona, reinicio y actualización de la app */
class TickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> updateAll(context)
            else -> {
                ClockWidget.update(context)
                DateWidget.update(context)
                Ticker.arm(context)
            }
        }
    }
}
