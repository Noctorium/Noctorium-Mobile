package app.noctorium.android.screenshots

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.noctorium.account.NoctoriumUser
import app.noctorium.android.ui.NoctoriumPlaylistsCard
import app.noctorium.android.ui.PeopleCard
import app.noctorium.core.AppState
import app.noctorium.core.NoctoriumAccountState
import app.noctorium.language.Language
import app.noctorium.language.Languages
import app.noctorium.language.t
import app.noctorium.playlists.PlaylistCloudKind
import app.noctorium.playlists.PlaylistCloudPreferences
import app.noctorium.settings.NoctoriumPreferences
import app.noctorium.settings.SettingsState
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Playlists on the Noctorium account: signed out, chosen, the question when stopping, and the switch for other servers. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class AccountPlaylistScreenshots(private val language: Language) {
    private val compose = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(EmptyActivityDeclared()).around(compose)

    private val user = NoctoriumUser(1, "ada@example.invalid", "Ada Lovelace", username = "ada")

    @Suppress("UNCHECKED_CAST")
    private fun shoot(name: String, kind: PlaylistCloudKind, signedIn: Boolean = true, then: () -> Unit = {}, page: @Composable (SettingsState, AppState) -> Unit) {
        Languages.use(language)
        val preferences = NoctoriumPreferences(language = language, playlistCloud = PlaylistCloudPreferences(kind))
        try {
            compose.shootPhone(
                screenshotFolder, "account-$name-${language.name.lowercase().take(2)}", preferences,
                prepare = { state ->
                    val account = AppState::class.java.getDeclaredField("mutableAccount").apply { isAccessible = true }.get(state) as MutableStateFlow<NoctoriumAccountState>
                    if (signedIn) account.value = account.value.copy(user = user)
                },
                then = then,
            ) { _, state -> Column(Modifier.verticalScroll(rememberScrollState())) { page(SettingsState(preferences), state) } }
        } finally {
            Languages.use(Language.ENGLISH)
        }
    }

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun signedOut() = shoot("out-narrow", PlaylistCloudKind.NONE, signedIn = false) { settings, state -> NoctoriumPlaylistsCard(settings, state) }

    @Test
    @Config(qualifiers = PHONE)
    fun chosen() = shoot("on-phone", PlaylistCloudKind.ACCOUNT) { settings, state -> NoctoriumPlaylistsCard(settings, state) }

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun stopping() = shoot(
        "stop-narrow", PlaylistCloudKind.ACCOUNT,
        then = {
            compose.onNodeWithText(t("Stop syncing")).performScrollTo().performClick()
            compose.mainClock.advanceTimeBy(1_000)
            compose.waitForIdle()
        },
    ) { settings, state -> NoctoriumPlaylistsCard(settings, state) }

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun people() = shoot("people-narrow", PlaylistCloudKind.NONE) { _, state -> PeopleCard(state, user, busy = false) }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun languages(): List<Array<Any>> = listOf(Language.ENGLISH, Language.RUSSIAN).map { arrayOf<Any>(it) }
    }
}
