package raito.theme

import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.DefaultLifecycleObserver
import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

// RK --> Downloads themes from a hosted index.json and applies them without an app update.
//
// index.json:
// { "schema": 1, "force": "raito.christmas" | null,
//   "themes": [ { "id": "raito.christmas", "name": "Christmas", "version": "1.0.0",
//                 "url": "christmas.raito-theme" (relative to index.json or absolute https),
//                 "sha256": "<hex of the .raito-theme file>" } ] }
// Only the developer decides which theme is live: "force" names it, null turns every event theme off.
// There is no picker for users on purpose.
//
// Nothing here touches Injekt/Metro on purpose: init() is one call from App.onCreate and the store is
// self-contained, so it can be removed by deleting this package and the three RK hooks.
object RemoteThemeStore {
    /** Where themes are read from. Override at runtime (debug builds) with setSourceUrl() to test without changing code. */
    const val DEFAULT_INDEX_URL = "https://raw.githubusercontent.com/sinshianes-cmyk/Raito/themes/themes/index.json"
    private const val MAX_PACKAGE_BYTES = 3L * 1024 * 1024
    private const val MAX_INDEX_BYTES = 256L * 1024
    private const val REFRESH_MS = 20L * 1000 // check on (almost) every app open

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var dir: File
    private lateinit var prefs: SharedPreferences
    private var debuggable = false

    private val _active = MutableStateFlow<RemoteTheme?>(null)
    /** The theme to draw right now, or null for the app's own default. */
    val active: StateFlow<RemoteTheme?> = _active

    private val _installed = MutableStateFlow<List<RemoteTheme>>(emptyList())
    val installed: StateFlow<List<RemoteTheme>> = _installed

    sealed interface Update {
        data object Idle : Update
        /** progress 0..1, or -1 while the size is unknown */
        data class Downloading(val name: String, val progress: Float) : Update
        /** Stored and verified. The overlay shows it in its own colours, then calls commit(). */
        data class Ready(val theme: RemoteTheme) : Update
        data class Failed(val name: String) : Update
    }
    private val _update = MutableStateFlow<Update>(Update.Idle)
    val update: StateFlow<Update> = _update

    /** The splash plays once per app start. */
    @Volatile var splashShown = false

    private val busy = java.util.concurrent.atomic.AtomicBoolean(false)

    /** Applies a downloaded theme to the running app. Safe to call more than once. */
    fun commit() {
        val ready = _update.value as? Update.Ready ?: return
        splashShown = true // the download screen already introduced it
        _active.value = ready.theme
        _update.value = Update.Idle
    }

    /** Hides the download or error screen; a running download carries on and applies itself quietly. */
    fun dismiss() {
        hidden = true
        _update.value = Update.Idle
    }

    @Volatile private var hidden = false

    private val _status = MutableStateFlow("")
    val status: StateFlow<String> = _status

