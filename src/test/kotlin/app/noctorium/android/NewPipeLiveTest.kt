package app.noctorium.android

import app.noctorium.domain.ProviderType
import app.noctorium.net.Http
import kotlinx.coroutines.runBlocking
import org.schabi.newpipe.extractor.NewPipe
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * NewPipe in the phone's backend, against the services: what a newer NewPipe has to pass before it is released by
 * itself (Noctorium-Installer's upgrades.yml). Off unless asked for, with -Plive.
 */
class NewPipeLiveTest {
    private val live = System.getProperty("noctorium.live") == "true"
    private val backend by lazy { NewPipeBackend(Http.shared, Files.createTempDirectory("noctorium-live")) }

    private fun searchesAndPlays(provider: ProviderType, words: String) {
        if (!live) return
        NewPipe.init(OkHttpNewPipeDownloader(Http.shared))
        runBlocking {
            val found = backend.search(provider, words, 5)
            assertTrue(found.isNotEmpty(), "$provider found nothing for $words")
            val address = backend.resolveAudio(found.first().sourceUrl)
            println("$provider: ${found.first().title}, ${address.take(60)}")
            assertTrue(address.startsWith("https://"), address)
        }
    }

    @Test
    fun `YouTube Music searches and plays`() = searchesAndPlays(ProviderType.YOUTUBE_MUSIC, "daft punk around the world")

    @Test
    fun `YouTube searches and plays`() = searchesAndPlays(ProviderType.YOUTUBE_VIDEO, "daft punk around the world")

    @Test
    fun `SoundCloud searches and plays`() = searchesAndPlays(ProviderType.SOUNDCLOUD, "lofi study beats")
}
