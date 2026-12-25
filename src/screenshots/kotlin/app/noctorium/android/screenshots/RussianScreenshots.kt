package app.noctorium.android.screenshots

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import app.noctorium.android.ui.NoctoriumPhone
import app.noctorium.android.ui.SettingsPage
import app.noctorium.android.ui.SettingsPageScreen
import app.noctorium.core.Destination
import app.noctorium.language.Language
import app.noctorium.language.Languages
import app.noctorium.settings.NoctoriumPreferences
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Every screen and every page of Settings in Russian, whose words are longer, to look for any that are cut off. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h1700dp-mdpi", application = Application::class)
class RussianScreenshots(private val name: String) {
    private val compose = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(EmptyActivityDeclared()).around(compose)

    @Test
    fun drawn() {
        Languages.use(Language.RUSSIAN)
        try {
            val (kind, which) = name.split(' ')
            compose.shootPhone(
                File(screenshotFolder, "russian"),
                "$kind-${which.lowercase()}",
                NoctoriumPreferences(language = Language.RUSSIAN),
                playing = Still.nowPlaying,
                prepare = { if (kind == "screen") it.navigate(Destination.valueOf(which)) },
            ) { _, state ->
                if (kind == "screen") NoctoriumPhone(state) else SettingsPageScreen(SettingsPage.valueOf(which), state, signIn = {}, back = {})
            }
        } finally {
            Languages.use(Language.ENGLISH)
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun pages(): List<Array<Any>> =
            Destination.entries.map { arrayOf<Any>("screen ${it.name}") } + SettingsPage.entries.map { arrayOf<Any>("settings ${it.name}") }
    }
}