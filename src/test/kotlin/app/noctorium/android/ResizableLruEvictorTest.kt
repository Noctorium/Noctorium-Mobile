package app.noctorium.android

import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheSpan
import java.io.File
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals

@androidx.annotation.OptIn(UnstableApi::class)
class ResizableLruEvictorTest {
    private val removed = mutableListOf<String>()
    private val evictor = ResizableLruEvictor(300)

    /** A cache that only removes: what the evictor asks of one. */
    private val cache: Cache = Proxy.newProxyInstance(Cache::class.java.classLoader, arrayOf(Cache::class.java)) { self, method, args ->
        if (method.name == "removeSpan") {
            val span = args[0] as CacheSpan
            removed += span.key
            evictor.onSpanRemoved(self as Cache, span)
        }
        null
    } as Cache

    private fun span(key: String, length: Long, touched: Long) = CacheSpan(key, 0, length, touched, File("$key.span"))

    @Test
    fun `the songs played longest ago go first, and a smaller size makes room at once`() {
        evictor.onSpanAdded(cache, span("a", 100, 1))
        evictor.onSpanAdded(cache, span("b", 100, 2))
        evictor.onSpanAdded(cache, span("c", 100, 3))
        assertEquals(emptyList(), removed)
        evictor.onSpanAdded(cache, span("d", 100, 4))
        assertEquals(listOf("a"), removed)

        evictor.maxBytes = 150
        evictor.evict(cache, 0)
        assertEquals(listOf("a", "b", "c"), removed)
    }
}
