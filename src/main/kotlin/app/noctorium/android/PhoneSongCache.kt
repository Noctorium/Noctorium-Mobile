package app.noctorium.android

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheEvictor
import androidx.media3.datasource.cache.CacheSpan
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.SimpleCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import app.noctorium.domain.Track
import app.noctorium.playback.SongCache
import java.io.File
import java.util.TreeSet

/**
 * The phone's song cache: Media3's own, so a song is written as it streams and nothing is fetched twice. One for the
 * process, as Media3 allows only one on a folder. Only a song's own file is kept, by the song rather than by its
 * address -- which changes each time it is looked up -- and never a station or a playlist of pieces (HLS).
 */
@OptIn(UnstableApi::class)
internal object PhoneSongCache {
    private const val PREFIX = "song:"
    @Volatile var on: Boolean = true
    private val evictor = ResizableLruEvictor(SongCache.DEFAULT_MB * SongCache.MB)
    @Volatile private var cache: SimpleCache? = null

    fun cache(context: Context): SimpleCache = cache ?: synchronized(this) {
        cache ?: SimpleCache(File(context.cacheDir, "songs"), evictor, StandaloneDatabaseProvider(context.applicationContext)).also { cache = it }
    }

    fun resize(context: Context, maxBytes: Long) {
        evictor.maxBytes = maxBytes
        val cache = cache(context)
        synchronized(cache) { evictor.evict(cache, 0) }
    }

    /** The key a song is kept under, or null when it is not to be kept: the cache off, a station, or HLS. */
    fun keyFor(track: Track, source: String): String? =
        if (on && SongCache.keeps(track) && source.startsWith("http") && !source.contains("m3u8")) PREFIX + track.queueKey else null

    /** An address the player can play the kept song from with no network, when the whole of it is kept. */
    fun wholeSong(context: Context, track: Track): String? {
        if (!on || !SongCache.keeps(track)) return null
        val cache = cache(context)
        val key = PREFIX + track.queueKey
        val length = ContentMetadata.getContentLength(cache.getContentMetadata(key))
        return if (length > 0 && cache.isCached(key, 0, length)) "noctorium-cache://" + Uri.encode(track.queueKey) else null
    }

    /**
     * Saves [track] whole from [source] through [upstream] -- the player's own requests, Range and all -- so its next
     * play is [wholeSong]. Stops when the coroutine is cancelled; what was saved stays for the player to go on from.
     */
    suspend fun loadAhead(context: Context, track: Track, source: String, upstream: DataSource.Factory) {
        val key = keyFor(track, source) ?: return
        if (wholeSong(context, track) != null) return
        val reader = CacheDataSource.Factory().setCache(cache(context)).setUpstreamDataSourceFactory(upstream).createDataSource()
        val writer = CacheWriter(reader, DataSpec.Builder().setUri(source).setKey(key).build(), null, null)
        runInterruptible(Dispatchers.IO) { writer.cache() }
    }

    fun bytes(context: Context): Long = cache(context).cacheSpace

    fun clear(context: Context) {
        val cache = cache(context)
        cache.keys.toList().forEach(cache::removeResource)
    }

    /** Requests for a kept song go through the cache, everything else straight to [plain]. */
    fun dataSources(context: Context, plain: DataSource.Factory): DataSource.Factory {
        val cached = CacheDataSource.Factory()
            .setCache(cache(context))
            .setUpstreamDataSourceFactory(plain)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        return DataSource.Factory { Switching(cached.createDataSource(), plain.createDataSource()) }
    }

    private class Switching(private val cached: DataSource, private val plain: DataSource) : DataSource {
        private var current: DataSource? = null
        override fun addTransferListener(transferListener: TransferListener) {
            cached.addTransferListener(transferListener)
            plain.addTransferListener(transferListener)
        }
        override fun open(dataSpec: DataSpec): Long =
            (if (dataSpec.key?.startsWith(PREFIX) == true) cached else plain).also { current = it }.open(dataSpec)
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int = current?.read(buffer, offset, length) ?: C.RESULT_END_OF_INPUT
        override fun getUri(): Uri? = current?.uri
        override fun getResponseHeaders(): Map<String, List<String>> = current?.responseHeaders ?: emptyMap()
        override fun close() {
            try { current?.close() } finally { current = null }
        }
    }
}

/** Media3's least-recently-used evictor, with a size that can change while the cache is open. */
@OptIn(UnstableApi::class)
internal class ResizableLruEvictor(@Volatile var maxBytes: Long) : CacheEvictor {
    private val spans = TreeSet<CacheSpan>(compareBy<CacheSpan> { it.lastTouchTimestamp }.thenBy { it })
    private var size = 0L

    override fun requiresCacheSpanTouches() = true
    override fun onCacheInitialized() = Unit
    override fun onStartFile(cache: Cache, key: String, position: Long, length: Long) {
        if (length != C.LENGTH_UNSET.toLong()) evict(cache, length)
    }
    override fun onSpanAdded(cache: Cache, span: CacheSpan) {
        spans.add(span)
        size += span.length
        evict(cache, 0)
    }
    override fun onSpanRemoved(cache: Cache, span: CacheSpan) {
        spans.remove(span)
        size -= span.length
    }
    override fun onSpanTouched(cache: Cache, oldSpan: CacheSpan, newSpan: CacheSpan) {
        onSpanRemoved(cache, oldSpan)
        onSpanAdded(cache, newSpan)
    }

    fun evict(cache: Cache, required: Long) {
        while (size + required > maxBytes && spans.isNotEmpty()) cache.removeSpan(spans.first())
    }
}
