package app.noctorium.android.screenshots

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import app.noctorium.android.ui.LibraryScreen
import app.noctorium.android.ui.NoctoriumPhone
import app.noctorium.android.ui.SettingsPage
import app.noctorium.android.ui.SettingsPageScreen
import app.noctorium.core.AppState
import app.noctorium.core.ArtistDetails
import app.noctorium.core.LibraryState
import app.noctorium.domain.Playlist
import app.noctorium.domain.ProviderType
import app.noctorium.history.HistoryEntry
import app.noctorium.language.Language
import app.noctorium.language.Languages
import app.noctorium.language.t
import app.noctorium.settings.NoctoriumPreferences
import app.noctorium.social.FollowedArtist
import app.noctorium.social.KnownFollow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.ZoneId

/** Follow on an artist's page, On this day on Home and the notification's switch, on a narrow phone and an ordinary one. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class FollowScreenshots(private val language: Language) {
    private val compose = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(EmptyActivityDeclared()).around(compose)

    private val long = "The Somewhat Overlong Philharmonic Orchestra of Somewhere Else Entirely"

    private fun inLanguage(draw: (NoctoriumPreferences, String) -> Unit) {
        Languages.use(language)
        try {
            draw(NoctoriumPreferences(language = language), language.name.lowercase().take(2))
        } finally {
            Languages.use(Language.ENGLISH)
        }
    }

    private fun artist(size: String, case: String, name: String, provider: ProviderType, followed: Boolean, note: (() -> String)? = null) = inLanguage { preferences, suffix ->
        compose.shootPhone(
            screenshotFolder, "follow-$case-$size-$suffix", preferences,
            prepare = { state ->
                @Suppress("UNCHECKED_CAST")
                val library = AppState::class.java.getDeclaredField("mutableLibrary").apply { isAccessible = true }.get(state) as MutableStateFlow<LibraryState>
                library.value = library.value.copy(
                    openPlaylist = Playlist("artist:1", name, provider, tracks = Still.shelves.flatMap { it.tracks }.distinctBy { it.queueKey }),
                    openPlaylistLoading = false,
                    openArtist = ArtistDetails(
                        name, provider, followers = 7_220_000, pageUrl = "https://example.invalid/artist",
                        follow = KnownFollow(FollowedArtist(provider, name, "1"), reachesAccount = true, onAccount = followed, note = note?.invoke()),
                    ),
                )
                state.waitUntil { openArtistFollow.value != null }
            },
        ) { _, state -> LibraryScreen(state) }
    }

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun narrow() = artist("narrow", "youtube", "Daft Punk", ProviderType.YOUTUBE_MUSIC, followed = false)

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun narrowRefused() = artist("narrow", "refused", long, ProviderType.SOUNDCLOUD, followed = true) {
        t("{0} did not take it, so you follow {1} in Noctorium only. {2}", "SoundCloud", long, "")
    }

    @Test
    @Config(qualifiers = PHONE)
    fun ordinary() = artist("phone", "youtube", "Daft Punk", ProviderType.YOUTUBE_MUSIC, followed = true)

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun home() = inLanguage { preferences, suffix ->
        val then = LocalDate.now().minusDays(28).let { LocalDate.now().minusMonths(1).takeIf { month -> month.dayOfMonth == LocalDate.now().dayOfMonth } ?: it }
        val at = then.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        compose.shootPhone(
            screenshotFolder, "follow-home-$suffix", preferences,
            history = Still.shelves.flatMap { it.tracks }.take(4).mapIndexed { index, track -> HistoryEntry(track, at + index) },
            pinned = emptyList(),
        ) { _, state -> NoctoriumPhone(state) }
    }

    @Test
    @Config(qualifiers = "w320dp-h2400dp-xhdpi")
    fun settings() = inLanguage { preferences, suffix ->
        compose.shootPhone(screenshotFolder, "follow-settings-$suffix", preferences) { _, state ->
            SettingsPageScreen(SettingsPage.AUTOPLAY, state, signIn = {}, back = {})
        }
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun languages(): List<Array<Any>> = listOf(Language.ENGLISH, Language.RUSSIAN).map { arrayOf<Any>(it) }
    }
}
