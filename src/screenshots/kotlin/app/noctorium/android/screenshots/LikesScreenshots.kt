package app.noctorium.android.screenshots

import android.app.Application
import app.noctorium.android.ui.LibraryScreen
import app.noctorium.core.AppState
import app.noctorium.core.LibraryState
import app.noctorium.domain.Artist
import app.noctorium.domain.Playlist
import app.noctorium.domain.ProviderType
import app.noctorium.domain.Track
import app.noctorium.language.Language
import app.noctorium.language.Languages
import app.noctorium.playlists.LocalPlaylist
import app.noctorium.playlists.emptyLikes
import app.noctorium.playlists.liked
import app.noctorium.settings.NoctoriumPreferences
import androidx.compose.ui.test.junit4.createComposeRule
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Likes: its card over the services' own, its page, and its page with nothing in it. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], application = Application::class)
class LikesScreenshots(private val language: Language) {
    private val compose = createComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(EmptyActivityDeclared()).around(compose)

    private val from = listOf(ProviderType.YOUTUBE_MUSIC, ProviderType.SOUNDCLOUD, ProviderType.BANDCAMP, ProviderType.DEEZER)

    private fun song(n: Int) = Track(
        from[n % 4], "likes-$n", if (n == 2) "The Somewhat Overlong Title of a Song That Nobody Has Ever Typed Out" else "A song for the evening $n",
        listOf(Artist("a$n", if (n == 2) "The Overlong Philharmonic Orchestra of Somewhere Else" else "Someone $n", from[n % 4])), durationMs = 200_000, sourceUrl = "https://example.invalid/$n",
    )

    private val likes = (12 downTo 0).fold(emptyLikes()) { kept, n -> kept.liked(song(n), 1_000L - n) }

    private fun shoot(name: String, library: LibraryState) {
        Languages.use(language)
        try {
            compose.shootPhone(
                screenshotFolder, "likes-$name-${language.name.lowercase().take(2)}", NoctoriumPreferences(language = language),
                prepare = { state ->
                    @Suppress("UNCHECKED_CAST")
                    val kept = AppState::class.java.getDeclaredField("mutableLibrary").apply { isAccessible = true }.get(state) as MutableStateFlow<LibraryState>
                    kept.value = library.copy(loaded = true, loadedAtMillis = System.currentTimeMillis())
                },
            ) { _, state -> LibraryScreen(state) }
        } finally {
            Languages.use(Language.ENGLISH)
        }
    }

    private val library = LibraryState(
        localPlaylists = listOf(LocalPlaylist.create("Made here", synced = true), likes),
        playlists = listOf(
            Playlist("LM", "Liked Music", ProviderType.YOUTUBE_MUSIC, trackCount = 1204, sourceUrl = ""),
            Playlist("likes", "Liked tracks", ProviderType.SOUNDCLOUD, trackCount = 381, sourceUrl = ""),
        ),
    )

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun card() = shoot("card-narrow", library)

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun pageNarrow() = shoot("page-narrow", LibraryState(localPlaylists = listOf(likes), openLocalPlaylist = likes))

    @Test
    @Config(qualifiers = PHONE)
    fun page() = shoot("page-phone", LibraryState(localPlaylists = listOf(likes), openLocalPlaylist = likes))

    @Test
    @Config(qualifiers = NARROW_PHONE)
    fun empty() = shoot("empty-narrow", LibraryState(localPlaylists = listOf(emptyLikes()), openLocalPlaylist = emptyLikes()))
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun languages(): List<Array<Any>> = listOf(Language.ENGLISH, Language.RUSSIAN).map { arrayOf<Any>(it) }
    }
}
