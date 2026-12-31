package com.example.engine

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.example.chess.ChessGame
import com.example.model.AnalysisResult
import com.example.model.EngineLine
import com.example.model.EngineScore
import com.example.model.PieceColor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

/**
 * Headless Android WebView UCI bridge that executes downloaded single-threaded
 * Stockfish 19.0.2 WASM (`stockfish-19-single.*` or `stockfish-19-lite-single.*`)
 * locally with zero network calls and zero COOP/COEP headers.
 * Falls back cleanly to LocalChessEngine if unavailable or unresponsive.
 */
object StockfishWebViewEngine {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val mutex = Mutex()

    @Volatile
    private var webView: WebView? = null
    @Volatile
    private var activeVariant: StockfishVariant? = null
    @Volatile
    private var readyDeferred: CompletableDeferred<Boolean>? = null
    @Volatile
    private var onUciLine: ((String) -> Unit)? = null

    private const val HOST = "https://engine.local/"

    private class Bridge {
        @JavascriptInterface
        fun onLine(line: String) {
            onUciLine?.invoke(line)
        }

        @JavascriptInterface
        fun onReady() {
            readyDeferred?.complete(true)
        }

        @JavascriptInterface
        fun onError(msg: String) {
            readyDeferred?.complete(false)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun ensureLoaded(context: Context, variant: StockfishVariant): Boolean {
        if (webView != null && activeVariant == variant) return true
        if (!StockfishManager.isInstalled(context, variant)) return false

        shutdown()
        val deferred = CompletableDeferred<Boolean>()
        readyDeferred = deferred
        val appCtx = context.applicationContext
        val dir = StockfishManager.engineDir(appCtx)

        withContext(Dispatchers.Main) {
            try {
                val wv = WebView(appCtx).apply {
                    settings.javaScriptEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.domStorageEnabled = true
                    addJavascriptInterface(Bridge(), "AndroidEngine")
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val url = request?.url?.toString() ?: return null
                            if (!url.startsWith(HOST)) return null
                            val fileName = url.removePrefix(HOST).substringBefore('?')
                            if (fileName != variant.jsFile && fileName != variant.wasmFile) {
                                return WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                            }
                            val file = File(dir, fileName)
                            if (!file.exists()) {
                                return WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
                            }
                            val mime = if (fileName.endsWith(".wasm")) "application/wasm" else "application/javascript"
                            val headers = mapOf(
                                "Access-Control-Allow-Origin" to "*",
                                "Cache-Control" to "no-store"
                            )
                            return WebResourceResponse(mime, "UTF-8", 200, "OK", headers, FileInputStream(file))
                        }
                    }
                }
                val html = """
                    <!DOCTYPE html>
                    <html><head><meta charset="utf-8"></head><body>
                    <script>
                      (function() {
                        try {
                          var w = new Worker('${HOST}${variant.jsFile}');
                          window.__sfWorker = w;
                          w.onmessage = function(e) {
                            var line = (typeof e.data === 'string') ? e.data : String(e.data || '');
                            AndroidEngine.onLine(line);
                            if (line.indexOf('uciok') === 0) {
                              w.postMessage('isready');
                            } else if (line.indexOf('readyok') === 0) {
                              AndroidEngine.onReady();
                            }
                          };
                          w.onerror = function(err) {
                            AndroidEngine.onError(String(err && err.message ? err.message : err));
                          };
                          w.postMessage('uci');
                        } catch (ex) {
                          AndroidEngine.onError(String(ex));
                        }
                      })();
                    </script>
                    </body></html>
                """.trimIndent()
                webView = wv
                activeVariant = variant
                wv.loadDataWithBaseURL(HOST, html, "text/html", "UTF-8", null)
            } catch (e: Exception) {
                deferred.complete(false)
            }
        }

        val initTimeoutMs = if (variant == StockfishVariant.FULL) 45_000L else 25_000L
        val ok = withTimeoutOrNull(initTimeoutMs) { deferred.await() } ?: false
        if (!ok) {
            shutdown()
        }
        return ok
    }

    private fun sendUci(cmd: String) {
        val escaped = cmd.replace("\\", "\\\\").replace("'", "\\'")
        mainHandler.post {
            runCatching {
                webView?.evaluateJavascript(
                    "if (window.__sfWorker) { window.__sfWorker.postMessage('$escaped'); }",
                    null
                )
            }
        }
    }

    fun shutdown() {
        val wv = webView
        webView = null
        activeVariant = null
        onUciLine = null
        mainHandler.post {
            runCatching {
                wv?.evaluateJavascript("if (window.__sfWorker) { window.__sfWorker.terminate(); window.__sfWorker = null; }", null)
                wv?.destroy()
            }
        }
    }

