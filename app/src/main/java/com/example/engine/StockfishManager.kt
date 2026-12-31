package com.example.engine

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

enum class StockfishVariant(
    val id: String,
    val displayName: String,
    val displayNameFa: String,
    val jsFile: String,
    val wasmFile: String,
    val expectedWasmBytes: Long,
    val approxSizeMb: String
) {
    LITE(
        id = "stockfish_lite",
        displayName = "Stockfish 19 Lite",
        displayNameFa = "استاک‌فیش ۱۹ لایت (سریع)",
        jsFile = "stockfish-19-lite-single.js",
        wasmFile = "stockfish-19-lite-single.wasm",
        expectedWasmBytes = 1_845_971L,
        approxSizeMb = "1.8 MB"
    ),
    FULL(
        id = "stockfish_full",
        displayName = "Stockfish 19 Full (NNUE)",
        displayNameFa = "استاک‌فیش ۱۹ کامل (قوی‌ترین)",
        jsFile = "stockfish-19-single.js",
        wasmFile = "stockfish-19-single.wasm",
        expectedWasmBytes = 99_169_054L,
        approxSizeMb = "94.6 MB"
    );

    companion object {
        const val RELEASE_BASE_URL = "https://github.com/nmrugg/stockfish.js/releases/download/v19.0.2"
    }
}

