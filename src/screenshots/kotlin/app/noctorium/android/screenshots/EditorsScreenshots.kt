package app.noctorium.android.screenshots

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.core.app.ApplicationProvider
import app.noctorium.android.ui.NoctoriumPhone
import app.noctorium.android.ui.NowPlayingEditorCard
import app.noctorium.android.ui.NowPlayingScreen
import app.noctorium.android.ui.PlayerBarEditorCard
import app.noctorium.settings.BarElement
import app.noctorium.settings.BarZone
import app.noctorium.settings.CustomNowPlaying
import app.noctorium.settings.CustomPlayerBar
import app.noctorium.settings.NoctoriumPreferences
import app.noctorium.settings.NowPlayingBlock
import app.noctorium.settings.PageMotion
import app.noctorium.settings.PartSize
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

    private val bar = CustomPlayerBar(on = true, height = 76)
        .with(BarElement.SHUFFLE) { copy(shown = true) }
        .with(BarElement.PREVIOUS) { copy(shown = true) }
        .with(BarElement.TIME) { copy(shown = true, zone = BarZone.END) }
        .with(BarElement.PLAY) { copy(size = PartSize.LARGE) }

    private val nowPlaying = CustomNowPlaying(on = true)
        .with(NowPlayingBlock.UP_NEXT) { copy(shown = true) }
        .moved(NowPlayingBlock.TITLE, -1)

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