    /**
     * Analyzes a position with the downloaded Stockfish 19 WASM variant.
     * Returns null if unavailable or failed so callers can fall back to LocalChessEngine.
     */
    suspend fun analyzePosition(
        context: Context,
        variant: StockfishVariant,
        fen: String,
        requestedDepth: Int,
        multiPv: Int = 2,
        timeoutMs: Long = 6000L
    ): AnalysisResult? = mutex.withLock {
        val startMs = System.currentTimeMillis()
        if (!ensureLoaded(context, variant)) return null

        val turn = runCatching { ChessGame(fen).turn }.getOrDefault(PieceColor.WHITE)
        val sign = if (turn == PieceColor.WHITE) 1 else -1
        val safeDepth = requestedDepth.coerceIn(4, 18)
        val safeMultiPv = multiPv.coerceIn(1, 3)

        val bestMoveDeferred = CompletableDeferred<String?>()
        val pvMap = ConcurrentHashMap<Int, EngineLine>()
        val highestDepth = AtomicInteger(0)

        onUciLine = { raw ->
            val line = raw.trim()
            if (line.startsWith("info ") && line.contains(" pv ")) {
                parseInfoLine(line, sign)?.let { parsed ->
                    highestDepth.accumulateAndGet(parsed.depth) { prev, next -> maxOf(prev, next) }
                    val prev = pvMap[parsed.multipv]
                    if (prev == null || parsed.depth >= prev.depth) {
                        pvMap[parsed.multipv] = parsed
                    }
                }
            } else if (line.startsWith("bestmove ")) {
                val tokens = line.split(' ')
                val bm = tokens.getOrNull(1)?.takeIf { it != "(none)" && it.length >= 4 }
                bestMoveDeferred.complete(bm)
            }
        }

        sendUci("setoption name MultiPV value $safeMultiPv")
        sendUci("position fen $fen")
        sendUci("go depth $safeDepth")

        var bestMove = withTimeoutOrNull(timeoutMs.coerceAtLeast(1500L)) {
            bestMoveDeferred.await()
        }
        var wedged = false
        if (bestMove == null) {
            // Issue #124 / timeout mitigation from docs/ENGINE.md: stop gracefully & recycle if stuck
            sendUci("stop")
            bestMove = withTimeoutOrNull(1500L) { bestMoveDeferred.await() }
            if (bestMove == null) {
                wedged = true
            }
        }
        onUciLine = null
        if (wedged) {
            shutdown()
        }

        val finalDepth = highestDepth.get()
        val lines = pvMap.entries
            .sortedBy { it.key }
            .map { (_, line) ->
                line.copy(pvSan = uciListToSan(fen, line.pvUci))
            }

        if (lines.isEmpty()) return null
        val top = lines.first()
        return AnalysisResult(
            fen = fen,
            requestedDepth = safeDepth,
            achievedDepth = finalDepth,
            stoppedEarly = finalDepth < safeDepth,
            bestMoveUci = bestMove ?: top.pvUci.firstOrNull(),
            bestMoveSan = top.pvSan.firstOrNull(),
            score = top.score,
            lines = lines,
            analyzedAt = System.currentTimeMillis(),
            durationMs = System.currentTimeMillis() - startMs
        )
    }

    private fun parseInfoLine(line: String, whiteSign: Int): EngineLine? {
        val tokens = line.split(Regex("\\s+"))
        var depth = 0
        var multipv = 1
        var nodes = 0L
        var timeMs = 0L
        var cp: Int? = null
        var mate: Int? = null
        val pv = mutableListOf<String>()

        var i = 0
        while (i < tokens.size) {
            when (tokens[i]) {
                "depth" -> { depth = tokens.getOrNull(i + 1)?.toIntOrNull() ?: 0; i += 2 }
                "multipv" -> { multipv = tokens.getOrNull(i + 1)?.toIntOrNull() ?: 1; i += 2 }
                "nodes" -> { nodes = tokens.getOrNull(i + 1)?.toLongOrNull() ?: 0L; i += 2 }
                "time" -> { timeMs = tokens.getOrNull(i + 1)?.toLongOrNull() ?: 0L; i += 2 }
                "score" -> {
                    val kind = tokens.getOrNull(i + 1)
                    val value = tokens.getOrNull(i + 2)?.toIntOrNull()
                    if (kind == "cp" && value != null) {
                        cp = value * whiteSign
                        mate = null
                    } else if (kind == "mate" && value != null) {
                        mate = value * whiteSign
                        cp = null
                    }
                    i += 3
                }
                "pv" -> {
                    for (j in i + 1 until tokens.size) {
                        val t = tokens[j]
                        if (t.length >= 4 && t[0] in 'a'..'h' && t[1] in '1'..'8') pv.add(t)
                        else break
                    }
                    break
                }
                else -> i++
            }
        }
        if (depth <= 0 || pv.isEmpty()) return null
        return EngineLine(
            multipv = multipv,
            depth = depth,
            score = EngineScore(cp = cp, mate = mate),
            nodes = nodes,
            timeMs = timeMs,
            pvUci = pv
        )
    }

    private fun uciListToSan(fen: String, pvUci: List<String>): List<String> {
        val g = runCatching { ChessGame(fen) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<String>()
        for (uci in pvUci.take(8)) {
            val applied = g.moveUci(uci) ?: break
            out.add(applied.san)
        }
        return out
    }
}
