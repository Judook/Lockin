package com.lockin.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import java.util.ArrayDeque

/**
 * User-enabled accessibility service:
 *  1) During active study sessions (never during normal breaks, Vacation, Emergency Bypass, Extra Breaks, or Quick 2-Min Breaks):
 *     - blocks distracting apps (or enforces strict Allowlist Mode when enabled) across all visible windows
 *       including Split Screen, honoring the 10-min grace timer (when enabled) for exception apps,
 *     - blocks configured websites AND all nested subdomains under each blocked domain/subdomain across both
 *       standalone (origin) browsers AND embedded Android WebView / Chrome Custom Tab in-app browsers,
 *       while ignoring search/autocomplete suggestion dropdowns (e.g. Opera search bar recommendations),
 *     - guards Settings Force-Stop / Uninstall screens across all windows (backing out of App Info
 *       and terminating Settings background process without ever kicking to Home).
 *  2) Even during break time:
 *     - enforces websites (and all their subdomains) explicitly marked as "Always" blocked across browsers & WebViews.
 */
class FocusAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile var connected = false
        @Volatile var instance: FocusAccessibilityService? = null

        private val urlTokenRegex = Regex(
            """(?:https?://)?(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,}(?::\d{1,5})?(?:/[^\s"'<>)\]}]+)?""",
            RegexOption.IGNORE_CASE
        )

        private val secondLevelTlds = setOf(
            "co", "com", "org", "net", "edu", "gov", "ac", "in", "uk", "au", "jp", "br"
        )

        private const val EXTRA_CHROME_ROLE = "AccessibilityNodeInfo.chromeRole"
        private const val EXTRA_TARGET_URL = "AccessibilityNodeInfo.targetUrl"

        /** Immediately re-evaluates visible windows and kills all currently blocked apps (used when grace timer ends/locks out). */
        fun enforceNow() {
            val svc = instance ?: return
            svc.h.post {
                try {
                    svc.refreshCaches()
                    if (Prefs.inSession(svc) && !BlockActivity.isVisible) {
                        svc.scanAllWindows(inSession = true)
                        if (!svc.allowlistModeCache) {
                            for (p in svc.blockedCache) {
                                if (svc.isBlockedNow(p)) Blocker.kill(svc, p)
                            }
                        }
                    }
                } catch (_: Exception) { }
            }
        }
    }

    private data class ScanNode(
        val node: AccessibilityNodeInfo,
        val depth: Int,
        val inWebView: Boolean,
        val inSuggestionList: Boolean
    )

    private val h = Handler(Looper.getMainLooper())
    private var safePkgsCache: Set<String> = emptySet()
    private var allowlistModeCache: Boolean = false
    private var allowlistAppsCache: Set<String> = emptySet()
    private var blockedCache: Set<String> = emptySet()
    private var graceAppsCache: Set<String> = emptySet()
    private var blockedWebsitesCache: Set<String> = emptySet()
    private var alwaysBlockedWebsitesCache: Set<String> = emptySet()
    private var timedWebsitesCache: Set<String> = emptySet()
    private var exceededWebsitesCache: Set<String> = emptySet()
    private var hasAnyTimersCache: Boolean = false
    private var browserPkgsCache: Set<String> = emptySet()
    private var lastAct = 0L
    private var lastContentScan = 0L
    private var lastWebTimerTickMs = 0L
    private var sweepCount = 0

    private val settingsGuards = setOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.miui.packageinstaller"
    )

    private val knownBrowserTokens = listOf(
        "browser", "chrome", "firefox", "fenix", "opera", "brave", "emmx", "edge",
        "vivaldi", "duckduckgo", "sbrowser", "kiwi", "via", "yandex", "torproject",
        "puffin", "dolphin", "ecosia", "aloha", "ucmobile", "quark", "soul", "arc",
        "webview"
    )

    private val urlIdHints = listOf(
        "url_bar", "url_field", "location_bar", "omnibox", "address_bar", "addressbar",
        "mozac_browser_toolbar_url_view", "search_box_text", "url_edit", "toolbar_url",
        "custom_tab", "in_app_browser", "webview_url", "browser_url", "iab_url",
        "origin", "url_text", "site_url", "page_url", "domain_text", "host_text",
        "toolbar_subtitle", "header_subtitle", "action_bar_subtitle", "title_url",
        "url_view", "website_url", "link_url"
    )

    private val suggestionIdHints = listOf(
        "suggest", "autocomplete", "dropdown", "popup", "recommendation",
        "search_result", "history", "bookmark", "speed_dial", "quick_dial",
        "shortcut", "tile", "feed", "discover", "omnibox_suggestions",
        "url_suggestions", "search_list", "result_list", "query_list", "most_visited"
    )

    private fun refreshCaches() {
        allowlistModeCache = Prefs.allowlistModeEnabled(this)
        allowlistAppsCache = Prefs.allowlistApps(this)
        blockedCache = Prefs.blocked(this)
        graceAppsCache = Prefs.graceApps(this)
        blockedWebsitesCache = Prefs.blockedWebsites(this)
        alwaysBlockedWebsitesCache = Prefs.alwaysBlockedWebsites(this)
        timedWebsitesCache = UsageTimers.allTimedWebsites(this)
        exceededWebsitesCache = UsageTimers.exceededWebsites(this)
        hasAnyTimersCache = UsageTimers.hasAnyTimers(this)
    }

    private fun appLabel(pkg: String): String {
        return try {
            val ai = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            pkg
        }
    }

    private fun isBlockedNow(pkg: String): Boolean {
        if (pkg in safePkgsCache) return false
        val restricted = if (allowlistModeCache) {
            pkg !in allowlistAppsCache
        } else {
            pkg in blockedCache
        }
        if (!restricted) return false
        if (Prefs.isGraceActive(this) && pkg in graceAppsCache) return false
        return true
    }

    private val sweep = object : Runnable {
        override fun run() {
            try {
                refreshCaches()
                if (sweepCount % 15 == 0) {
                    safePkgsCache = Prefs.safePkgs(this@FocusAccessibilityService)
                    refreshBrowserPackages()
                }
                sweepCount++

                if (Schedule.isNearBoundary(this@FocusAccessibilityService, Prefs.isHoliday(this@FocusAccessibilityService))) {
                    TimeGuard.syncAsync(this@FocusAccessibilityService)
                }

                if (Prefs.checkAndClearExpiredGrace(this@FocusAccessibilityService)) {
                    Notifier.cancelGraceTimer(this@FocusAccessibilityService)
                    EventLog.add(this@FocusAccessibilityService, "10-min grace timer expired — all exception apps locked")
                    LockInTileService.requestUpdate(this@FocusAccessibilityService)
                }

                try { syncActiveForegroundApp() } catch (_: Exception) { }
                try { Discipline.tick(this@FocusAccessibilityService) } catch (_: Exception) { }

                val inFocus = Prefs.inSession(this@FocusAccessibilityService)
                val timersActive = hasAnyTimersCache && !Prefs.isVacationActive(this@FocusAccessibilityService)
                if (!BlockActivity.isVisible) {
                    if (inFocus) {
                        scanAllWindows(inSession = true, trackWebTimers = timersActive)
                        if (!allowlistModeCache) {
                            for (p in blockedCache) {
                                if (isBlockedNow(p)) Blocker.kill(this@FocusAccessibilityService, p)
                            }
                        }
                    } else if (alwaysBlockedWebsitesCache.isNotEmpty() || timersActive) {
                        scanAllWindows(inSession = false, trackWebTimers = timersActive)
                    }
                }
            } catch (_: Exception) { }
            h.postDelayed(this, 1500)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        connected = true
        instance = this
        safePkgsCache = Prefs.safePkgs(this)
        refreshCaches()
        refreshBrowserPackages()
        TimeGuard.syncAsync(this)
        stopService(Intent(this, GuardService::class.java))
        h.removeCallbacks(sweep)
        h.post(sweep)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        connected = false
        if (instance === this) instance = null
        h.removeCallbacks(sweep)
        GuardService.start(this)
        return super.onUnbind(intent)
    }

    override fun onInterrupt() { }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e == null) return
        val pkg = e.packageName?.toString() ?: ""
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            if (pkg.isNotEmpty()) Discipline.setFg(pkg)
            refreshCaches()
        } else if (
            (e.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
                e.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) &&
            pkg.isNotEmpty() && pkg != packageName && pkg != "com.android.systemui" && pkg !in safePkgsCache
        ) {
            Discipline.setFg(pkg)
        }
        if (pkg == "com.android.systemui") return
        if (BlockActivity.isVisible) return

        val inFocus = Prefs.inSession(this)
        val timersActive = hasAnyTimersCache && !Prefs.isVacationActive(this)
        if (!inFocus && alwaysBlockedWebsitesCache.isEmpty() && !timersActive) return

        val now = System.currentTimeMillis()
        if (e.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED ||
            e.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED
        ) {
            if (now - lastContentScan < 280L) return
            lastContentScan = now
        }

        try {
            if (pkg.isNotEmpty() && pkg != packageName) {
                if (inFocus && isBlockedNow(pkg)) {
                    hit(pkg, tamper = false, blockedSite = null, fromWebView = false)
                    return
                }
                if (timersActive && UsageTimers.isAppLimitExceeded(this, pkg)) {
                    hit(pkg, tamper = false, blockedSite = null, fromWebView = false, timerReason = "${appLabel(pkg)} daily limit reached")
                    return
                }
            }
            scanAllWindows(inSession = inFocus, trackWebTimers = false)
        } catch (_: Exception) { }
    }

    /** Keeps Discipline foreground tracking synced even after service reconnects, popups, or tablet split-screen. */
    private fun syncActiveForegroundApp() {
        val visibleApps = ArrayList<String>()
        try {
            val winList = windows
            if (winList != null) {
                for (w in winList) {
                    if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
                    val pkg = w.root?.packageName?.toString() ?: continue
                    if (pkg.isEmpty() || pkg == "com.android.systemui" ||
                        pkg.contains("inputmethod") || pkg.contains("keyboard")
                    ) continue
                    if (pkg !in visibleApps) visibleApps.add(pkg)
                }
            }
        } catch (_: Exception) { }

        if (visibleApps.isEmpty()) {
            try {
                val activePkg = rootInActiveWindow?.packageName?.toString() ?: ""
                if (activePkg.isNotEmpty() && activePkg != "com.android.systemui" &&
                    !activePkg.contains("inputmethod") && !activePkg.contains("keyboard")
                ) {
                    visibleApps.add(activePkg)
                }
            } catch (_: Exception) { }
        }

        if (visibleApps.isEmpty()) return

        val nonSafe = visibleApps.filter { it !in safePkgsCache }
        if (nonSafe.isEmpty()) {
            Discipline.setFg(visibleApps.first())
            return
        }

        val approvedSet = Prefs.approved(this)
        val studyPkg = Prefs.resolveStudyAppPkg(this)
        val approvedVisible = nonSafe.firstOrNull { it in approvedSet || (studyPkg != null && it == studyPkg) }
        Discipline.setFg(approvedVisible ?: nonSafe.first())
    }

    private fun refreshBrowserPackages() {
        val found = HashSet<String>()
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
            for (ri in packageManager.queryIntentActivities(intent, 0)) {
                val p = ri.activityInfo?.packageName
                if (!p.isNullOrEmpty() && p != packageName) found.add(p)
            }
        } catch (_: Exception) { }
        browserPkgsCache = found
    }

    private fun isBrowser(pkg: String): Boolean {
        if (pkg in browserPkgsCache) return true
        val l = pkg.lowercase()
        return knownBrowserTokens.any { l.contains(it) }
    }

    private fun isWebViewClass(cls: String): Boolean {
        return cls.contains("WebView", ignoreCase = true) ||
            cls.contains("GeckoView", ignoreCase = true) ||
            cls.contains("Chromium", ignoreCase = true) ||
            cls.contains("CustomTab", ignoreCase = true) ||
            cls.contains("BrowserView", ignoreCase = true) ||
            cls.contains("XWalkView", ignoreCase = true) ||
            cls.contains("WebContents", ignoreCase = true)
    }

    private fun isSuggestionContainer(id: String, cls: String): Boolean {
        if (cls.contains("RecyclerView", ignoreCase = true) ||
            cls.contains("ListView", ignoreCase = true) ||
            cls.contains("GridView", ignoreCase = true) ||
            cls.contains("AutoComplete", ignoreCase = true) ||
            cls.contains("DropDown", ignoreCase = true)
        ) return true
        if (id.isNotEmpty() && suggestionIdHints.any { id.contains(it) }) return true
        return false
    }

    private fun scanAllWindows(inSession: Boolean, trackWebTimers: Boolean = false) {
        val roots = ArrayList<AccessibilityNodeInfo>()
        val seenWindowIds = HashSet<Int>()
        try {
            val winList = windows
            if (winList != null) {
                for (w in winList) {
                    val r = w.root
                    if (r != null) {
                        roots.add(r)
                        seenWindowIds.add(w.id)
                    }
                }
            }
        } catch (_: Exception) { }

        try {
            val activeRoot = rootInActiveWindow
            if (activeRoot != null && (roots.isEmpty() || activeRoot.windowId !in seenWindowIds)) {
                roots.add(activeRoot)
            }
        } catch (_: Exception) { }

        val baseBlockedSites = if (inSession) {
            if (alwaysBlockedWebsitesCache.isEmpty()) blockedWebsitesCache
            else (blockedWebsitesCache + alwaysBlockedWebsitesCache)
        } else {
            alwaysBlockedWebsitesCache
        }
        val activeSites = if (exceededWebsitesCache.isEmpty()) baseBlockedSites else (baseBlockedSites + exceededWebsitesCache)

        val nowMs = System.currentTimeMillis()
        val webDt = if (trackWebTimers && lastWebTimerTickMs > 0L && nowMs >= lastWebTimerTickMs) {
            minOf(nowMs - lastWebTimerTickMs, 5000L)
        } else 0L
        if (trackWebTimers) lastWebTimerTickMs = nowMs
        val screenOn = if (trackWebTimers && webDt > 0L) {
            try { (getSystemService(PowerManager::class.java))?.isInteractive ?: true } catch (_: Exception) { true }
        } else false
        var webTimerCounted = false

        for (root in roots) {
            val wPkg = root.packageName?.toString() ?: continue
            if (wPkg == packageName || wPkg == "com.android.systemui") continue

            if (inSession) {
                // 1. Anti-tamper guard (full-screen AND split-screen)
                if (wPkg in settingsGuards && isTamperNode(root)) {
                    hit(wPkg, tamper = true, blockedSite = null, fromWebView = false)
                    return
                }

                // 2. Blocked app / Allowlist guard (full-screen AND split-screen; honors 10-min grace timer)
                if (isBlockedNow(wPkg)) {
                    hit(wPkg, tamper = false, blockedSite = null, fromWebView = false)
                    return
                }
            }

            // 2b. Daily App Timer enforcement (active all day unless Vacation Mode is active)
            if (hasAnyTimersCache && !Prefs.isVacationActive(this) && UsageTimers.isAppLimitExceeded(this, wPkg)) {
                hit(wPkg, tamper = false, blockedSite = null, fromWebView = false, timerReason = "${appLabel(wPkg)} daily limit reached")
                return
            }

            // 3. Website & subdomain blocker across standalone (origin) browsers AND embedded Android WebViews / Custom Tabs
            if (wPkg !in settingsGuards) {
                val browser = isBrowser(wPkg)
                if (activeSites.isNotEmpty()) {
                    val matchedSite = scanWindowForBlockedSite(root, activeSites, isBrowserApp = browser)
                    if (matchedSite != null) {
                        val isTimerHit = matchedSite in exceededWebsitesCache && matchedSite !in baseBlockedSites
                        hit(
                            wPkg,
                            tamper = false,
                            blockedSite = matchedSite,
                            fromWebView = !browser,
                            timerReason = if (isTimerHit) "$matchedSite daily limit reached" else null
                        )
                        return
                    }
                }
                // 4. Daily Website Timer usage accumulation
                if (trackWebTimers && screenOn && !webTimerCounted && webDt > 0L && timedWebsitesCache.isNotEmpty()) {
                    val activeTimed = scanWindowForBlockedSite(root, timedWebsitesCache, isBrowserApp = browser)
                    if (activeTimed != null) {
                        webTimerCounted = true
                        UsageTimers.addWebsiteUsageMs(this, activeTimed, webDt)
                        if (activeTimed in UsageTimers.exceededWebsites(this)) {
                            hit(
                                wPkg,
                                tamper = false,
                                blockedSite = activeTimed,
                                fromWebView = !browser,
                                timerReason = "$activeTimed daily limit reached"
                            )
                            return
                        }
                    }
                }
            }
        }
    }

    private fun hit(
        pkg: String?,
        tamper: Boolean,
        blockedSite: String?,
        fromWebView: Boolean,
        timerReason: String? = null
    ) {
        val now = System.currentTimeMillis()
        if (now - lastAct < 1100) return
        lastAct = now
        if (tamper) {
            try { performGlobalAction(GLOBAL_ACTION_BACK) } catch (_: Exception) { }
            h.postDelayed({
                try {
                    if (!BlockActivity.isVisible) performGlobalAction(GLOBAL_ACTION_BACK)
                } catch (_: Exception) { }
            }, 90L)
        } else if (fromWebView && !blockedSite.isNullOrEmpty()) {
            try { performGlobalAction(GLOBAL_ACTION_BACK) } catch (_: Exception) { }
        }
        Blocker.after(this, pkg, tamper, blockedSite, timerReason)
    }

    private fun isTamperNode(root: AccessibilityNodeInfo): Boolean {
        val t = collect(root, StringBuilder(), 0).toString().lowercase()
        if (!t.contains("lockin") && !t.contains("com.lockin.app")) return false
        return t.contains("force stop") ||
            t.contains("uninstall") ||
            t.contains("use lockin") ||
            t.contains("clear storage") ||
            t.contains("clear data") ||
            t.contains("deactivate") ||
            t.contains("stop lockin")
    }

    private fun collect(n: AccessibilityNodeInfo?, sb: StringBuilder, depth: Int): StringBuilder {
        if (n == null || depth > 20 || sb.length > 4000) return sb
        n.text?.let { sb.append(it).append(' ') }
        n.contentDescription?.let { sb.append(it).append(' ') }
        for (i in 0 until n.childCount) collect(n.getChild(i), sb, depth + 1)
        return sb
    }

    /**
     * Unified single-pass breadth-first scanner for blocked domains & subdomains across:
     *  - Standalone (origin) browsers (Opera, Chrome, Firefox, Brave, Edge, etc.):
     *      * Ignores autocomplete/search recommendation lists & actively-focused typing EditTexts
     *        so typing in Opera's search bar never false-triggers on suggested YouTube links.
     *      * Blocks immediately once a blocked site is actually opened (unfocused URL bar or WebView DOM).
     *  - Embedded Android WebViews & Chrome Custom Tabs (full-screen, split-screen, and bottom-sheet):
     *      * viewIdResourceName URL-bar hints, window-relative headers, Chromium extras (chromeRole/targetUrl/url),
     *        and dominant link-host / page-title confirmation.
     */
    private fun scanWindowForBlockedSite(
        root: AccessibilityNodeInfo,
        rules: Set<String>,
        isBrowserApp: Boolean
    ): String? {
        val winRect = Rect()
        try {
            root.getBoundsInScreen(winRect)
        } catch (_: Exception) { }

        val screenH = try {
            resources.displayMetrics.heightPixels
        } catch (_: Exception) {
            2000
        }
        val winTop = if (winRect.height() > 0) winRect.top else 0
        val winHeight = if (winRect.height() > 0) winRect.height() else screenH
        // In standalone browsers, restrict top-bar scanning strictly to the single-row toolbar
        // so suggestion dropdowns below the search bar are never scanned as the active URL.
        val topBarLimitPx = if (isBrowserApp) {
            winTop + minOf(200, maxOf(120, (winHeight * 0.13f).toInt()))
        } else {
            winTop + maxOf(220, (winHeight * 0.28f).toInt())
        }

        val nodeRect = Rect()
        val queue = ArrayDeque<ScanNode>()
        queue.add(ScanNode(root, 0, inWebView = false, inSuggestionList = false))

        var visited = 0
        var foundWebView = isBrowserApp
        var anyUrlEditFocused = false
        var pendingTopBarMatch: String? = null
        val webTitles = ArrayList<String>(4)
        var totalWebLinks = 0
        val ruleLinkHits = HashMap<String, Int>()

        while (queue.isNotEmpty() && visited < 700) {
            val cur = queue.removeFirst()
            val n = cur.node
            visited++

            val id = n.viewIdResourceName?.lowercase() ?: ""
            val cls = n.className?.toString() ?: ""

            var chromeRole: String? = null
            var extraTargetUrl: String? = null
            var extraUrl: String? = null
            try {
                val ex = n.extras
                if (ex != null) {
                    chromeRole = ex.getString(EXTRA_CHROME_ROLE)
                    extraTargetUrl = ex.getString(EXTRA_TARGET_URL) ?: ex.getString("targetUrl")
                    extraUrl = ex.getString("url")
                }
            } catch (_: Exception) { }

            val isWebViewRoot = isWebViewClass(cls) ||
                chromeRole.equals("rootWebArea", ignoreCase = true) ||
                chromeRole.equals("webArea", ignoreCase = true)
            val hasChromeDomRole = !chromeRole.isNullOrEmpty()
            val inWebView = cur.inWebView || isWebViewRoot || hasChromeDomRole

            // In standalone browsers, mark suggestion/autocomplete/speed-dial/history lists so their
            // recommendations never trigger a false block while typing or browsing the start page.
            val inSuggestion = cur.inSuggestionList ||
                (isBrowserApp && !inWebView && isSuggestionContainer(id, cls))

            val isUrlIdMatch = !inSuggestion && id.isNotEmpty() && urlIdHints.any { id.contains(it) }
            val isEditText = cls.contains("EditText")
            val isNodeFocused = try { n.isFocused } catch (_: Exception) { false }

            if (isBrowserApp && !inWebView && (isEditText || isUrlIdMatch) && isNodeFocused) {
                anyUrlEditFocused = true
            }

            if (inWebView || isUrlIdMatch) {
                foundWebView = true
                if (!isBrowserApp && pendingTopBarMatch != null) return pendingTopBarMatch
            }

            // Skip focused typing inputs and suggestion dropdowns in standalone browsers
            val isActivelyTypingUrl = isBrowserApp && !inWebView && isNodeFocused && (isEditText || isUrlIdMatch)
            val isUrlField = !inSuggestion && !isActivelyTypingUrl && (isUrlIdMatch || isEditText || isWebViewRoot)

            var isTopBar = false
            if (!isUrlField && !cur.inWebView && !inSuggestion) {
                try {
                    n.getBoundsInScreen(nodeRect)
                    isTopBar = nodeRect.bottom > winTop && nodeRect.top in winTop..topBarLimitPx
                } catch (_: Exception) { }
            }

            // 1. Direct URL-bar / Browser / Top-bar / WebView-root inspection
            if ((isUrlField || isTopBar) && !inSuggestion && !(isBrowserApp && !inWebView && anyUrlEditFocused)) {
                val candidates = ArrayList<String>(5)
                extraUrl?.trim()?.let { if (it.length in 4..500) candidates.add(it) }
                extraTargetUrl?.trim()?.let { if (isWebViewRoot && it.length in 4..500) candidates.add(it) }
                n.text?.toString()?.trim()?.let { if (it.length in 4..400) candidates.add(it) }
                n.contentDescription?.toString()?.trim()?.let { if (it.length in 4..400) candidates.add(it) }
                if (Build.VERSION.SDK_INT >= 26) {
                    n.hintText?.toString()?.trim()?.let { if (it.length in 4..400) candidates.add(it) }
                }
                if (Build.VERSION.SDK_INT >= 28) {
                    n.paneTitle?.toString()?.trim()?.let { if (it.length in 4..400) candidates.add(it) }
                    n.tooltipText?.toString()?.trim()?.let { if (it.length in 4..400) candidates.add(it) }
                }

                for (cand in candidates) {
                    val matched = matchBlockedWebsite(cand, rules)
                    if (matched != null) {
                        if (isBrowserApp) {
                            // Defer top-bar/URL matches until BFS finishes in case a focused search box appears later in tree
                            if (pendingTopBarMatch == null) pendingTopBarMatch = matched
                        } else if (foundWebView || isUrlIdMatch || isWebViewRoot) {
                            return matched
                        } else if (pendingTopBarMatch == null) {
                            pendingTopBarMatch = matched
                        }
                    }
                }
            }

            // 2. Capture WebView / rootWebArea page <title> (for URL-bar-less WebView confirmation)
            if (isWebViewRoot) {
                n.text?.toString()?.trim()?.let { if (it.length in 2..160) webTitles.add(it) }
                n.contentDescription?.toString()?.trim()?.let { if (it.length in 2..160) webTitles.add(it) }
                if (Build.VERSION.SDK_INT >= 28) {
                    n.paneTitle?.toString()?.trim()?.let { if (it.length in 2..160) webTitles.add(it) }
                }
            }

            // 3. Inside a WebView DOM subtree: inspect link targetUrls & explicit http(s) URLs
            if (inWebView && !isWebViewRoot) {
                val webUrls = ArrayList<String>(3)
                extraTargetUrl?.trim()?.let { if (it.length in 6..500) webUrls.add(it) }
                extraUrl?.trim()?.let { if (it.length in 6..500) webUrls.add(it) }
                n.text?.toString()?.trim()?.let {
                    if (it.length in 8..400 && (it.contains("http://", true) || it.contains("https://", true))) {
                        webUrls.add(it)
                    }
                }
                n.contentDescription?.toString()?.trim()?.let {
                    if (it.length in 8..400 && (it.contains("http://", true) || it.contains("https://", true))) {
                        webUrls.add(it)
                    }
                }

                for (u in webUrls) {
                    totalWebLinks++
                    val matched = matchBlockedWebsite(u, rules)
                    if (matched != null) {
                        val count = (ruleLinkHits[matched] ?: 0) + 1
                        ruleLinkHits[matched] = count
                        if (count >= 3 && count * 2 >= totalWebLinks) {
                            return matched
                        }
                        if (count >= 1 && webTitles.any { titleMatchesRuleBrand(it, matched) }) {
                            return matched
                        }
                    }
                }
            }

            if (cur.depth < 35) {
                val childCount = n.childCount
                for (i in 0 until childCount) {
                    val ch = n.getChild(i)
                    if (ch != null) {
                        queue.add(ScanNode(ch, cur.depth + 1, inWebView, inSuggestion))
                    }
                }
            }
        }

        // Post-scan confirmation
        if (foundWebView) {
            // In standalone browsers, only accept a URL-bar/top-bar match when the user is NOT actively typing a search
            if (pendingTopBarMatch != null && !(isBrowserApp && anyUrlEditFocused)) {
                return pendingTopBarMatch
            }

            for ((rule, hits) in ruleLinkHits) {
                if (hits >= 2 && hits * 2 >= totalWebLinks) return rule
                if (hits >= 1 && webTitles.any { titleMatchesRuleBrand(it, rule) }) return rule
            }

            if (webTitles.isNotEmpty()) {
                for (rawRule in rules) {
                    val rule = Prefs.normalizeWebsite(rawRule)
                    if (rule.isEmpty()) continue
                    if (webTitles.any { titleMatchesExactSiteTitle(it, rule) }) {
                        return rule
                    }
                }
            }
        }

        return null
    }

    private fun extractRootBrand(normalizedRule: String): String? {
        if (normalizedRule.contains("/")) return null
        val parts = normalizedRule.split('.').filter { it.isNotEmpty() }
        val brand = when {
            parts.size == 2 -> parts[0]
            parts.size == 3 && parts[1] in secondLevelTlds -> parts[0]
            else -> return null
        }
        return if (brand.length >= 4) brand else null
    }

    private fun containsWholeWord(haystackLower: String, wordLower: String): Boolean {
        var idx = haystackLower.indexOf(wordLower)
        while (idx >= 0) {
            val beforeOk = idx == 0 || !haystackLower[idx - 1].isLetterOrDigit()
            val afterIdx = idx + wordLower.length
            val afterOk = afterIdx >= haystackLower.length || !haystackLower[afterIdx].isLetterOrDigit()
            if (beforeOk && afterOk) return true
            idx = haystackLower.indexOf(wordLower, idx + 1)
        }
        return false
    }

    private fun titleMatchesRuleBrand(rawTitle: String, normalizedRule: String): Boolean {
        val brand = extractRootBrand(normalizedRule) ?: return false
        return containsWholeWord(rawTitle.trim().lowercase(), brand)
    }

    private fun titleMatchesExactSiteTitle(rawTitle: String, normalizedRule: String): Boolean {
        val brand = extractRootBrand(normalizedRule) ?: return false
        val t = rawTitle.trim().lowercase()
        if (t == brand) return true
        return t.endsWith(" - $brand") ||
            t.endsWith(" | $brand") ||
            t.endsWith(" • $brand") ||
            t.endsWith(" · $brand") ||
            t.endsWith(" — $brand") ||
            t.startsWith("$brand - ") ||
            t.startsWith("$brand | ") ||
            t.startsWith("$brand: ") ||
            t.startsWith("$brand • ")
    }

    private fun hostMatchesRule(host: String, ruleHost: String): Boolean {
        return host == ruleHost || host.endsWith(".$ruleHost")
    }

    private fun matchBlockedWebsite(rawText: String, rules: Set<String>): String? {
        for (m in urlTokenRegex.findAll(rawText)) {
            var token = m.value.trim().lowercase()
            token = token.trimEnd('.', ',', ';', ':', '!', '?', ')', ']', '}', '"', '\'')
            if (token.startsWith("https://")) token = token.removePrefix("https://")
            if (token.startsWith("http://")) token = token.removePrefix("http://")
            val withoutQuery = token.substringBefore("?").substringBefore("#").trimEnd('/')
            val rawHost = withoutQuery.substringBefore("/").substringBefore(":").trim('.')
            if (!rawHost.contains(".")) continue
            val noWwwHost = if (rawHost.startsWith("www.")) rawHost.removePrefix("www.") else rawHost
            val curPath = if (withoutQuery.contains("/")) withoutQuery.substringAfter("/").trimEnd('/') else ""

            for (rawRule in rules) {
                val rule = Prefs.normalizeWebsite(rawRule)
                if (rule.isEmpty()) continue
                if (rule.contains("/")) {
                    val ruleHost = rule.substringBefore("/")
                    val rulePath = rule.substringAfter("/").trimEnd('/')
                    val hostOk = hostMatchesRule(rawHost, ruleHost) || hostMatchesRule(noWwwHost, ruleHost)
                    if (hostOk && (curPath == rulePath || curPath.startsWith("$rulePath/"))) {
                        return rule
                    }
                } else {
                    if (hostMatchesRule(rawHost, rule) || hostMatchesRule(noWwwHost, rule)) {
                        return rule
                    }
                }
            }
        }
        return null
    }
}
