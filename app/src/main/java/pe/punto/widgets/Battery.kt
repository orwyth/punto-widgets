package pe.punto.widgets

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

object Battery {
    class Reading(val percent: Int, val charging: Boolean)

    /** lee el último estado de batería que publicó el sistema */
    fun read(ctx: Context): Reading? {
        val i = ctx.applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return null
        val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return null
        val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        return Reading(level * 100 / scale, status == BatteryManager.BATTERY_STATUS_CHARGING)
    }
}
