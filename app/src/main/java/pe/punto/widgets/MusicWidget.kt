package pe.punto.widgets

import android.content.Context
import android.content.Intent

class MusicWidget : BaseWidget() {
    override fun draw(ctx: Context) {
        Media.start(ctx)
        Media.render(ctx)
    }

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            PREVIOUS, TOGGLE, NEXT -> Media.control(context, intent.action!!)
            else -> super.onReceive(context, intent)
        }
    }

    companion object {
        const val PREVIOUS = "pe.punto.widgets.PREVIOUS"
        const val TOGGLE = "pe.punto.widgets.TOGGLE"
        const val NEXT = "pe.punto.widgets.NEXT"
    }
}
