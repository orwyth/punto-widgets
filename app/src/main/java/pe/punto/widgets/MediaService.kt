package pe.punto.widgets

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.service.notification.NotificationListenerService

/** el servicio de notificaciones mantiene vivo el proceso y escucha pantalla y batería */
class MediaService : NotificationListenerService() {
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Buds.ACTION_BATTERY -> {
                    Buds.remember(context, intent)
                    Widgets.update(context, Kind.BUDS)
                    Widgets.updatePlugins(context, Permission.EARBUDS)
                }
                Intent.ACTION_BATTERY_CHANGED -> {
                    // llega muy seguido: solo se redibuja si cambia el porcentaje o la carga
                    val now = Battery.read(context)?.let { "${it.percent}-${it.charging}" }
                    if (now != battery) {
                        battery = now
                        Widgets.updatePlugins(context, Permission.BATTERY)
                    }
                }
                else -> Widgets.updateAll(context)
            }
        }
    }
    override fun onNotificationPosted(sbn: android.service.notification.StatusBarNotification?) = changed()

    override fun onNotificationRemoved(sbn: android.service.notification.StatusBarNotification?) = changed()

    private var lastCount = -1

    private fun changed() {
        val now = count(this)
        if (now != lastCount) {
            lastCount = now ?: -1
            Widgets.updatePlugins(this, Permission.NOTIFICATIONS)
        }
    }

    private var registered = false
    private var battery: String? = null

    override fun onListenerConnected() {
        instance = this
        Media.start(this)
        if (!registered) {
            val screen = IntentFilter(Intent.ACTION_SCREEN_ON)
            registerReceiver(receiver, screen, Context.RECEIVER_EXPORTED)
            registerReceiver(receiver, IntentFilter(Buds.ACTION_BATTERY), Context.RECEIVER_EXPORTED)
            registerReceiver(receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), Context.RECEIVER_EXPORTED)
            registered = true
        }
        Widgets.updateAll(this)
    }

    override fun onListenerDisconnected() {
        release()
        if (Media.hasAccess(this)) requestRebind(Media.listener(this))
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    private fun release() {
        if (instance === this) instance = null
        if (registered) unregisterReceiver(receiver)
        registered = false
        Media.stop()
    }

    companion object {
        private var instance: MediaService? = null

        /** notificaciones que la persona puede descartar, sin las fijas de música o servicios; null sin acceso */
        fun count(ctx: Context): Int? = try {
            instance?.activeNotifications?.count { it.isClearable && it.packageName != ctx.packageName }
        } catch (e: Exception) {
            null
        }
    }
}
