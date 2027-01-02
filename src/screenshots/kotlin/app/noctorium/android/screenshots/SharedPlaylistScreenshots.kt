package app.noctorium.android.screenshots

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.noctorium.core.NoctoriumAccountState
import app.noctorium.account.NoctoriumUser
import app.noctorium.account.PeopleReply
import app.noctorium.account.Person
import app.noctorium.android.ui.LibraryScreen
import app.noctorium.android.ui.SharedPeopleDialog
import app.noctorium.core.AppState
import app.noctorium.core.LibraryState
import app.noctorium.language.Language
import app.noctorium.language.Languages
import app.noctorium.language.t
import app.noctorium.playlists.LocalPlaylist
import app.noctorium.playlists.SharedInvite
import app.noctorium.playlists.SharedMember
import app.noctorium.playlists.SharedPart
import app.noctorium.playlists.SharedPlaylists
import app.noctorium.playlists.SharedSong
import app.noctorium.settings.NoctoriumPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Playlists made with friends, on a narrow phone and an ordinary one: an invite, one opened, an empty one, and who is in it. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class SharedPlaylistScreenshots(private val language: Language) {
    private val compose = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(EmptyActivityDeclared()).around(compose)

    private val long = "The Somewhat Overlong Philharmonic Orchestra of Somewhere Else Entirely"
    private val members = listOf(
        SharedMember("ada", "Ada Lovelace", owner = true),
        SharedMember("very_long_username_1", long),
        SharedMember("bo", "Bo", joined = false),
    )

    private fun shared(owned: Boolean, title: String = "Road trip", empty: Boolean = false): LocalPlaylist {
        val tracks = if (empty) emptyList() else Still.shelves.flatMap { it.tracks }.distinctBy { it.queueKey }.take(6)
        return LocalPlaylist("shared", title, tracks, shared = SharedPart("1", owned, members, tracks.mapIndexed { i, t -> t.queueKey to SharedSong(i + 1L, if (i % 2 == 0) "ada" else "very_long_username_1") }.toMap()))
    }

    @Suppress("UNCHECKED_CAST")
    private fun library(name: String, lists: List<LocalPlaylist>, open: LocalPlaylist? = null, invited: Boolean = false) {
        Languages.use(language)
        try {
            compose.shootPhone(
                screenshotFolder, "shared-$name-${language.name.lowercase().take(2)}", NoctoriumPreferences(language = language),
                prepare = { state ->
                    val kept = AppState::class.java.getDeclaredField("mutableLibrary").apply { isAccessible = true }.get(state) as MutableStateFlow<LibraryState>
                    kept.value = kept.value.copy(localPlaylists = lists, openLocalPlaylist = open, loaded = true, loadedAtMillis = System.currentTimeMillis())
                    if (invited) {
                        val manager = AppState::class.java.getDeclaredField("sharedPlaylists").apply { isAccessible = true }.get(state)
                        (SharedPlaylists::class.java.getDeclaredField("mutableInvites").apply { isAccessible = true }.get(manager) as MutableStateFlow<List<SharedInvite>>).value =
                            listOf(SharedInvite("x", "Autumn, $long", members[1]))
                    }
                },
            ) { _, state -> LibraryScreen(state) }
        } finally {
            Languages.use(Language.ENGLISH)
        }
    }

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun list() = library("list-narrow", listOf(shared(owned = true), LocalPlaylist("own", "My own")), invited = true)

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun narrow() = shared(owned = false, title = long).let { library("member-narrow", listOf(it), it) }

    @Test
    @Config(qualifiers = PHONE)
    fun ordinary() = shared(owned = true).let { library("owner-phone", listOf(it), it) }

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun empty() = shared(owned = true, empty = true).let { library("empty-narrow", listOf(it), it) }

    /** The choice that is there only with a Noctorium account. */
    @Suppress("UNCHECKED_CAST")
    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun new() {
        Languages.use(language)
        try {
            compose.shootPhone(
                screenshotFolder, "shared-new-narrow-${language.name.lowercase().take(2)}", NoctoriumPreferences(language = language),
                prepare = { state ->
                    val account = AppState::class.java.getDeclaredField("mutableAccount").apply { isAccessible = true }.get(state) as MutableStateFlow<NoctoriumAccountState>
                    account.value = account.value.copy(user = NoctoriumUser(1, "ada@example.invalid", "Ada Lovelace"))
                },
                then = {
                    compose.onNodeWithContentDescription(t("New playlist")).performClick()
                    compose.mainClock.advanceTimeBy(1_000)
                    compose.onNodeWithText(t("Together with friends")).performClick()
                    compose.mainClock.advanceTimeBy(1_000)
                    compose.waitForIdle()
                },
            ) { _, state -> LibraryScreen(state) }
        } finally {
            Languages.use(Language.ENGLISH)
        }
    }

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun people() {
        Languages.use(language)
        try {
            val friends = listOf(Person("cy", "Cy"), Person("a_friend_with_a_long_name", long))
            compose.shootPhone(screenshotFolder, "shared-people-narrow-${language.name.lowercase().take(2)}", NoctoriumPreferences(language = language)) { _, state ->
                SharedPeopleDialog(shared(owned = true), state, {}, { PeopleReply(friends) })
            }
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
