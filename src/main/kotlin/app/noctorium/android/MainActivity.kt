package app.noctorium.android

import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import app.noctorium.android.ui.NoctoriumPhone
import app.noctorium.android.ui.NoctoriumTheme
import app.noctorium.android.ui.playerPlayback
import app.noctorium.android.ui.systemBarIcons
import app.noctorium.core.AppState
import app.noctorium.core.Destination
import com.google.common.util.concurrent.ListenableFuture

/**
 * The one screen Android starts, holding the one application.
 *
 * `AppState` belongs to the Application rather than to this, deliberately: it owns the queue, the player
 * and every in-flight request, and rotating the phone must not restart a download or silence what is
 * playing. This binds a view to it and gets out of the way.
 */
class MainActivity : ComponentActivity() {

    private var controller: ListenableFuture<MediaController>? = null

    /**
     * Asked for the moment the app opens, because the answer decides whether music can play at all.
     *
     * A foreground service has to show a notification, and on Android 13 and later a notification needs
     * permission. Refused, the service cannot start, and playback then stops whenever the system decides
     * to reclaim a backgrounded process. It is requested here rather than at the moment of first play so
     * the dialog does not land on top of a track somebody just chose.
     */
    private val askForNotifications = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* Either answer is survivable; playback in the background is what is at stake. */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Before super.onCreate, which is where the library insists on being asked. It draws the icon
        // named in Theme.Noctorium.Starting and hands over to the real theme once Compose has a frame.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (android.os.Build.VERSION.SDK_INT >= 33) {
            askForNotifications.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }

        /**
         * Connecting to the session is what starts the service.
         *
         * Declaring it in the manifest is not enough — nothing had ever bound to it, so no session was
         * registered, and the consequences were all invisible until looked for: no notification, no
         * lock-screen controls, no headset buttons, and nothing keeping the process alive once it went to
         * the background. The controller is not used to control anything; the screen holds the player
         * directly. It exists so the service does.
         */
        controller = MediaController.Builder(
            this,
            SessionToken(this, ComponentName(this, PlaybackService::class.java)),
        ).buildAsync()

        val state = (application as NoctoriumApplication).state
        // Only on a real start: a rotation recreates the activity with the same intent, and replaying the
        // link would start the song again from the top.
        if (savedInstanceState == null) { openShared(intent); openFromPlayerMode(intent) }
        setContent {
            // Read live, so changing the accent or the background in Settings repaints at once rather
            // than at the next launch.
            val settings by state.settings.collectAsStateWithLifecycle()
            val playback by state.playback.collectAsStateWithLifecycle()

            /*
             * Holding the screen awake, but only while something is actually playing.
             *
             * Tying it to the setting alone would keep a phone lit in somebody pocket all afternoon. The
             * flag is cleared again the moment playback stops, so the worst case is a bright screen for as
             * long as the music lasts, which is what was asked for.
             */
            LaunchedEffect(settings.preferences.phone.keepScreenOn, playback.isPlaying) {
                if (settings.preferences.phone.keepScreenOn && playback.isPlaying) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }
            /*
             * Silence-skipping, applied when it changes and once at startup.
             *
             * ExoPlayer keeps it across tracks, so this does not need to run per song; it does need to run on
             * the first composition, or a choice made last week would sit in the settings file doing nothing
             * until it was touched again. The speed is not here any more: it is Noctorium's own setting now,
             * and core tells the player of it the way it tells it of the equaliser.
             */
            LaunchedEffect(settings.preferences.phone.skipSilence) {
                (application as NoctoriumApplication).player.setSkipSilence(settings.preferences.phone.skipSilence)
            }
            // The system bars' icons have to be told which way round the page behind them is, or a light theme
            // gets white icons on a white bar; see systemBarIcons for XP's taskbar and Noctorium 98's night.
            val icons = systemBarIcons(settings.preferences)
            val view = LocalView.current
            SideEffect {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = icons.darkStatusBar
                    isAppearanceLightNavigationBars = icons.darkNavigationBar
                }
            }
            val equalizerAvailable by (application as NoctoriumApplication).player.equalizerAvailable.collectAsStateWithLifecycle()
            // The cover the player shows -- another device's, while this phone is its remote -- for the colour taken
            // from it by "Match the artwork" and by Afterglow.
            NoctoriumTheme(settings.preferences, equalizerAvailable, artworkUrl = state.playerPlayback().track?.artworkUrl) {
                app.noctorium.android.ui.FollowSystemTheme(state)
                NoctoriumPhone(state)
                app.noctorium.android.ui.SettingsSyncDialogs(state)
                app.noctorium.android.ui.CrashNotice(state)
            }
        }
    }

    /**
     * Keep-alive, every time Noctorium comes to the front, when it is on: on the screen is when Android always lets an
     * app into the foreground, and opening Noctorium is the one way back after a force stop, which nothing else can
     * get round. Already running, this changes nothing.
     *
     * And the music's foreground, keep-alive or not: if Android took it away while Noctorium was in the background, on
     * the screen is where it is surely had back (see BackgroundPlay).
     */
    override fun onStart() {
        super.onStart()
        BackgroundPlay.visible = true
        KeepAlive.start(applicationContext, KeepAliveStart.APP)
        BackgroundPlay.ensure(applicationContext, ForegroundCheck.APP)
        // Android keeps Noctorium alive for days, so opening it is when a newer one is looked for.
        (application as NoctoriumApplication).state.checkForUpdatesIfDue()
    }

    /** Off the screen: from here, a loss of the music's foreground is noted, to be explained when Noctorium is back. */
    override fun onStop() {
        BackgroundPlay.visible = false
        super.onStop()
    }

    /** A link shared while Noctorium was already open: singleTask brings this one forward rather than a new one. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        openShared(intent)
        openFromPlayerMode(intent)
    }

    /** A big button on Player mode's home screen: Noctorium opened at the place it names. */
    private fun openFromPlayerMode(intent: Intent?) {
        val section = intent?.getStringExtra(OPEN_FROM_PLAYER_MODE) ?: return
        intent.removeExtra(OPEN_FROM_PLAYER_MODE)
        val state = (application as NoctoriumApplication).state
        state.navigate(
            when (section) {
                "SEARCH" -> Destination.SEARCH
                "LIBRARY" -> Destination.LIBRARY
                "QUEUE" -> Destination.QUEUE
                "NOW_PLAYING" -> Destination.NOW_PLAYING
                else -> Destination.HOME
            },
        )
    }

    companion object {
        /** The extra Player mode's buttons name a place in, as a [app.noctorium.launcher.PlayerSection]'s name. */
        const val OPEN_FROM_PLAYER_MODE = "app.noctorium.android.OPEN_FROM_PLAYER_MODE"
    }

    /**
     * Plays what another app shared here, or a music link tapped anywhere that opened Noctorium.
     *
     * YouTube shares a line of text with the link at the end of it, SoundCloud a short `on.soundcloud.com`
     * link; [AppState.openLink] reads both. The link screen is opened so what happened is on the screen --
     * the song, or why not -- rather than the music simply starting behind whatever was showing.
     */
    private fun openShared(intent: Intent?) {
        val text = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            Intent.ACTION_VIEW -> intent.dataString // a music link tapped anywhere: the manifest's VIEW filters
            else -> null
        }?.takeIf(String::isNotBlank) ?: return
        val state = (application as NoctoriumApplication).state
        // Words rather than a link -- Song Find shares "artist title" when it has no link -- are searched for.
        if (app.noctorium.domain.findMusicLink(text) == null) {
            state.navigate(Destination.SEARCH)
            state.search(text)
            return
        }
        state.openLink(text)
        state.navigate(Destination.LINK)
    }

    override fun onDestroy() {
        // The controller is released; the player, the service and the application state are not. Music is
        // expected to carry on when this screen goes away, which is the entire reason the service exists.
        controller?.let(MediaController::releaseFuture)
        controller = null
        super.onDestroy()
    }
}
