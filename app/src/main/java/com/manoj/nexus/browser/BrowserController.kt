package com.manoj.nexus.browser

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Patterns
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.manoj.nexus.ai.PageInfo
import com.manoj.nexus.ai.PriceExtractor
import com.manoj.nexus.ai.TabOrganizer
import com.manoj.nexus.ai.TextTools
import com.manoj.nexus.data.HistoryEntry
import com.manoj.nexus.data.MemoryKind
import com.manoj.nexus.data.NexusStore
import com.manoj.nexus.data.PageSnapshot
import com.manoj.nexus.data.PriceRecord
import com.manoj.nexus.data.SavedLink
import com.manoj.nexus.data.SettingsStore
import java.net.URLEncoder

/** One browser tab. A blank url means the tab shows the Nexus home page. */
class BrowserTab(val id: Long, initialUrl: String) {
    var url by mutableStateOf(initialUrl)
    var title by mutableStateOf("")
    var progress by mutableStateOf(0)
    var loading by mutableStateOf(false)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var page by mutableStateOf<PageInfo?>(null)
    var keywords by mutableStateOf<List<String>>(emptyList())
    var lastActive by mutableStateOf(System.currentTimeMillis())
    /** Live WebView. Released for tabs not used in a while to save memory; it reloads on return. */
    var webView: WebView? = null
    val isHome: Boolean get() = url.isBlank()
    val secure: Boolean get() = url.startsWith("https://")
}

data class ArchivedTab(val url: String, val title: String, val archivedAt: Long)

/** What a long press on the page found, for the Visual Search Lens. */
data class LongPressTarget(val imageUrl: String?, val linkUrl: String?)

/**
 * The browser engine: tabs, navigation, history recording and page reading.
 * UI code talks only to this class, never to WebView directly.
 */
