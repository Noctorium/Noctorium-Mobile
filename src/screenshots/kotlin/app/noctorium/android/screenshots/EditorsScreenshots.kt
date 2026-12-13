package app.noctorium.android.screenshots

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.noctorium.android.ui.PlayerBar
import app.noctorium.android.ui.playerPlayback
import app.noctorium.settings.NowPlayingLayout
import app.noctorium.settings.PhonePlayerBarStyle
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import app.noctorium.android.ui.NoctoriumPhone
import app.noctorium.android.ui.NowPlayingEditorCard
import app.noctorium.android.ui.NowPlayingScreen
import app.noctorium.android.ui.PlayerBarEditorCard
import app.noctorium.settings.CustomNowPlaying
import app.noctorium.settings.CustomPlayerBar
import app.noctorium.settings.NoctoriumPreferences
import app.noctorium.settings.PageMotion
import app.noctorium.settings.SurfaceStyle
import app.noctorium.settings.VisualiserPlace
import app.noctorium.settings.VisualiserStyle
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The 2026-12-10 phone: snow under Liquid glass, Material 3 Expressive, the visualiser's places, and the player bar
 * and Now playing editors. Opt-in, as the others:
 *
 *     ./gradlew testPhoneDebugUnitTest -Pscreenshots --tests "app.noctorium.android.screenshots.EditorsScreenshots"
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = TALL_PHONE, application = Application::class)
class EditorsScreenshots {

    private val compose = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(EmptyActivityDeclared()).around(compose)

    private val bar = CustomPlayerBar.PRESETS.first { it.name == "Full controls" }.value.copy(height = 76)

    private val nowPlaying = CustomNowPlaying.PRESETS.first { it.name == "Record" }.value

    private fun home(name: String, preferences: NoctoriumPreferences) {
        Covers.install(ApplicationProvider.getApplicationContext())
        compose.shootPhone(screenshotFolder, name, preferences, playing = Still.nowPlaying) { _, state -> NoctoriumPhone(state) }
    }

    private fun player(name: String, preferences: NoctoriumPreferences) {
        Covers.install(ApplicationProvider.getApplicationContext())
        compose.shootPhone(screenshotFolder, name, preferences, playing = Still.nowPlaying) { _, state -> NowPlayingScreen(state) {} }
    }

    @Test
    fun snowUnderGlass() = home("snow-under-glass", NoctoriumPreferences(surfaceStyle = SurfaceStyle.GLASS, pageMotion = PageMotion.SNOW))

    @Test
    fun expressiveHome() = home("expressive-home", NoctoriumPreferences(materialExpressive = true))

    @Test
    fun customBarHome() = home("custom-bar-home", NoctoriumPreferences(customPlayerBar = bar))

    @Test
    fun visualiserUnderCover() = player("visualiser-under-cover", NoctoriumPreferences(visualiser = VisualiserStyle.BARS, visualiserPlace = VisualiserPlace.UNDER_COVER))

    @Test
    fun customNowPlaying() = player("custom-now-playing", NoctoriumPreferences(customNowPlaying = nowPlaying))

    /** Each ready-made bar over the editor's preset of it, to see the editor can build every one. */
    @Test
    @Config(qualifiers = "w411dp-h2000dp-xxhdpi")
    fun premadeBars() {
        Covers.install(ApplicationProvider.getApplicationContext())
        compose.shootPhone(screenshotFolder, "editor-premade-bars", playing = Still.nowPlaying) { settings, state ->
            val playback = state.playerPlayback()
            Column(Modifier.verticalScroll(rememberScrollState())) {
                PhonePlayerBarStyle.entries.forEach { style ->
                    Text(style.displayName, fontSize = 11.sp, modifier = Modifier.padding(top = 10.dp, start = 8.dp))
                    PlayerBar(playback, state, settings.preferences.progressBarStyle, false, style, open = {})
                    Spacer(Modifier.height(4.dp))
                    PlayerBar(playback, state, settings.preferences.progressBarStyle, false, style, editing = CustomPlayerBar.of(style), open = {})
                }
            }
        }
    }

    /** Now playing with blocks in the top, the columns and the foot: stacked on a phone, side by side on a tablet. */
    @Test
    fun nowPlayingPlacesStacked() = player("custom-now-playing-places", NoctoriumPreferences(customNowPlaying = CustomNowPlaying.of(NowPlayingLayout.SIDE_BY_SIDE)!!))

    @Test
    @Config(qualifiers = "w900dp-h600dp-xhdpi")
    fun nowPlayingPlacesSideBySide() = player("custom-now-playing-places-wide", NoctoriumPreferences(customNowPlaying = CustomNowPlaying.of(NowPlayingLayout.SIDE_BY_SIDE)!!))

    @Test
    fun editors() {
        Covers.install(ApplicationProvider.getApplicationContext())
        compose.shootPhone(screenshotFolder, "editors", NoctoriumPreferences(customPlayerBar = bar, customNowPlaying = nowPlaying), playing = Still.nowPlaying) { settings, state ->
            Column(Modifier.verticalScroll(rememberScrollState())) {
                PlayerBarEditorCard(settings, state)
                NowPlayingEditorCard(settings, state)
            }
        }
    }
}
