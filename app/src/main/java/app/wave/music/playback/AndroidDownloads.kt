package app.wave.music.playback

import android.content.Context
import android.net.ConnectivityManager
import androidx.core.net.toUri
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import app.wave.music.data.DownloadEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.io.File

/**
 * Downloads on Android: each song's audio saved whole in its own store (in the app's files, never
 * cleared by the storage limit), under the song's id, the same key playback reads by. Playback
 * checks this store first, so a downloaded song plays with no connection.
 */
class AndroidDownloads(private val context: Context) : DownloadEngine {
    private val http by lazy { OkHttpDataSource.Factory(OkHttpClient.Builder().build()) }

    override suspend fun save(song: NowPlaying, progress: (Float) -> Unit): Boolean = withContext(Dispatchers.IO) {
        val cache = store(context)
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        // The best audio for keeps, whatever the connection.
        val data = StreamResolver.playerResponseForPlayback(videoId = song.videoId, audioQuality = AudioQuality.HIGH, connectivityManager = connectivity).getOrNull()
            ?: return@withContext false
        val length = data.format.contentLength ?: -1L
        val hints = buildMap {
            putAll(data.streamHeaders)
            if (data.requireBoundedRange || data.useRangeChunks) put(StreamDataSource.CHUNK, data.rangeChunkSizeBytes.toString())
            if (length > 0) put(StreamDataSource.LENGTH, length.toString())
        }
        val source = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(StreamDataSource.Factory(http))
            .createDataSource()
        val spec = DataSpec.Builder().setUri(data.streamUrl.toUri()).setKey(song.videoId).setHttpRequestHeaders(hints).build()
        runCatching {
            CacheWriter(source, spec, null) { requested, cached, _ ->
                if (requested > 0) progress((cached.toFloat() / requested).coerceIn(0f, 1f))
            }.cache()
            true
        }.getOrElse {
            runCatching { cache.removeResource(song.videoId) }
            false
        }
    }

    override fun remove(videoId: String) {
        runCatching { store(context).removeResource(videoId) }
    }

    override fun bytes(): Long = runCatching { store(context).cacheSpace }.getOrDefault(0L)

    override fun removeAll() {
        val cache = store(context)
        runCatching { cache.keys.toList().forEach(cache::removeResource) }
    }

    companion object {
        @Volatile private var cache: SimpleCache? = null

        /** The downloads' store (one for the whole app: player and downloads share it). */
        fun store(context: Context): SimpleCache = cache ?: synchronized(this) {
            cache ?: SimpleCache(File(context.filesDir, "downloads"), NoOpCacheEvictor(), StandaloneDatabaseProvider(context.applicationContext)).also { cache = it }
        }
    }
}
