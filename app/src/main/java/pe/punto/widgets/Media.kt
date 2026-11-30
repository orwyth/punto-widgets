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
import android.widget.RemoteViews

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
        app?.let { render(it) }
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

    private class Layout(val coverSide: Int, val w: Int, val infoH: Int, val barH: Int, val buttonSide: Int)

    /** medidas que reflejan los pesos de res/layout/widget_music.xml */
    private fun layout(size: Size): Layout {
        val d = size.density
        val innerW = size.w - 24 * d
        val innerH = size.h - 24 * d
        val contentW = (innerW * 5 / 7 - 12 * d).toInt()
        return Layout(
            coverSide = minOf(innerW * 2 / 7, innerH).toInt().coerceAtLeast(1),
            w = contentW.coerceAtLeast(1),
            infoH = (innerH * 0.4f).toInt().coerceAtLeast(1),
            barH = (innerH * 0.24f).toInt().coerceAtLeast(1),
            buttonSide = (innerH * 0.36f).toInt().coerceAtLeast(1),
        )
    }

    /** dibujo completo */
    fun render(ctx: Context) {
        val ids = idsOf(ctx, MusicWidget::class.java)
        if (ids.isEmpty()) {
            main.removeCallbacks(tick)
            return
        }
        val style = Prefs.style(ctx)
        val c = current()
        c?.let { Prefs.of(ctx).edit().putString("player", it.packageName).apply() }
        for (id in ids) {
            AppWidgetManager.getInstance(ctx).updateAppWidget(id, views(ctx, sizeOf(ctx, id, 320, 110), style, c))
        }
        main.removeCallbacks(tick)
        if (c != null && playing(c)) main.postDelayed(tick, 1000)
    }

    private fun views(ctx: Context, size: Size, style: Style, c: MediaController?): RemoteViews {
        val l = layout(size)
        val meta = c?.metadata
        val art: Bitmap? = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val access = hasAccess(ctx)
        val title = when {
            !access -> "Falta permiso"
            c == null -> "Nada sonando"
            else -> meta?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Sin título"
        }
        val artist = when {
            !access -> "Toca para activarlo"
            c == null -> "Pulsa play"
            else -> meta?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        }
        val toggle = if (c != null && playing(c)) Faces.Button.PAUSE else Faces.Button.PLAY
        return RemoteViews(ctx.packageName, R.layout.widget_music).apply {
            setImageViewBitmap(R.id.background, Faces.background(size.w, size.h, style, size.density))
            setImageViewBitmap(R.id.cover, Faces.cover(l.coverSide, style, art))
            setImageViewBitmap(R.id.info, Faces.trackInfo(l.w, l.infoH, style, title, artist))
            setImageViewBitmap(
                R.id.progress,
                Faces.progress(l.w, l.barH, style, c?.let { position(it) } ?: 0L, c?.let { duration(it) } ?: 0L),
            )
            setImageViewBitmap(R.id.previous, Faces.button(l.buttonSide, style, Faces.Button.PREVIOUS))
            setImageViewBitmap(R.id.play, Faces.button(l.buttonSide, style, toggle))
            setImageViewBitmap(R.id.next, Faces.button(l.buttonSide, style, Faces.Button.NEXT))
            setOnClickPendingIntent(R.id.previous, command(ctx, MusicWidget.PREVIOUS))
            setOnClickPendingIntent(R.id.play, command(ctx, MusicWidget.TOGGLE))
            setOnClickPendingIntent(R.id.next, command(ctx, MusicWidget.NEXT))
            val target = if (!access) Intent(ctx, MainActivity::class.java) else openPlayer(ctx, c?.packageName)
            val tap = PendingIntent.getActivity(
                ctx, 4, target, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            setOnClickPendingIntent(R.id.cover, tap)
            setOnClickPendingIntent(R.id.info, tap)
        }
    }

    private fun openPlayer(ctx: Context, packageName: String?): Intent {
        val name = packageName ?: Prefs.of(ctx).getString("player", null)
        return name?.let { ctx.packageManager.getLaunchIntentForPackage(it) }
            ?: Intent(ctx, MainActivity::class.java)
    }

    private fun command(ctx: Context, action: String): PendingIntent = PendingIntent.getBroadcast(
        ctx, action.hashCode(), Intent(ctx, MusicWidget::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE,
    )

    /** una vez por segundo, solo con música sonando y la pantalla encendida: se envía solo la barra */
    private val tick = object : Runnable {
        override fun run() {
            val ctx = app ?: return
            val c = current() ?: return
            if (!playing(c) || ctx.getSystemService(PowerManager::class.java)?.isInteractive != true) return
            val style = Prefs.style(ctx)
            for (id in idsOf(ctx, MusicWidget::class.java)) {
                val l = layout(sizeOf(ctx, id, 320, 110))
                val part = RemoteViews(ctx.packageName, R.layout.widget_music)
                part.setImageViewBitmap(R.id.progress, Faces.progress(l.w, l.barH, style, position(c), duration(c)))
                AppWidgetManager.getInstance(ctx).partiallyUpdateAppWidget(id, part)
            }
            main.postDelayed(this, 1000)
        }
    }

    fun control(ctx: Context, action: String) {
        start(ctx)
        val c = current()
        if (c == null) {
            // sin sesión activa: pide al último reproductor que continúe
            val last = Prefs.of(ctx).getString("player", null)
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
