package app.noctorium.android

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.service.quicksettings.TileService
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.noctorium.android.ui.NoctoriumTheme
import app.noctorium.android.ui.SongFindDialog

/**
 * Song Find as a card over whatever is on the screen: what holding the power button opens once Noctorium is the
 * phone's digital assistant (the ASSIST filter in the manifest), and what the quick settings tile opens. It plays
 * through the same AppState as the app, so Play starts the song in Noctorium without opening it.
 */
class SongFindActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as NoctoriumApplication
        val state = app.state
        val gemini = packageManager.getLaunchIntentForPackage(GEMINI)
        setContent {
            val settings by state.settings.collectAsState()
            val equalizerAvailable by app.player.equalizerAvailable.collectAsState()
            NoctoriumTheme(settings.preferences, equalizerAvailable, artworkUrl = null) {
                SongFindDialog(
                    state,
                    onClose = ::finish,
                    // Only one app can be the assistant: from the power button, Gemini is a tap away here.
                    otherAssistant = if (gemini != null && intent?.action == Intent.ACTION_ASSIST) {
                        { startActivity(gemini); finish() }
                    } else null,
                )
            }
        }
    }

    private companion object {
        const val GEMINI = "com.google.android.apps.bard"
    }
}

/** Song Find in quick settings: one tap from anywhere, on every phone, Samsung's included. */
class SongFindTileService : TileService() {
    override fun onClick() {
        super.onClick()
        val open = Intent(this, SongFindActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(PendingIntent.getActivity(this, 0, open, PendingIntent.FLAG_IMMUTABLE))
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(open)
        }
    }
}
