package com.prayoglens.predict.ui

import android.content.Context
import android.os.StatFs
import com.prayoglens.slm.ModelLocator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.net.UnknownHostException
import kotlin.coroutines.coroutineContext

sealed interface ModelDownloadState {
    data object NotInstalled : ModelDownloadState
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long, val mbPerSec: Double) : ModelDownloadState
    data object Verifying : ModelDownloadState
    data class Ready(val fileName: String, val sizeMb: Double) : ModelDownloadState
    data class Error(val message: String) : ModelDownloadState
}

/**
 * One-tap, resumable download of the offline Qwen coach. The network is touched only inside [start];
 * an already-installed model is never overwritten. A `.part` file is kept on cancel/failure so the
 * next [start] resumes with a `Range` request.
 */
class ModelDownloadManager(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    @Volatile private var live: HttpURLConnection? = null
    private val _state = MutableStateFlow<ModelDownloadState>(ModelDownloadState.NotInstalled)
    val state: StateFlow<ModelDownloadState> = _state.asStateFlow()

    /** True once a download finished in this process; the running coach engine was built before it existed. */
    @Volatile var completedThisSession = false
        private set

    private fun dir(): File? = context.getExternalFilesDir("models")

    fun refresh() {
        if (job?.isActive == true) return
        val existing = ModelLocator.find(dir())
        _state.value = if (existing != null) ready(existing) else ModelDownloadState.NotInstalled
    }

    fun start() {
        if (job?.isActive == true) return
        val d = dir() ?: return fail("Storage unavailable.")
        ModelLocator.find(d)?.let { _state.value = ready(it); return }
        val free = runCatching { StatFs(d.path).availableBytes }.getOrDefault(Long.MAX_VALUE)
        if (free < MIN_FREE_BYTES) return fail("Need 2 GB free storage; only ${free / MB} MB available.")
        job = scope.launch {
            try {
                d.mkdirs()
                download(File(d, "$FILE_NAME.part"), File(d, FILE_NAME))
            } catch (e: UnknownHostException) {
                fail(NO_INTERNET)
            } catch (e: IOException) {
                if (isActive) fail("$NO_INTERNET (${e.message ?: "I/O error"})")
            }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        runCatching { live?.disconnect() } // unblocks a read stuck on a stalled socket
        _state.value = ModelDownloadState.NotInstalled
    }

    fun hasPartial(): Boolean = File(dir() ?: return false, "$FILE_NAME.part").let { it.isFile && it.length() > 0 }

    private suspend fun download(part: File, target: File) = withContext(Dispatchers.IO) {
        var offset = if (part.isFile) part.length() else 0L
        val conn = open(URL(URL_STR), offset).also { live = it }
        try {
            val code = conn.responseCode
            if (code == 416 && offset > 0) { part.delete(); offset = 0 }
            else if (code != 200 && code != 206) throw IOException("HTTP $code")
            if (code == 200) offset = 0 // server ignored Range: restart
            val expected = conn.contentLengthLong.let { if (it > 0) it + offset else -1L }
            RandomAccessFile(part, "rw").use { raf ->
                raf.setLength(offset); raf.seek(offset)
                val buf = ByteArray(64 * 1024)
                var done = offset
                val t0 = System.nanoTime(); val startBytes = done
                var lastEmit = 0L
                conn.inputStream.use { ins ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val n = ins.read(buf)
                        if (n < 0) break
                        raf.write(buf, 0, n); done += n
                        val now = System.nanoTime()
                        if (now - lastEmit > 300_000_000L) {
                            lastEmit = now
                            val mbps = (done - startBytes) / MB.toDouble() / ((now - t0) / 1e9).coerceAtLeast(0.001)
                            _state.value = ModelDownloadState.Downloading(done, expected, mbps)
                        }
                    }
                }
            }
            _state.value = ModelDownloadState.Verifying
            val size = part.length()
            if (size < ModelLocator.MIN_BYTES || (expected > 0 && size != expected)) {
                fail("Download incomplete (${size / MB} MB). Tap Retry to resume.")
                return@withContext
            }
            if (!part.renameTo(target)) { fail("Could not finalize the model file."); return@withContext }
            completedThisSession = true
            _state.value = ready(target)
        } finally {
            conn.disconnect()
        }
    }

    /** Manual redirect loop (HF redirects to a CDN on another host, which drops nothing we need). */
    private fun open(first: URL, offset: Long): HttpURLConnection {
        var url = first
        repeat(8) {
            val c = url.openConnection() as HttpURLConnection
            c.instanceFollowRedirects = false
            c.connectTimeout = 15_000; c.readTimeout = 30_000
            if (offset > 0) c.setRequestProperty("Range", "bytes=$offset-")
            val code = c.responseCode
            if (code in REDIRECTS) {
                val loc = c.getHeaderField("Location") ?: throw IOException("Redirect without Location")
                url = URL(url, loc); c.disconnect()
            } else return c
        }
        throw IOException("Too many redirects")
    }

    private fun ready(f: File) = ModelDownloadState.Ready(f.name, f.length() / MB.toDouble())
    private fun fail(msg: String) { _state.value = ModelDownloadState.Error(msg) }

    companion object {
        const val FILE_NAME = "Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.litertlm"
        const val URL_STR = "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/main/$FILE_NAME"
        const val NO_INTERNET = "No internet — connect to Wi-Fi to download the ~1.4 GB coach. The offline template coach still works."
        private const val MB = 1024L * 1024
        private const val MIN_FREE_BYTES = 2L * 1024 * 1024 * 1024
        private val REDIRECTS = setOf(301, 302, 303, 307, 308)

        @Volatile private var instance: ModelDownloadManager? = null
        fun get(context: Context): ModelDownloadManager =
            instance ?: synchronized(this) { instance ?: ModelDownloadManager(context.applicationContext).also { instance = it } }
    }
}
