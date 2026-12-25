package app.noctorium.android

import app.noctorium.language.t
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.core.graphics.drawable.toBitmap
import app.noctorium.core.AppState
import app.noctorium.playback.PlaybackState
import app.noctorium.playback.PlaybackStatus
import app.noctorium.settings.ThemeColours
import app.noctorium.settings.themeColours
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * The home-screen widgets: small (play and the song), wide (the cover, the song, previous, play and next) and big (a
 * large cover over the same). Drawn in the theme chosen, from the application's own state, and redrawn whenever the
 * song, whether it plays, or the theme changes.
 *
 * Plain RemoteViews rather than Glance: the same three things on any phone, and no library for them. Declared in the
 * phone build's manifest only, so a TV or a car never offers them.
 */
abstract class NowPlayingWidget(private val layout: Int, private val coverPx: Int) : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        NowPlayingWidgets.draw(context.applicationContext, this::class.java, layout, coverPx)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val state = (context.applicationContext as? NoctoriumApplication)?.state ?: return
        when (intent.action) {
            // Nothing loaded: the app opens, rather than a music service started in the background with nothing to play.
            ACTION_TOGGLE -> if (state.playback.value.track == null) NowPlayingWidgets.openApp(context) else state.togglePlayback()
            ACTION_NEXT -> state.next()
            ACTION_PREVIOUS -> state.previous()
        }
    }

    companion object {
        const val ACTION_TOGGLE = "app.noctorium.widget.TOGGLE"
        const val ACTION_NEXT = "app.noctorium.widget.NEXT"
        const val ACTION_PREVIOUS = "app.noctorium.widget.PREVIOUS"
    }
}

class SmallNowPlayingWidget : NowPlayingWidget(R.layout.widget_small, 0)
class WideNowPlayingWidget : NowPlayingWidget(R.layout.widget_wide, 192)
class BigNowPlayingWidget : NowPlayingWidget(R.layout.widget_big, 480)

object NowPlayingWidgets {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val kinds = listOf(
        Triple(SmallNowPlayingWidget::class.java, R.layout.widget_small, 0),
        Triple(WideNowPlayingWidget::class.java, R.layout.widget_wide, 192),
        Triple(BigNowPlayingWidget::class.java, R.layout.widget_big, 480),
    )

    /** Redraws every widget on the home screen when what they show changes; called once, by the application. */
    fun follow(context: Context, state: AppState) {
        val shown = combine(state.playback, state.settings) { playback, settings ->
            Triple(playback.track, playback.isPlaying, settings.preferences.themeColours())
        }.distinctUntilChanged()
        scope.launch { shown.collect { kinds.forEach { (kind, layout, cover) -> draw(context, kind, layout, cover) } } }
    }

    fun openApp(context: Context) {
        context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?.let(context::startActivity)
    }

    internal fun draw(context: Context, kind: Class<out NowPlayingWidget>, layout: Int, coverPx: Int) {
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, kind))
        if (ids.isEmpty()) return
        val state = (context as? NoctoriumApplication)?.state ?: return
        val playback = state.playback.value
        val views = views(context, kind, layout, coverPx, playback, state.settings.value.preferences.themeColours())
        manager.updateAppWidget(ids, views)
        // The cover follows once it has loaded, from the image loader's caches where the app has drawn it already.
        val url = playback.track?.artworkUrl
        if (coverPx > 0 && url != null) {
            scope.launch {
                val cover = cover(context, url, coverPx) ?: return@launch
                if (state.playback.value.track?.artworkUrl != url) return@launch
                views.setInt(R.id.widget_cover, "setColorFilter", 0)
                views.setImageViewBitmap(R.id.widget_cover, cover)
                manager.updateAppWidget(ids, views)
            }
        }
    }

    /** One widget as it is drawn for [playback] in a theme of [colours], with the cover's place left plain. */
    internal fun views(
        context: Context,
        kind: Class<out NowPlayingWidget>,
        layout: Int,
        coverPx: Int,
        playback: PlaybackState,
        colours: ThemeColours,
    ): RemoteViews {
        val track = playback.track
        return RemoteViews(context.packageName, layout).apply {
            setInt(R.id.widget_background, "setColorFilter", colours.panel.toInt())
            setTextViewText(R.id.widget_title, track?.title ?: "Noctorium")
            setTextColor(R.id.widget_title, colours.text.toInt())
            setTextViewText(R.id.widget_artist, track?.artistLine ?: t("Nothing playing"))
            setTextColor(R.id.widget_artist, colours.subtext.toInt())
            setImageViewResource(R.id.widget_play, if (playback.status == PlaybackStatus.PLAYING) R.drawable.ic_widget_pause else R.drawable.ic_widget_play)
            setInt(R.id.widget_play, "setColorFilter", colours.accent.toInt())
            setContentDescription(R.id.widget_play, if (playback.status == PlaybackStatus.PLAYING) t("Pause") else t("Play"))
            setOnClickPendingIntent(R.id.widget_play, button(context, kind, NowPlayingWidget.ACTION_TOGGLE))
            setOnClickPendingIntent(R.id.widget_body, openPending(context))
            if (coverPx > 0) {
                setInt(R.id.widget_previous, "setColorFilter", colours.text.toInt())
                setInt(R.id.widget_next, "setColorFilter", colours.text.toInt())
                setOnClickPendingIntent(R.id.widget_previous, button(context, kind, NowPlayingWidget.ACTION_PREVIOUS))
                setOnClickPendingIntent(R.id.widget_next, button(context, kind, NowPlayingWidget.ACTION_NEXT))
                setImageViewResource(R.id.widget_cover, R.drawable.ic_widget_cover)
                setInt(R.id.widget_cover, "setColorFilter", colours.card.toInt())
            }
        }
    }

    private suspend fun cover(context: Context, url: String, px: Int): Bitmap? {
        val request = ImageRequest.Builder(context).data(url).size(px).allowHardware(false).build()
        return (context.imageLoader.execute(request) as? SuccessResult)?.drawable?.toBitmap(px, px)
    }

    private fun button(context: Context, kind: Class<out NowPlayingWidget>, action: String): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            action.hashCode() + kind.name.hashCode(),
            Intent(context, kind).setAction(action),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun openPending(context: Context): PendingIntent {
        val open = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()
        return PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}
