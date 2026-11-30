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
            if (intent.action == Buds.ACTION_BATTERY) {
                Buds.remember(context, intent)
                BudsWidget.update(context)
            } else {
                updateAll(context)
            }
        }
    }
    private var registered = false

    override fun onListenerConnected() {
        Media.start(this)
        if (!registered) {
            val screen = IntentFilter(Intent.ACTION_SCREEN_ON)
            registerReceiver(receiver, screen, Context.RECEIVER_EXPORTED)
            registerReceiver(receiver, IntentFilter(Buds.ACTION_BATTERY), Context.RECEIVER_EXPORTED)
            registered = true
        }
        updateAll(this)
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
        if (registered) unregisterReceiver(receiver)
        registered = false
        Media.stop()
    }
}
