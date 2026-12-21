package app.noctorium.android.screenshots

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import app.noctorium.domain.findMusicLink
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * The manifest's VIEW filters, through Android's own matching: each service's links open MainActivity, which
 * hands them to the same reading of a link Share uses, and the services' other pages stay with the browser.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class LinkFilterTest {
    private fun opensHere(link: String): Boolean {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(context.packageName)
        return context.packageManager.queryIntentActivities(view, 0).any { it.activityInfo.name.endsWith(".MainActivity") }
    }

    @Test
    fun `each service's song, album and playlist links open here, and read as music`() {
        val links = listOf(
            "https://music.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://music.youtube.com/playlist?list=PL4fGSI1pDJn6puJdseH2Rt9sMvt9E2M4i",
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://m.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://youtu.be/dQw4w9WgXcQ",
            "https://soundcloud.com/forss/flickermood",
            "https://on.soundcloud.com/AbC12",
            "https://open.spotify.com/track/4cOdK2wGLETKBW3PvgPWqT",
            "https://open.spotify.com/intl-de/album/4aawyAB9vmqN3uQ7FjRGTy",
            "https://spotify.link/AbC12",
            "https://artist.bandcamp.com/track/a-song",
            "https://artist.bandcamp.com/album/a-record",
            "https://www.deezer.com/en/track/3135556",
            "https://deezer.com/playlist/908622995",
            "https://deezer.page.link/AbC12",
            "https://link.deezer.com/s/AbC12",
            "https://tidal.com/browse/track/77646169",
            "https://listen.tidal.com/album/77646168",
            "https://music.apple.com/us/album/a-record/1440857781?i=1440857786",
            "https://music.apple.com/us/song/a-song/1440857786",
        )
        val missed = links.filterNot(::opensHere)
        assertEquals(emptyList(), missed, "links Android would not open in Noctorium")
        links.forEach { assertNotNull(findMusicLink(it), "$it opens Noctorium but does not read as music") }
    }

    @Test
    fun `a service's home page, a channel or a profile stays with the browser`() {
        val pages = listOf(
            "https://www.youtube.com/",
            "https://www.youtube.com/@channel",
            "https://music.youtube.com/",
            "https://soundcloud.com/",
            "https://soundcloud.com/forss",
            "https://open.spotify.com/",
            "https://open.spotify.com/artist/0OdUWJ0sBjDrqHygGUXeCF",
            "https://artist.bandcamp.com/",
            "https://www.deezer.com/en/",
            "https://tidal.com/",
            "https://music.apple.com/us/browse",
            "https://example.com/track/1",
        )
        assertEquals(emptyList(), pages.filter(::opensHere), "pages Noctorium would take from the browser")
    }
}
