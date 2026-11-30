package pe.punto.widgets

import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import kotlin.math.max
import kotlin.math.min

/** Lee y controla la reproducción de cualquier app (Spotify, YouTube Music, etc.). */
object Media {
    private val main = Handler(Looper.getMainLooper())
    private var app: Context? = null
    private var controllers: List<MediaController> = emptyList()
    private var watching = false

    fun listener(ctx: Context) = ComponentName(ctx, MediaService::class.java)

    fun hasAccess(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)
        ?.isNotificationListenerAccessGranted(listener(ctx)) == true

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = changed()
        override fun onPlaybackStateChanged(state: PlaybackState?) = changed()
        override fun onSessionDestroyed() = changed()
    }

    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { list ->
        watch(list.orEmpty())
        changed()
    }

    private fun changed() {
        val ctx = app ?: return
        render(ctx)
        Widgets.updatePlugins(ctx, Permission.MUSIC)
    }

    private fun watch(list: List<MediaController>) {
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = list
        controllers.forEach { it.registerCallback(callback, main) }
    }

    fun start(ctx: Context) {
        val a = ctx.applicationContext
        app = a
        if (!hasAccess(a)) return
        val manager = a.getSystemService(MediaSessionManager::class.java) ?: return
        try {
            if (!watching) {
                manager.addOnActiveSessionsChangedListener(sessions, listener(a), main)
                watching = true
            }
            watch(manager.getActiveSessions(listener(a)))
        } catch (e: SecurityException) {
            watching = false
        }
    }

    fun stop() {
        main.removeCallbacks(tick)
        val a = app ?: return
        if (watching) a.getSystemService(MediaSessionManager::class.java)?.removeOnActiveSessionsChangedListener(sessions)
        watching = false
        watch(emptyList())
    }

    private fun playing(c: MediaController) = c.playbackState?.state == PlaybackState.STATE_PLAYING

    private fun current(): MediaController? =
        controllers.firstOrNull { playing(it) } ?: controllers.firstOrNull { it.metadata != null }

    private fun position(c: MediaController): Long {
        val s = c.playbackState ?: return 0
        if (s.state != PlaybackState.STATE_PLAYING) return s.position
        return s.position + ((SystemClock.elapsedRealtime() - s.lastPositionUpdateTime) * s.playbackSpeed).toLong()
    }

    private fun duration(c: MediaController) = c.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L

    /** datos para los plugins con permiso de música */
    fun variables(ctx: Context): Map<String, String> {
        val c = current() ?: return emptyMap()
        val values = HashMap<String, String>()
        c.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)?.let { values["cancion"] = it }
        c.metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)?.let { values["artista"] = it }
        val total = duration(c)
        if (total > 0) values["progresoMusica"] = (position(c) * 100 / total).coerceIn(0L, 100L).toString()
        return values
    }

    /** distribución según el tamaño o la forzada; las medidas reflejan los pesos de cada layout */
    private class Shape(
        val layout: Int, val coverSide: Int, val w: Int, val infoH: Int, val barH: Int, val buttonSide: Int,
        val padDp: Float, val centered: Boolean = false, val cover: Boolean = true, val previous: Boolean = true,
    )

    /** [forced]: 0 auto, 1 fila, 2 completa, 3 alta */
    private fun shape(size: Size, style: Style, forced: Int): Shape {
        val d = size.d
        val chosen = if (forced != 0) forced else when {
            size.hDp < 96 -> 1
            size.wDp < size.hDp * 1.6f -> 3
            else -> 2
        }
        val base = if (chosen == 1) 8f else 12f
        val chosenPad = min(base * style.margin.coerceIn(40, 200) / 100f, min(size.wDp, size.hDp) * 0.2f)
        val corner = if (style.radius < 0) 0f else Faces.radius(size.w, size.h, d, style) / d * Faces.CORNER
        val padDp = max(chosenPad, corner)
        val pad = padDp * d
        val innerW = size.w - 2 * pad
        val innerH = size.h - 2 * pad
        fun px(v: Float) = v.toInt().coerceAtLeast(1)
        return when (chosen) {
            1 -> {
                val narrow = size.wDp < 230
                val cover = style.cover && !narrow
                val weights = (if (cover) 2f else 0f) + 5f + (if (narrow) 2.4f else 3.6f)
                val column = innerW * 5f / weights
                Shape(
                    R.layout.widget_music_row, px(min(innerH, innerW * 2f / weights)), px(column - 8 * d),
                    px(innerH * 0.7f), px(innerH * 0.3f), px(min(innerH, innerW * 1.2f / weights)),
                    padDp, cover = cover, previous = !narrow,
                )
            }
            3 -> Shape(
                R.layout.widget_music_tall, px(min(innerW, innerH * 0.48f)), px(innerW),
                px(innerH * 0.22f), px(innerH * 0.12f), px(min(innerH * 0.18f, innerW / 3)),
                padDp, centered = true, cover = style.cover && size.hDp >= 150,
            )
            else -> Shape(
                R.layout.widget_music, px(min(innerW * 2 / 7, innerH)),
                px((if (style.cover) innerW * 5 / 7 else innerW) - 12 * d),
                px(innerH * 0.4f), px(innerH * 0.24f), px(innerH * 0.36f), padDp, cover = style.cover,
            )
        }
    }

    /** dibujo completo de todos los widgets de música */
    fun render(ctx: Context) {
        val manager = AppWidgetManager.getInstance(ctx)
        val c = current()
        c?.let { Store.prefs(ctx).edit().putString("player", it.packageName).apply() }
        for (id in Kind.MUSIC.ids(ctx)) {
            val config = Store.config(ctx, id)
            val size = Size.ofWidget(ctx, id, Kind.MUSIC)
            manager.updateAppWidget(id, views(ctx, size, config.style(ctx), config.layout))
        }
        main.removeCallbacks(tick)
        val shown = Kind.MUSIC.ids(ctx).isNotEmpty() || Kind.PLUGIN.ids(ctx).isNotEmpty()
        if (shown && c != null && playing(c)) main.postDelayed(tick, 1000)
    }

    fun views(ctx: Context, size: Size, style: Style, forced: Int, sample: Boolean = false): RemoteViews {
        val l = shape(size, style, forced)
        val c = current()
        val meta = c?.metadata
        val art: Bitmap? = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val access = hasAccess(ctx)
        val example = sample && c == null
        val title = when {
            example -> "Nombre de la canción"
            !access -> "Falta permiso"
            c == null -> "Nada sonando"
            else -> meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Sin título"
        }
        val artist = when {
            example -> "Artista"
            !access -> "Toca para activarlo"
            c == null -> "Pulsa play"
            else -> meta?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        }
        val toggle = if (c != null && playing(c)) Faces.Button.PAUSE else Faces.Button.PLAY
        val views = RemoteViews(ctx.packageName, l.layout)
        views.setImageViewBitmap(R.id.background, Faces.background(size.w, size.h, style, size.d))
        val padding = (l.padDp * ctx.resources.displayMetrics.density).toInt()
        views.setViewPadding(R.id.content, padding, padding, padding, padding)
        views.setViewVisibility(R.id.cover, if (l.cover) View.VISIBLE else View.GONE)
        views.setViewVisibility(R.id.previous, if (l.previous) View.VISIBLE else View.GONE)
        if (l.cover) views.setImageViewBitmap(R.id.cover, Faces.cover(l.coverSide, style, art))
        views.setImageViewBitmap(R.id.info, Faces.trackInfo(l.w, l.infoH, style, title, artist, l.centered))
        val at = if (example) 83_000L else c?.let { position(it) } ?: 0L
        val total = if (example) 214_000L else c?.let { duration(it) } ?: 0L
        views.setImageViewBitmap(R.id.progress, Faces.progress(l.w, l.barH, style, size.d, at, total))
        views.setImageViewBitmap(R.id.previous, Faces.button(l.buttonSide, style, Faces.Button.PREVIOUS))
        views.setImageViewBitmap(R.id.play, Faces.button(l.buttonSide, style, toggle))
        views.setImageViewBitmap(R.id.next, Faces.button(l.buttonSide, style, Faces.Button.NEXT))
        views.setOnClickPendingIntent(R.id.previous, command(ctx, MusicWidget.PREVIOUS))
        views.setOnClickPendingIntent(R.id.play, command(ctx, MusicWidget.TOGGLE))
        views.setOnClickPendingIntent(R.id.next, command(ctx, MusicWidget.NEXT))
        val target = if (!access) Intent(ctx, MainActivity::class.java) else openPlayer(ctx, c?.packageName)
        val tap = PendingIntent.getActivity(
            ctx, 4, target, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        views.setOnClickPendingIntent(R.id.cover, tap)
        views.setOnClickPendingIntent(R.id.info, tap)
        return views
    }

    private fun openPlayer(ctx: Context, packageName: String?): Intent {
        val name = packageName ?: Store.prefs(ctx).getString("player", null)
        return name?.let { ctx.packageManager.getLaunchIntentForPackage(it) }
            ?: Intent(ctx, MainActivity::class.java)
    }

    private fun command(ctx: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
        ctx, action.hashCode(), Intent(ctx, MusicWidget::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE,
    )

    /** una vez por segundo, solo con música sonando y la pantalla encendida: se envía solo la barra */
    private val tick = object : Runnable {
        private var count = 0

        override fun run() {
            val ctx = app ?: return
            val c = current() ?: return
            if (!playing(c) || ctx.getSystemService(PowerManager::class.java)?.isInteractive != true) return
            for (id in Kind.MUSIC.ids(ctx)) {
                val size = Size.ofWidget(ctx, id, Kind.MUSIC)
                val config = Store.config(ctx, id)
                val style = config.style(ctx)
                val l = shape(size, style, config.layout)
                val part = RemoteViews(ctx.packageName, l.layout)
                part.setImageViewBitmap(R.id.progress, Faces.progress(l.w, l.barH, style, size.d, position(c), duration(c)))
                AppWidgetManager.getInstance(ctx).partiallyUpdateAppWidget(id, part)
            }
            // los plugins se redibujan enteros: basta cada cinco segundos
            if (++count % 5 == 0) Widgets.updatePlugins(ctx, Permission.MUSIC)
            main.postDelayed(this, 1000)
        }
    }

    fun control(ctx: Context, action: String) {
        start(ctx)
        val c = current()
        if (c == null) {
            // sin sesión activa: pide al último reproductor que continúe
            val last = Store.prefs(ctx).getString("player", null)
            if (action == MusicWidget.TOGGLE && last != null) {
                val key = android.view.KeyEvent.KEYCODE_MEDIA_PLAY
                for (type in intArrayOf(android.view.KeyEvent.ACTION_DOWN, android.view.KeyEvent.ACTION_UP)) {
                    ctx.sendBroadcast(
                        Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(last)
                            .putExtra(Intent.EXTRA_KEY_EVENT, android.view.KeyEvent(type, key)),
                    )
                }
            }
            return
        }
        when (action) {
            MusicWidget.PREVIOUS -> c.transportControls.skipToPrevious()
            MusicWidget.NEXT -> c.transportControls.skipToNext()
            MusicWidget.TOGGLE -> if (playing(c)) c.transportControls.pause() else c.transportControls.play()
        }
    }
}
