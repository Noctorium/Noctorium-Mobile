package app.noctorium.android.screenshots

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import app.noctorium.android.BigNowPlayingWidget
import app.noctorium.android.NowPlayingWidget
import app.noctorium.android.NowPlayingWidgets
import app.noctorium.android.R
import app.noctorium.android.SmallNowPlayingWidget
import app.noctorium.android.WideNowPlayingWidget
import app.noctorium.playback.PlaybackState
import app.noctorium.playback.PlaybackStatus
import app.noctorium.settings.ThemePreset
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * The three home-screen widgets, drawn by Android's own RemoteViews into a view and painted here: a song playing in the
 * night theme and in a light one, and nothing playing. The cover's place is left plain, as it is until the cover loads.
 *
 *     ./gradlew testPhoneDebugUnitTest -Pscreenshots --tests "app.noctorium.android.screenshots.WidgetScreenshots"
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = PHONE, application = Application::class)
class WidgetScreenshots {
    private val playing = PlaybackState(status = PlaybackStatus.PLAYING, track = Still.queue[2], positionMs = 60_000, durationMs = 174_000)

    private fun draw(name: String, kind: Class<out NowPlayingWidget>, layout: Int, cover: Int, widthDp: Int, heightDp: Int, playback: PlaybackState, theme: ThemePreset) {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val views = NowPlayingWidgets.views(context, kind, layout, cover, playback, theme.colours!!)
        val frame = FrameLayout(context)
        frame.addView(views.apply(context, frame))
        val density = context.resources.displayMetrics.density
        frame.measure(View.MeasureSpec.makeMeasureSpec((widthDp * density).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((heightDp * density).toInt(), View.MeasureSpec.EXACTLY))
        frame.layout(0, 0, frame.measuredWidth, frame.measuredHeight)
        val bitmap = Bitmap.createBitmap(frame.measuredWidth, frame.measuredHeight, Bitmap.Config.ARGB_8888)
        // A home screen's wallpaper behind it, so the widget's own edges show.
        Canvas(bitmap).apply { drawColor(0xFF5A6B7D.toInt()); frame.draw(this) }
        screenshotFolder.mkdirs()
        FileOutputStream(File(screenshotFolder, "$name.png")).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun small() = draw("widget-small", SmallNowPlayingWidget::class.java, R.layout.widget_small, 0, 260, 72, playing, ThemePreset.NOCTORIUM_NIGHT)

    @Test
    fun wide() = draw("widget-wide", WideNowPlayingWidget::class.java, R.layout.widget_wide, 192, 360, 90, playing, ThemePreset.NOCTORIUM_NIGHT)

    @Test
    fun big() = draw("widget-big", BigNowPlayingWidget::class.java, R.layout.widget_big, 480, 260, 320, playing, ThemePreset.NOCTORIUM_NIGHT)

    @Test
    fun wideLight() = draw("widget-wide-light", WideNowPlayingWidget::class.java, R.layout.widget_wide, 192, 360, 90, playing, ThemePreset.AYU_LIGHT)

    @Test
    fun nothingPlaying() = draw("widget-wide-nothing", WideNowPlayingWidget::class.java, R.layout.widget_wide, 192, 360, 90, PlaybackState(), ThemePreset.NOCTORIUM_NIGHT)
}