class BrowserController(
    private val appContext: Context,
    val store: NexusStore,
    val settings: SettingsStore,
) {
    val tabs = mutableStateListOf<BrowserTab>()
    val archived = mutableStateListOf<ArchivedTab>()
    var activeId by mutableStateOf(-1L)
        private set
    var longPress by mutableStateOf<LongPressTarget?>(null)
    var findMatches by mutableStateOf(0 to 0)
    /** Called when a page finishes and has been read. The app uses it for predictions and the twin. */
    var onPageRead: ((BrowserTab, PageInfo) -> Unit)? = null

    val sessionId = System.currentTimeMillis()
    private var nextTabId = 1L

    val active: BrowserTab? get() = tabs.firstOrNull { it.id == activeId }

    init {
        newTab("")
    }

    // ---------------------------------------------------------------- tabs

    fun newTab(url: String = "", background: Boolean = false): BrowserTab {
        val tab = BrowserTab(nextTabId++, "")
        tabs.add(tab)
        if (!background || activeId < 0) activeId = tab.id
        if (url.isNotBlank()) load(tab, url)
        trimLiveWebViews()
        return tab
    }

    fun switchTo(tab: BrowserTab) {
        activeId = tab.id
        tab.lastActive = System.currentTimeMillis()
        trimLiveWebViews()
    }

    fun close(tab: BrowserTab) {
        tab.webView?.let { it.stopLoading(); it.destroy() }
        tab.webView = null
        val i = tabs.indexOf(tab)
        tabs.remove(tab)
        if (tabs.isEmpty()) newTab("")
        else if (activeId == tab.id) activeId = tabs[(i - 1).coerceAtLeast(0)].id
    }

    fun closeAll() { tabs.toList().forEach { close(it) } }

    /** Self-organizing tabs: closes exact duplicates, keeping the most recent. Returns how many were closed. */
    fun closeDuplicates(): Int {
        val seen = HashSet<String>()
        val dupes = tabs.sortedByDescending { it.lastActive }.filter { !it.isHome && !seen.add(TabOrganizer.normalize(it.url)) }
        dupes.forEach { close(it) }
        return dupes.size
    }

    fun duplicateCount(): Int = tabs.filter { !it.isHome }.groupBy { TabOrganizer.normalize(it.url) }.values.sumOf { it.size - 1 }

    /** Archives tabs unused for [olderThanMs]. They stay one tap away in the Tabs screen. */
    fun archiveInactive(olderThanMs: Long = 2 * 3_600_000L): Int {
        val now = System.currentTimeMillis()
        val old = tabs.filter { it.id != activeId && !it.isHome && now - it.lastActive > olderThanMs }
        old.forEach { archived.add(0, ArchivedTab(it.url, it.title, now)); close(it) }
        return old.size
    }

    fun archive(tab: BrowserTab) {
        if (!tab.isHome) archived.add(0, ArchivedTab(tab.url, tab.title, System.currentTimeMillis()))
        close(tab)
    }

    fun restoreArchived(a: ArchivedTab) { archived.remove(a); newTab(a.url) }

    fun openAll(links: List<SavedLink>) {
        links.forEachIndexed { i, l -> newTab(l.url, background = i > 0) }
    }

    fun currentLinks(): List<SavedLink> = tabs.filter { !it.isHome }.map { SavedLink(it.url, it.title.ifBlank { it.url }) }

    fun saveSession() = store.saveSession(currentLinks())

    /** Keeps at most 6 live WebViews; others are released and reload when opened. */
    private fun trimLiveWebViews() {
        val live = tabs.filter { it.webView != null && it.id != activeId }.sortedByDescending { it.lastActive }
        live.drop(5).forEach { t -> t.webView?.destroy(); t.webView = null }
    }

    // ---------------------------------------------------------------- navigation

    /** Turns typed text into a URL, or a search with the chosen engine. */
    fun resolve(input: String): String {
        val t = input.trim()
        if (t.isEmpty()) return ""
        if (t.startsWith("http://") || t.startsWith("https://") || t.startsWith("about:")) return t
        if (!t.contains(' ') && (Patterns.WEB_URL.matcher(t).matches() || t.startsWith("localhost"))) return "https://$t"
        return settings.searchEngine.template.replace("%s", URLEncoder.encode(t, "UTF-8"))
    }

    fun searchUrl(query: String): String = settings.searchEngine.template.replace("%s", URLEncoder.encode(query, "UTF-8"))

    fun navigate(input: String, tab: BrowserTab? = active) {
        val target = tab ?: newTab()
        val url = resolve(input)
        if (url.isBlank()) return
        load(target, url)
    }

    private fun load(tab: BrowserTab, url: String) {
        tab.url = url
        tab.page = null
        tab.lastActive = System.currentTimeMillis()
        tab.webView?.loadUrl(url)
    }

    fun goHome(tab: BrowserTab? = active) {
        tab ?: return
        tab.webView?.stopLoading()
        tab.url = ""
        tab.title = ""
        tab.page = null
        tab.progress = 0
        tab.loading = false
    }

    fun back(): Boolean {
        val tab = active ?: return false
        val wv = tab.webView
        if (wv != null && wv.canGoBack()) { wv.goBack(); return true }
        if (!tab.isHome) { goHome(tab); return true }
        return false
    }

    fun forward() { active?.webView?.takeIf { it.canGoForward() }?.goForward() }
    fun reload() { active?.webView?.reload() }
    fun stop() { active?.webView?.stopLoading() }

    fun find(query: String) {
        val wv = active?.webView ?: return
        if (query.isBlank()) { wv.clearMatches(); findMatches = 0 to 0 } else wv.findAllAsync(query)
    }
    fun findNext(forward: Boolean) { active?.webView?.findNext(forward) }

    fun runJs(script: String, callback: (String) -> Unit = {}) {
        active?.webView?.evaluateJavascript(script) { callback(it ?: "") }
    }

    fun selectedText(callback: (String) -> Unit) = runJs(PageScripts.SELECTION) { raw ->
        callback(runCatching { org.json.JSONTokener(raw).nextValue() as? String ?: "" }.getOrDefault(""))
    }

    /** Re-read the current page (used by the AI sheet if the first read was too early). */
    fun readPage(tab: BrowserTab? = active, done: (PageInfo?) -> Unit = {}) {
        val wv = tab?.webView ?: return done(null)
        wv.evaluateJavascript(PageScripts.EXTRACT) { raw ->
            val info = PageInfo.parse(tab.url, raw ?: "")
            if (info != null) tab.page = info
            done(info)
        }
    }

    private var lastDark = false

    /** Re-applies text size and reading styles to every open tab after a settings change. */
    fun applySettings() {
        tabs.forEach { it.webView?.settings?.textZoom = settings.webTextZoom }
        applyReadingStyle(lastDark)
    }

    fun applyReadingStyle(dark: Boolean) {
        lastDark = dark
        val s = settings
        val script = PageScripts.readingStyle(s.dyslexiaReading, s.highContrast, dark, s.simplifiedUi)
        tabs.forEach { it.webView?.evaluateJavascript(script, null) }
    }

    fun refreshWebSettings() {
        tabs.forEach { t -> t.webView?.let { configure(it) } }
    }

    // ---------------------------------------------------------------- WebView

    /** Creates or returns the tab's WebView. Called by the Compose host. */
    fun webViewFor(tab: BrowserTab, context: Context): WebView {
        tab.webView?.let { return it }
        val wv = WebView(context)
        configure(wv)
        wv.webViewClient = Client(tab)
        wv.webChromeClient = Chrome(tab)
        wv.setFindListener { active, count, done -> if (done) findMatches = (if (count == 0) 0 else active + 1) to count }
        wv.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ -> download(url, userAgent, contentDisposition, mimeType) }
        wv.setOnLongClickListener {
            val hit = wv.hitTestResult
            when (hit.type) {
                WebView.HitTestResult.IMAGE_TYPE -> { longPress = LongPressTarget(hit.extra, null); true }
                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> { longPress = LongPressTarget(hit.extra, null); true }
                WebView.HitTestResult.SRC_ANCHOR_TYPE -> { longPress = LongPressTarget(null, hit.extra); true }
                else -> false // let the system text selection run
            }
        }
        wv.contentDescription = "Web page"
        tab.webView = wv
        if (!tab.isHome) wv.loadUrl(tab.url)
        return wv
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun configure(wv: WebView) {
        val s = wv.settings
        s.javaScriptEnabled = settings.javascriptEnabled
        s.domStorageEnabled = true
        s.loadWithOverviewMode = true
        s.useWideViewPort = true
        s.builtInZoomControls = true
        s.displayZoomControls = false
        s.setSupportZoom(true)
        s.textZoom = settings.webTextZoom
        s.mediaPlaybackRequiresUserGesture = true
        s.allowFileAccess = false
        s.allowContentAccess = false
        s.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        s.safeBrowsingEnabled = true
        val ua = WebSettings.getDefaultUserAgent(appContext)
        s.userAgentString = if (settings.desktopMode) ua.replace("Mobile", "").replace(Regex("\\(Linux; Android [^)]*\\)"), "(X11; Linux x86_64)") else ua
        if (Build.VERSION.SDK_INT >= 33) s.isAlgorithmicDarkeningAllowed = settings.forceDarkPages
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, !settings.blockThirdPartyCookies)
    }

    private inner class Client(val tab: BrowserTab) : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val uri = request.url
            val scheme = uri.scheme?.lowercase() ?: return false
            if (scheme == "http" || scheme == "https") return false
            // mailto:, tel:, intent: and app links open in the right app, after the person taps them.
            if (!request.hasGesture()) return true
            return try {
                val intent = if (scheme == "intent") Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE); component = null; selector = null
                } else Intent(Intent.ACTION_VIEW, uri)
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                appContext.startActivity(intent)
                true
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(appContext, "No app can open this link", Toast.LENGTH_SHORT).show(); true
            } catch (e: Exception) { true }
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            tab.loading = true
            tab.url = url
            tab.page = null
            tab.canGoBack = view.canGoBack(); tab.canGoForward = view.canGoForward()
        }

        override fun onPageFinished(view: WebView, url: String) {
            tab.loading = false
            tab.url = url
            tab.title = view.title ?: tab.title
            tab.canGoBack = view.canGoBack(); tab.canGoForward = view.canGoForward()
            val s = settings
            if (s.dyslexiaReading || s.highContrast || s.simplifiedUi) {
                view.evaluateJavascript(PageScripts.readingStyle(s.dyslexiaReading, s.highContrast, s.forceDarkPages, s.simplifiedUi), null)
            }
            store.addHistory(HistoryEntry(url, tab.title.ifBlank { url }, System.currentTimeMillis(), sessionId))
            view.evaluateJavascript(PageScripts.EXTRACT) { raw ->
                val info = PageInfo.parse(url, raw ?: "") ?: return@evaluateJavascript
                tab.page = info
                val kws = TextTools.keywords(info.text, info.title, 8)
                tab.keywords = kws
                store.updateHistoryKeywords(url, kws)
                if (s.savePageVersions && info.text.length > 400) store.addSnapshot(PageSnapshot(url, info.title, System.currentTimeMillis(), info.text))
                if (s.priceWatch) PriceExtractor.extract(info)?.let { (p, c) ->
                    if (com.manoj.nexus.ai.Predictor.topicOf(info.title, url, info.text) == com.manoj.nexus.ai.Predictor.Topic.Shopping) {
                        store.addPrice(PriceRecord(url, info.title, p, c, System.currentTimeMillis()))
                    }
                }
                if (s.learnFromBrowsing) kws.take(2).forEach { k -> learnInterest(k, url) }
                onPageRead?.invoke(tab, info)
            }
        }
    }

    /** Digital Twin: an interest is only kept once it shows up across several pages, and only when learning is on. */
    private fun learnInterest(keyword: String, url: String) {
        val seen = store.history.take(300).count { keyword in it.keywords }
        if (seen >= 4) store.remember(MemoryKind.Interest, keyword.replaceFirstChar(Char::uppercase), url)
    }

    private inner class Chrome(val tab: BrowserTab) : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) { tab.progress = newProgress }
        override fun onReceivedTitle(view: WebView, title: String?) { if (!title.isNullOrBlank()) tab.title = title }
    }

    private fun download(url: String, userAgent: String, contentDisposition: String?, mimeType: String?) {
        try {
            val name = URLUtil.guessFileName(url, contentDisposition, mimeType)
            val req = DownloadManager.Request(Uri.parse(url))
                .setMimeType(mimeType)
                .addRequestHeader("User-Agent", userAgent)
                .addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url) ?: "")
                .setTitle(name)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            if (Build.VERSION.SDK_INT >= 29) req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name)
            else req.setDestinationInExternalFilesDir(appContext, Environment.DIRECTORY_DOWNLOADS, name)
            (appContext.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
            Toast.makeText(appContext, "Downloading $name", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(appContext, "Couldn't start the download", Toast.LENGTH_SHORT).show()
        }
    }

    fun onPause() { tabs.forEach { it.webView?.onPause() }; saveSession() }
    fun onResume() { tabs.forEach { it.webView?.onResume() } }
    fun destroy() { tabs.forEach { it.webView?.destroy(); it.webView = null } }
}
