package app.noctorium.android

import kotlin.test.Test
import kotlin.test.assertEquals

/** What the player adds to its own requests: a range for a whole YouTube song, and nothing else. */
class MediaRequestsTest {

    @Test
    fun `a YouTube song from its start is asked for with a range, and nothing else is`() {
        assertEquals(mapOf("Range" to "bytes=0-"), mediaRequestHeaders("rr3---sn-made-up.googlevideo.com", whole = true))
        assertEquals(emptyMap(), mediaRequestHeaders("rr3---sn-made-up.googlevideo.com", whole = false))
        assertEquals(emptyMap(), mediaRequestHeaders("cf-media.sndcdn.com", whole = true))
        assertEquals(emptyMap(), mediaRequestHeaders("googlevideo.com.example.org", whole = true))
        assertEquals(emptyMap(), mediaRequestHeaders(null, whole = true))
    }

    @Test
    fun `an address's host is read, and a broken one has none`() {
        assertEquals("cf-media.sndcdn.com", hostOf("https://cf-media.sndcdn.com/made-up/index.m3u8?a=1"))
        assertEquals(null, hostOf("not an address"))
    }
}
