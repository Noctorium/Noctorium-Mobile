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

    /** The page read without its related videos and description still says what the song is, and plays. */
    @Test
    fun `a song read for its audio alone keeps its facts`() {
        if (!live) return
        NewPipe.init(OkHttpNewPipeDownloader(Http.shared))
        val url = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
        val service = NewPipe.getServiceByUrl(url)
        fun read(skip: Boolean): Long {
            val start = System.nanoTime()
            val page = service.getStreamExtractor(url)
            if (skip) OkHttpNewPipeDownloader.audioOnly { page.fetchPage() } else page.fetchPage()
            val took = (System.nanoTime() - start) / 1_000_000
            assertTrue(page.name.isNotBlank() && page.uploaderName.isNotBlank(), "title and artist")
            assertTrue(page.length > 0 && page.thumbnails.isNotEmpty() && page.audioStreams.isNotEmpty(), "length, artwork, audio")
            return took
        }
        read(skip = false) // warms the connection and the player's code, for a fair comparison
        val whole = (1..3).map { read(skip = false) }
        val audio = (1..3).map { read(skip = true) }
        println("whole page: $whole ms, audio alone: $audio ms")
    }

    /** Real addresses pass the check with their last byte asked for, so the check never stops a song that plays. */
    @Test
    fun `addresses the phone finds pass the end check`() {
        if (!live) return
        NewPipe.init(OkHttpNewPipeDownloader(Http.shared))
        runBlocking {
            val songs = backend.search(ProviderType.YOUTUBE_MUSIC, "daft punk", 6)
            val verdicts = songs.map { song ->
                val address = backend.resolveAudio(song.sourceUrl)
                val verdict = app.noctorium.playback.checkAudioAddress(address)
                println("${song.title}: clen ${Regex("[?&]clen=(\\d+)").find(address)?.groupValues?.get(1)}, $verdict")
                verdict
            }
            assertTrue(verdicts.none { it == app.noctorium.playback.AddressVerdict.REJECTED }, "$verdicts")
            assertTrue(verdicts.count { it == app.noctorium.playback.AddressVerdict.ACCEPTED } >= 5, "$verdicts")
        }
    }

    @Test
    fun `YouTube Music searches and plays`() = searchesAndPlays(ProviderType.YOUTUBE_MUSIC, "daft punk around the world")

    @Test
    fun `YouTube searches and plays`() = searchesAndPlays(ProviderType.YOUTUBE_VIDEO, "daft punk around the world")

    @Test
    fun `SoundCloud searches and plays`() = searchesAndPlays(ProviderType.SOUNDCLOUD, "lofi study beats")
}