data class StockfishDownloadState(
    val downloadingVariant: StockfishVariant? = null,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val statusFa: String = "",
    val statusEn: String = "",
    val errorFa: String? = null,
    val errorEn: String? = null,
    val liteInstalled: Boolean = false,
    val fullInstalled: Boolean = false
) {
    val progress: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * Manages real on-demand downloads of the official single-threaded Stockfish 19.0.2 WASM
 * binaries into app-private storage (`filesDir/engine/`). Zero fake progress, atomic file swap.
 */
object StockfishManager {
    private val _state = MutableStateFlow(StockfishDownloadState())
    val state: StateFlow<StockfishDownloadState> = _state.asStateFlow()

    @Volatile
    private var cancelRequested = false

    fun engineDir(context: Context): File = File(context.filesDir, "engine").also {
        if (!it.exists()) it.mkdirs()
    }

    fun isInstalled(context: Context, variant: StockfishVariant): Boolean {
        val dir = engineDir(context)
        val js = File(dir, variant.jsFile)
        val wasm = File(dir, variant.wasmFile)
        return js.exists() && js.length() > 10_000L && wasm.exists() && wasm.length() > 500_000L
    }

    fun refreshInstalled(context: Context) {
        _state.value = _state.value.copy(
            liteInstalled = isInstalled(context, StockfishVariant.LITE),
            fullInstalled = isInstalled(context, StockfishVariant.FULL)
        )
    }

    fun resolveActiveVariant(context: Context, engineMode: String): StockfishVariant? = when (engineMode) {
        "local" -> null
        "stockfish_full" -> if (isInstalled(context, StockfishVariant.FULL)) StockfishVariant.FULL else null
        "stockfish_lite" -> if (isInstalled(context, StockfishVariant.LITE)) StockfishVariant.LITE else null
        else -> when {
            isInstalled(context, StockfishVariant.FULL) -> StockfishVariant.FULL
            isInstalled(context, StockfishVariant.LITE) -> StockfishVariant.LITE
            else -> null
        }
    }

    fun activeEngineLabel(context: Context, engineMode: String, isFa: Boolean): String {
        val v = resolveActiveVariant(context, engineMode)
        return when {
            v != null -> if (isFa) v.displayNameFa else v.displayName
            else -> if (isFa) "موتور آفلاین داخلی (Kotlin)" else "Local Kotlin Engine"
        }
    }

    fun requestCancel() {
        cancelRequested = true
    }

    fun deleteVariant(context: Context, variant: StockfishVariant) {
        val dir = engineDir(context)
        runCatching { File(dir, variant.jsFile).delete() }
        runCatching { File(dir, variant.wasmFile).delete() }
        runCatching { File(dir, "${variant.jsFile}.part").delete() }
        runCatching { File(dir, "${variant.wasmFile}.part").delete() }
        refreshInstalled(context)
    }

    suspend fun downloadVariant(context: Context, variant: StockfishVariant): Result<Unit> =
        withContext(Dispatchers.IO) {
            cancelRequested = false
            val dir = engineDir(context)
            val totalExpected = variant.expectedWasmBytes + 30_000L
            _state.value = _state.value.copy(
                downloadingVariant = variant,
                downloadedBytes = 0L,
                totalBytes = totalExpected,
                statusFa = "در حال اتصال به GitHub Releases...",
                statusEn = "Connecting to GitHub Releases...",
                errorFa = null,
                errorEn = null
            )

            try {
                // 1) JS worker loader
                val jsPart = File(dir, "${variant.jsFile}.part")
                val jsFinal = File(dir, variant.jsFile)
                downloadFileWithRedirects(
                    urlStr = "${StockfishVariant.RELEASE_BASE_URL}/${variant.jsFile}",
                    target = jsPart
                ) { _, _ ->
                    // Small 28 KB loader
                }
                if (cancelRequested) throw CancellationException("Download canceled")
                if (jsFinal.exists()) jsFinal.delete()
                if (!jsPart.renameTo(jsFinal)) {
                    jsPart.copyTo(jsFinal, overwrite = true)
                    jsPart.delete()
                }

                // 2) WASM binary
                val wasmPart = File(dir, "${variant.wasmFile}.part")
                val wasmFinal = File(dir, variant.wasmFile)
                _state.value = _state.value.copy(
                    statusFa = "در حال دانلود ${variant.displayNameFa}...",
                    statusEn = "Downloading ${variant.displayName}..."
                )
                downloadFileWithRedirects(
                    urlStr = "${StockfishVariant.RELEASE_BASE_URL}/${variant.wasmFile}",
                    target = wasmPart
                ) { done, total ->
                    val realTotal = if (total > 0L) total else variant.expectedWasmBytes
                    _state.value = _state.value.copy(
                        downloadedBytes = done,
                        totalBytes = realTotal
                    )
                }
                if (cancelRequested) throw CancellationException("Download canceled")
                if (wasmPart.length() < 500_000L) {
                    throw IllegalStateException("Downloaded WASM file is incomplete (${wasmPart.length()} bytes).")
                }
                if (wasmFinal.exists()) wasmFinal.delete()
                if (!wasmPart.renameTo(wasmFinal)) {
                    wasmPart.copyTo(wasmFinal, overwrite = true)
                    wasmPart.delete()
                }

                _state.value = _state.value.copy(
                    downloadingVariant = null,
                    downloadedBytes = totalExpected,
                    totalBytes = totalExpected,
                    statusFa = "${variant.displayNameFa} با موفقیت نصب شد.",
                    statusEn = "${variant.displayName} installed successfully.",
                    liteInstalled = isInstalled(context, StockfishVariant.LITE),
                    fullInstalled = isInstalled(context, StockfishVariant.FULL)
                )
                Result.success(Unit)
            } catch (ce: CancellationException) {
                runCatching { File(dir, "${variant.jsFile}.part").delete() }
                runCatching { File(dir, "${variant.wasmFile}.part").delete() }
                _state.value = _state.value.copy(
                    downloadingVariant = null,
                    statusFa = "دانلود لغو شد.",
                    statusEn = "Download canceled.",
                    liteInstalled = isInstalled(context, StockfishVariant.LITE),
                    fullInstalled = isInstalled(context, StockfishVariant.FULL)
                )
                Result.failure(ce)
            } catch (e: Exception) {
                runCatching { File(dir, "${variant.jsFile}.part").delete() }
                runCatching { File(dir, "${variant.wasmFile}.part").delete() }
                val msg = e.localizedMessage ?: "Network error"
                _state.value = _state.value.copy(
                    downloadingVariant = null,
                    errorFa = "خطا در دانلود موتور: $msg",
                    errorEn = "Engine download failed: $msg",
                    liteInstalled = isInstalled(context, StockfishVariant.LITE),
                    fullInstalled = isInstalled(context, StockfishVariant.FULL)
                )
                Result.failure(e)
            }
        }

    private fun downloadFileWithRedirects(
        urlStr: String,
        target: File,
        onBytes: (Long, Long) -> Unit
    ) {
        var currentUrl = urlStr
        var redirects = 0
        var conn: HttpURLConnection? = null
        try {
            while (redirects < 8) {
                val url = URL(currentUrl)
                conn = (url.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 20_000
                    readTimeout = 45_000
                    setRequestProperty("User-Agent", "ChessEvolutionAI-Android/1.0")
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val loc = conn.getHeaderField("Location")
                        ?: throw IllegalStateException("Redirect missing Location header")
                    conn.disconnect()
                    currentUrl = URL(url, loc).toString()
                    redirects++
                    continue
                }
                if (code !in 200..299) {
                    throw IllegalStateException("HTTP $code while downloading Stockfish")
                }
                val total = conn.contentLengthLong
                conn.inputStream.use { input ->
                    FileOutputStream(target).use { output ->
                        val buf = ByteArray(32 * 1024)
                        var totalRead = 0L
                        var lastEmit = 0L
                        while (true) {
                            if (cancelRequested) throw CancellationException("Canceled")
                            val n = input.read(buf)
                            if (n < 0) break
                            output.write(buf, 0, n)
                            totalRead += n
                            val now = System.currentTimeMillis()
                            if (now - lastEmit >= 120L || (total > 0 && totalRead >= total)) {
                                lastEmit = now
                                onBytes(totalRead, total)
                            }
                        }
                        output.flush()
                    }
                }
                return
            }
            throw IllegalStateException("Too many redirects")
        } finally {
            conn?.disconnect()
        }
    }
}
