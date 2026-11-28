package app.wave.music.data

import app.wave.music.playback.NowPlaying
import app.wave.music.platform.WavePlatform
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

/** Saves songs on the phone so they play with no connection (Android does the saving). */
interface DownloadEngine {
    /** Saves [song]'s audio; [progress] goes 0..1. Returns whether it finished. */
    suspend fun save(song: NowPlaying, progress: (Float) -> Unit): Boolean
    fun remove(videoId: String)
    /** Bytes the saved songs take. */
    fun bytes(): Long
    fun removeAll()
}

/**
 * Your downloads: songs saved on this phone that play with no connection. They're kept apart from
 * the songs Wave saves on its own while you listen, so the storage limit never clears them.
 */
object Downloads {
    var engine: DownloadEngine? = null

    private val _songs = MutableStateFlow<List<NowPlaying>>(emptyList())
    /** Downloaded songs, newest first. */
    val songs: StateFlow<List<NowPlaying>> = _songs.asStateFlow()

    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    /** Songs downloading now (and waiting), with how far along they are. */
    val progress: StateFlow<Map<String, Float>> = _progress.asStateFlow()

    private val file get() = File(WavePlatform.current.dataDir, "downloads.txt")
    private val queue = ArrayDeque<NowPlaying>()
    private val queued = java.util.concurrent.ConcurrentHashMap<String, NowPlaying>()

    /** A song on its way (for its title and art while it downloads). */
    fun queuedSong(videoId: String): NowPlaying? = queued[videoId]
    private var working = false
    private val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)

    fun isDownloaded(videoId: String) = _songs.value.any { it.videoId == videoId }

    fun load() {
        if (_songs.value.isNotEmpty()) return
        _songs.value = runCatching {
            file.readLines().mapNotNull { line ->
                val p = line.split('\t')
                if (p.size < 3) null else NowPlaying(p[0], p[1], p[2], p.getOrNull(3)?.ifBlank { null }, album = p.getOrNull(4)?.ifBlank { null }, durationMs = p.getOrNull(5)?.toLongOrNull())
            }
        }.getOrDefault(emptyList())
    }

    private fun save() {
        runCatching {
            file.writeText(_songs.value.joinToString("\n") { s ->
                listOf(s.videoId, s.title, s.artist, s.artworkUrl.orEmpty(), s.album.orEmpty(), s.durationMs?.toString().orEmpty())
                    .joinToString("\t") { it.replace('\t', ' ').replace('\n', ' ') }
            })
        }
    }

    /** Loads a list's songs in the background (it outlives the menu that asked), then downloads them. */
    fun addFrom(load: suspend () -> List<NowPlaying>?) {
        app.wave.music.ui.components.Notices.show(app.wave.music.i18n.tr("Getting the songs…"))
        scope.launch {
            val songs = runCatching { load() }.getOrNull()
            if (songs.isNullOrEmpty()) app.wave.music.ui.components.Notices.show(app.wave.music.i18n.tr("Couldn't load the songs"))
            else add(songs.distinctBy { it.videoId }.take(200))
        }
    }

    /** Downloads [songs] (ones already saved or on their way are skipped). */
    fun add(songs: List<NowPlaying>) {
        val eng = engine ?: run { app.wave.music.ui.components.Notices.show(app.wave.music.i18n.tr("Downloads work in the Android app")); return }
        load()
        val fresh = songs.filter { s -> !isDownloaded(s.videoId) && s.videoId !in _progress.value && !isRadioId(s.videoId) }.distinctBy { it.videoId }
        if (fresh.isEmpty()) return
        fresh.forEach { queued[it.videoId] = it }
        _progress.update { it + fresh.associate { s -> s.videoId to 0f } }
        val start = synchronized(queue) {
            fresh.forEach { queue.addLast(it) }
            (!working).also { working = true }
        }
        app.wave.music.ui.components.Notices.show(
            if (fresh.size == 1) app.wave.music.i18n.tr("Downloading {0}").replace("{0}", fresh[0].title)
            else app.wave.music.i18n.tr("Downloading {0} songs").replace("{0}", fresh.size.toString()),
        )
        if (start) scope.launch { run(eng) }
    }

    private suspend fun run(eng: DownloadEngine) {
        var failed = 0
        while (true) {
            // Taking the last song and marking the worker idle happen together, so nothing added meanwhile gets stranded.
            val song = synchronized(queue) { queue.removeFirstOrNull().also { if (it == null) working = false } } ?: break
            if (song.videoId !in _progress.value) continue // cancelled
            val ok = runCatching { eng.save(song) { p -> _progress.update { m -> if (song.videoId in m) m + (song.videoId to p) else m } } }.getOrDefault(false)
            val wanted = song.videoId in _progress.value
            _progress.update { it - song.videoId }
            queued.remove(song.videoId)
            when {
                ok && wanted -> { _songs.update { list -> listOf(song) + list.filter { it.videoId != song.videoId } }; save() }
                ok -> eng.remove(song.videoId)
                wanted -> failed++
            }
        }
        if (failed > 0) app.wave.music.ui.components.Notices.show(
            if (failed == 1) app.wave.music.i18n.tr("A song couldn't be downloaded") else app.wave.music.i18n.tr("{0} songs couldn't be downloaded").replace("{0}", failed.toString()),
        )
    }

    /** Removes a download (or stops one on its way). */
    fun remove(videoId: String) {
        _progress.update { it - videoId }
        _songs.update { list -> list.filter { it.videoId != videoId } }
        save()
        engine?.remove(videoId)
    }

    fun removeAll() {
        _progress.value = emptyMap()
        synchronized(queue) { queue.clear() }
        _songs.value = emptyList()
        save()
        engine?.removeAll()
    }

    fun bytes(): Long = engine?.bytes() ?: 0L
}