    fun init(context: Context) {
        debuggable = context.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
        dir = File(context.filesDir, "remote-themes").also { it.mkdirs() }
        prefs = context.getSharedPreferences("raito_remote_themes", Context.MODE_PRIVATE)
        _installed.value = loadInstalled()
        resolveActive(forced = null)
        if (debuggable) watchPreview(context)
        // Checks on launch and every time the app comes back to the foreground
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    if (System.currentTimeMillis() - prefs.getLong("lastRefresh", 0) > REFRESH_MS) refresh()
                }
            },
        )
    }

    /**
     * Debug builds only: Theme Studio's "Live preview" writes files/raito-theme-preview.json over adb (run-as).
     * This polls that file and draws it instantly, with no download and no restart. Deleting it (Stop live preview) restores the real theme.
     */
    private fun watchPreview(context: Context) {
        val file = File(context.filesDir, "raito-theme-preview.json")
        scope.launch {
            var seen = 0L
            var previewing = false
            while (true) {
                kotlinx.coroutines.delay(500)
                runCatching {
                    if (file.exists()) {
                        val stamp = file.lastModified() xor file.length()
                        if (stamp != seen) {
                            seen = stamp
                            _active.value = RemoteThemeParser.parse("studio.preview", "Studio preview", file.readText(), null)
                            previewing = true
                            _status.value = "Studio live preview applied"
                        }
                    } else if (previewing) {
                        previewing = false; seen = 0L
                        resolveActive(null)
                    }
                }.onFailure { _status.value = "Preview skipped: ${it.message}" }
            }
        }
    }

    var sourceUrl: String
        get() = prefs.getString("source", null) ?: DEFAULT_INDEX_URL
        private set(v) { prefs.edit().putString("source", v).apply() }

    /** Point the app at another index (a test branch, a gist, a tunnel to your PC). Empty resets to the default. */
    fun setSourceUrl(url: String) {
        sourceUrl = url.ifBlank { DEFAULT_INDEX_URL }
        prefs.edit().remove("lastRefresh").apply()
        refresh()
    }

    fun refresh() {
        if (!busy.compareAndSet(false, true)) return
        hidden = false
        scope.launch {
            try {
                _status.value = "Checking for themes…"
                val index = JSONObject(fetchText(bust(sourceUrl, System.currentTimeMillis().toString()), MAX_INDEX_BYTES))
                val base = sourceUrl.substringBeforeLast('/') + "/"
                val themes = index.getJSONArray("themes")
                val keep = mutableSetOf<String>()
                val todo = mutableListOf<Triple<String, String, Pair<String, String>>>() // id, name, (url, sha)
                for (i in 0 until themes.length()) {
                    val e = themes.getJSONObject(i)
                    val id = e.getString("id")
                    val sha = e.getString("sha256").lowercase()
                    keep += id
                    if (File(File(dir, id), ".sha").takeIf { it.exists() }?.readText() != sha) {
                        todo += Triple(id, e.optString("name", id), bust(absolute(base, e.getString("url")), sha.take(12)) to sha)
                    }
                }
                val forced = index.optString("force").takeIf { it.isNotBlank() && it != "null" }
                // Only download what the live event needs; other packages wait until they are switched on
                var failed: String? = null
                todo.firstOrNull { it.first == forced }?.let { (id, name, src) ->
                    fun show(state: Update) { if (!hidden) _update.value = state }
                    show(Update.Downloading(name, 0f))
                    var error: Throwable? = null
                    for (attempt in 1..3) {
                        error = runCatching {
                            install(id, name, src.first, src.second) { f -> show(Update.Downloading(name, f)) }
                        }.exceptionOrNull()
                        if (error == null) break
                        kotlinx.coroutines.delay(1000L * attempt)
                    }
                    error?.let {
                        failed = name
                        _status.value = "Theme $id skipped: ${it.message}"
                    }
                }
                dir.listFiles()?.filter { it.isDirectory && it.name !in keep }?.forEach { it.deleteRecursively() }
                prefs.edit().putString("forced", forced).apply()
                _installed.value = loadInstalled()
                val next = _installed.value.firstOrNull { it.id == forced }
                val current = _active.value
                val failure = failed
                when {
                    failure != null -> if (!hidden) _update.value = Update.Failed(failure)
                    // A new event or a new version of it: introduce it, then commit() switches over
                    next != null && next != current && todo.any { it.first == next.id } && !hidden -> _update.value = Update.Ready(next)
                    else -> {
                        _update.value = Update.Idle
                        resolveActive(forced)
                    }
                }
                if (failure == null) {
                    prefs.edit().putLong("lastRefresh", System.currentTimeMillis()).apply()
                    _status.value = "Themes up to date"
                }
            } catch (e: Exception) {
                // Offline or a bad index: keep whatever is already installed
                _update.value = Update.Idle
                _status.value = "Themes: ${e.message}"
            } finally {
                busy.set(false)
            }
        }
    }

    /** raw.githubusercontent.com caches each URL for minutes; a unique query string makes a new publish visible at once. */
    private fun bust(url: String, v: String) = url + (if ('?' in url) "&" else "?") + "v=" + v

    private fun absolute(base: String, url: String) =
        if (url.startsWith("https://") || url.startsWith("http://")) url else base + url.removePrefix("./")

    private fun install(id: String, name: String, url: String, sha: String, onProgress: (Float) -> Unit) {
        val bytes = fetchBytes(url, MAX_PACKAGE_BYTES, onProgress)
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        if (digest != sha) throw ThemeParseException("hash mismatch")
        var manifest: String? = null
        var theme: String? = null
        var icon: ByteArray? = null
        var splashImage: ByteArray? = null
        ZipInputStream(bytes.inputStream()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                // Only the three known names are ever read, and each is size-capped
                val limit = if (entry.name.endsWith(".png")) 2L * 1024 * 1024 else 256L * 1024
                when (entry.name) {
                    "manifest.json" -> manifest = String(readCapped(zip, limit))
                    "theme.json" -> theme = String(readCapped(zip, limit))
                    "icon.png" -> icon = readCapped(zip, limit)
                    "splash.png" -> splashImage = readCapped(zip, limit)
                }
            }
        }
        val themeText = theme ?: throw ThemeParseException("theme.json missing")
        val manifestJson = JSONObject(manifest ?: throw ThemeParseException("manifest.json missing"))
        if (manifestJson.getString("id") != id) throw ThemeParseException("id differs from index")
        RemoteThemeParser.parse(id, name, themeText, null) // reject before anything is written
        val staging = File(dir, "$id.tmp").also { it.deleteRecursively(); it.mkdirs() }
        File(staging, "theme.json").writeText(themeText)
        File(staging, "name.txt").writeText(name)
        icon?.let { File(staging, "icon.png").writeBytes(it) }
        splashImage?.let { File(staging, "splash.png").writeBytes(it) }
        File(staging, ".sha").writeText(sha)
        val target = File(dir, id).also { it.deleteRecursively() }
        if (!staging.renameTo(target)) throw ThemeParseException("could not store theme")
    }

    private fun readCapped(zip: ZipInputStream, limit: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0L
        while (true) {
            val n = zip.read(buf)
            if (n < 0) break
            total += n
            if (total > limit) throw ThemeParseException("file too large")
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun loadInstalled(): List<RemoteTheme> =
        dir.listFiles()?.filter { it.isDirectory && File(it, "theme.json").exists() }?.mapNotNull { d ->
            runCatching {
                val icon = File(d, "icon.png").takeIf { it.exists() }?.absolutePath
                val splashPng = File(d, "splash.png").takeIf { it.exists() }?.absolutePath
                RemoteThemeParser.parse(d.name, File(d, "name.txt").takeIf { it.exists() }?.readText() ?: d.name, File(d, "theme.json").readText(), icon, splashPng)
            }.getOrNull()
        }.orEmpty()

    /** The live event theme, or the app's own look when the index forces none. A saved force keeps working offline. */
    private fun resolveActive(forced: String?) {
        val id = forced ?: prefs.getString("forced", null)
        _active.value = _installed.value.firstOrNull { it.id == id }
    }

    private fun open(url: String): HttpURLConnection {
        // Release builds: https only. Debuggable builds may also read a test server on the local network or adb reverse.
        val local = debuggable && Regex("^http://(localhost|127\\.0\\.0\\.1|10\\.|192\\.168\\.|172\\.(1[6-9]|2\\d|3[01])\\.)").containsMatchIn(url)
        if (!url.startsWith("https://") && !local) throw ThemeParseException("only https sources are allowed")
        return (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 15_000; instanceFollowRedirects = true
            setRequestProperty("Cache-Control", "no-cache")
        }
    }

    private fun fetchBytes(url: String, cap: Long, onProgress: (Float) -> Unit = {}): ByteArray {
        val c = open(url)
        try {
            if (c.responseCode != 200) throw ThemeParseException("HTTP ${c.responseCode}")
            val total = c.contentLengthLong
            if (total > cap) throw ThemeParseException("download too large")
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(16 * 1024)
            var read = 0L
            c.inputStream.use { input ->
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    read += n
                    if (read > cap) throw ThemeParseException("download too large")
                    out.write(buf, 0, n)
                    onProgress(if (total > 0) read.toFloat() / total else -1f)
                }
            }
            onProgress(1f)
            return out.toByteArray()
        } finally { c.disconnect() }
    }

    private fun fetchText(url: String, cap: Long) = String(fetchBytes(url, cap))
}
// RK <--
