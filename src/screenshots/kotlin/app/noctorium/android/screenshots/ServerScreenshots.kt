package app.noctorium.android.screenshots

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.noctorium.account.NoctoriumServer
import app.noctorium.account.NoctoriumUser
import app.noctorium.account.PeopleState
import app.noctorium.account.Person
import app.noctorium.account.ServerChoice
import app.noctorium.android.ui.NoctoriumAccountCard
import app.noctorium.android.ui.UsersResults
import app.noctorium.core.AppState
import app.noctorium.core.NoctoriumAccountState
import app.noctorium.language.Language
import app.noctorium.language.Languages
import app.noctorium.language.t
import app.noctorium.settings.NoctoriumPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Signing in with a server somebody else runs: Noctorium's own, typing one, one found, one in use, and signed in to one. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class ServerScreenshots(private val language: Language) {
    private val compose = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(EmptyActivityDeclared()).around(compose)

    private fun server(name: String, domain: String, signups: String) = NoctoriumServer(name, domain, "https://$domain", "https://$domain", "https://$domain/together", signups)
    private val bo = server("Bo's place", "music.example.com", "code")
    private val long = server("The Extraordinarily Long Name Of A Server For Music Lovers!!", "a-very-long-subdomain-name.of-some-music-loving-people.example.com", "closed")

    @Suppress("UNCHECKED_CAST")
    private fun shoot(name: String, choice: ServerChoice, signedIn: Boolean = false, then: () -> Unit = {}) {
        Languages.use(language)
        try {
            compose.shootPhone(
                screenshotFolder, "server-$name-${language.name.lowercase().take(2)}", NoctoriumPreferences(language = language),
                prepare = { state ->
                    fun <T> flow(field: String) = AppState::class.java.getDeclaredField(field).apply { isAccessible = true }.get(state) as MutableStateFlow<T>
                    flow<ServerChoice>("mutableServer").value = choice
                    val account = flow<NoctoriumAccountState>("mutableAccount")
                    if (signedIn) account.value = account.value.copy(user = NoctoriumUser(1, "ada@example.invalid", "Ada Lovelace", username = "ada"))
                },
                then = then,
            ) { _, state -> Column(Modifier.verticalScroll(rememberScrollState())) { NoctoriumAccountCard(state) } }
        } finally {
            Languages.use(Language.ENGLISH)
        }
    }

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun typing() = shoot("typing-narrow", ServerChoice(problem = "There is no Noctorium server at ${long.domain}."), then = {
        compose.onNodeWithText(t("Use another server")).performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
    })

    @Test
    @Config(qualifiers = PHONE)
    fun found() = shoot("found-phone", ServerChoice(found = bo))

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun using() = shoot("using-narrow", ServerChoice(current = bo))

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun longNames() = shoot("long-narrow", ServerChoice(current = long, found = long))

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun signedIn() = shoot("in-narrow", ServerChoice(current = long), signedIn = true)

    /** People found on other servers, the last with the longest name there can be, which is the one opened. */
    @Suppress("UNCHECKED_CAST")
    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun people() {
        Languages.use(language)
        val far = Person("a_twenty_letter_name@${long.domain}", "Somebody With A Rather Long Name", followsYou = true, followers = 3, followed = 1)
        val found = listOf(Person("bo", "Bo"), Person("bo@music.example.com", "Bo Elsewhere", following = true, followsYou = true, friends = true), far)
        try {
            compose.shootPhone(
                screenshotFolder, "server-people-narrow-${language.name.lowercase().take(2)}", NoctoriumPreferences(language = language),
                prepare = { state ->
                    (AppState::class.java.getDeclaredField("mutablePeople").apply { isAccessible = true }.get(state) as MutableStateFlow<PeopleState>).value =
                        PeopleState(query = "bo", found = found, opened = far)
                },
            ) { _, state -> Column(Modifier.verticalScroll(rememberScrollState())) { UsersResults(state) } }
        } finally {
            Languages.use(Language.ENGLISH)
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun languages(): List<Array<Any>> = listOf(Language.ENGLISH, Language.RUSSIAN).map { arrayOf<Any>(it) }
    }
}