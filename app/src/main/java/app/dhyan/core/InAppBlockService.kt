package app.dhyan.core

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Build
import android.util.DisplayMetrics
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import app.dhyan.DhyanApp
import app.dhyan.Graph
import app.dhyan.engine.BlockOverlay
import app.dhyan.engine.BlockReason
import app.dhyan.engine.BlockSpec
import app.dhyan.engine.OverlayAction
import app.dhyan.core.StudyRules
import app.dhyan.core.paletteFor
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Optional, opt-in content layer.
 *
 * It does three separate jobs, all only after the user enables them:
 *  - closes Shorts/Reels surfaces during a focus session;
 *  - checks the browser address bar against the local website rules;
 *  - checks the visible YouTube channel against the local study-channel list.
 *
 * Website detection accepts URL-bar nodes in the top quarter of the screen.
 * Video/social heuristics inspect visible node text and content descriptions;
 * their scans are broader than channel labels. Processing stays on-device.
 */
class InAppBlockService : AccessibilityService() {

    private var graph: Graph? = null
    private var overlay: BlockOverlay? = null

    private var lastShortsActionAt = 0L
    private var lastShortsScanAt = 0L
    private var lastWebsiteScanAt = 0L
    private var lastChannelScanAt = 0L
    private var lastWindowScanAt = 0L
    private var lastWindowBlock = false

    private var currentWebsite: String? = null
    private val websiteAllowedUntil = HashMap<String, Long>()

    override fun onServiceConnected() {
        super.onServiceConnected()
        val g = (application as? DhyanApp)?.graph
        graph = g
        if (g != null) {
            overlay = BlockOverlay(
                context = this,
                apps = g.apps,
                windowType = android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                palette = paletteFor(g.prefs.themeChoice),
            )
        }
        Log.i(TAG, "accessibility connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val e = event ?: return
        val g = graph ?: return

        // Split-screen changes are often reported with a null package name or
        // by SystemUI / the launcher, so check the window list before any
        // package filtering.
        if (e.eventType == AccessibilityEvent.TYPE_WINDOWS_CHANGED) {
            checkSplitAndPopup(g)
        }

        val pkg = e.packageName?.toString() ?: return
        if (pkg == packageName) return
        if (pkg == "com.android.systemui") return

        if (pkg in StudyRules.BROWSER_PACKAGES) {
            handleBrowser(g, pkg)
            return
        }
        if (pkg in StudyRules.YOUTUBE_PACKAGES) {
            // Shorts detection must run even when study-channel rules are off;
            // the two protections are independent.
            handleShorts(g, pkg)
            handleYouTube(g, pkg)
            return
        }
        if (pkg !in SHORTS_TARGETS) {
            // Only hide a study surface once the foreground app has really left
            // the browser / YouTube. Keyboard, system and our own overlay events
            // must not dismiss it.
            val active = foregroundAppPackage()
            if (active != null && active != packageName &&
                active !in StudyRules.BROWSER_PACKAGES &&
                active !in StudyRules.YOUTUBE_PACKAGES && active !in SHORTS_TARGETS
            ) {
                hideStudyOverlay()
            }
            return
        }

        handleShorts(g, pkg)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        overlay?.hide()
        overlay = null
        graph = null
        super.onDestroy()
    }

    // ---- Shorts / Reels ----

    private fun handleShorts(g: Graph, pkg: String) {
        if (!g.prefs.blockShortsInFocus) return
        val focus = g.focus.state.value
        if (!focus.running || focus.paused || focus.isBreak) return
        // Do not act on a background app: only the visible surface may be closed.
        if (foregroundAppPackage() != pkg) return

        val at = System.currentTimeMillis()
        if (at - lastShortsActionAt < 4_000L) return
        if (at - lastShortsScanAt < 1_200L) return
        lastShortsScanAt = at

        val root = rootFor(pkg) ?: return
        if (!looksLikeShortForm(root, pkg)) return

        lastShortsActionAt = at
        performGlobalAction(GLOBAL_ACTION_BACK)
        Log.i(TAG, "closed short-form surface in $pkg")
    }

    private fun looksLikeShortForm(root: AccessibilityNodeInfo, pkg: String): Boolean {
        var affordances = 0
        var hasProgress = false
        var hasShortsLabel = false

        walk(root) { node ->
            val desc = node.contentDescription?.toString()?.lowercase().orEmpty()
            val text = node.text?.toString()?.lowercase().orEmpty()

            if (desc.contains("like") || desc.contains("comment") ||
                desc.contains("share") || desc.contains("remix")
            ) {
                affordances++
            }
            if (TIMESTAMP.matches(text)) hasProgress = true
            if (text == "shorts" || desc.contains("shorts")) hasShortsLabel = true
        }

        return when (pkg) {
            "com.google.android.youtube" -> hasShortsLabel && affordances >= 3 && !hasProgress
            "com.instagram.android" -> affordances >= 4 && !hasProgress
            else -> affordances >= 4 && !hasProgress
        }
    }

    // ---- Websites ----

    private fun handleBrowser(g: Graph, pkg: String) {
        val at = System.currentTimeMillis()
        if (at - lastWebsiteScanAt < 700L) return
        lastWebsiteScanAt = at

        if (!g.prefs.websiteBlocking && !g.prefs.productiveMode) {
            hideStudyOverlay()
            return
        }

        val focus = g.focus.state.value
        val focusActive = focus.running && !focus.paused && !focus.isBreak
        if (!focusActive) {
            hideStudyOverlay()
            return
        }
        // A background tab update must not put a block screen over the launcher.
        if (foregroundAppPackage() != pkg) {
            hideIfWebsite()
            return
        }
        // A channel block from YouTube must not survive into the browser.
        if (overlay?.showingFor == "channel") overlay?.hide()
        val productive = g.prefs.productiveMode

        val root = rootFor(pkg) ?: return
        val raw = findUrl(root)
        val domain = StudyRules.normalizeDomain(raw)
        if (domain == null) {
            // No address bar visible (for example a chooser or a blank tab).
            // Do not guess from page content.
            return
        }

        if ((websiteAllowedUntil[domain] ?: 0L) > at) {
            hideIfWebsite()
            return
        }

        val decision = StudyRules.decide(
            domain = domain,
            rules = g.db.websites(),
            productiveMode = productive,
        )
        if (decision == WebsiteDecision.ALLOW) {
            hideIfWebsite()
            return
        }

        currentWebsite = domain
        val key = "web:$domain"
        if (overlay?.showingFor == key) return

        val strict = decision == WebsiteDecision.BLOCK_STRICT || productive
        val title = if (productive) "Study mode" else "That site is blocked"
        val body = if (productive) {
            "$domain is not on your allowed list. Add it in Study if it belongs to your work."
        } else {
            "$domain is on your block list."
        }
        showStudyBlock(
            spec = BlockSpec(
                appId = pkg,
                appLabel = g.apps.label(pkg),
                reason = BlockReason.WEBSITE,
                title = title,
                body = body,
                canEndSession = false,
                strict = strict,
                canSnooze = !strict,
                leaveLabel = "Go back",
            ),
            key = key,
            onAction = { action ->
                when (action) {
                    is OverlayAction.Leave -> {
                        hideStudyOverlay()
                        performGlobalAction(GLOBAL_ACTION_BACK)
                    }
                    is OverlayAction.Snooze -> {
                        websiteAllowedUntil[domain] = System.currentTimeMillis() + action.ms
                        hideStudyOverlay()
                    }
                    else -> Unit
                }
            },
        )
    }

    private fun findUrl(root: AccessibilityNodeInfo): String? {
        for (id in URL_BAR_IDS) {
            val nodes = try {
                root.findAccessibilityNodeInfosByViewId(id)
            } catch (e: Exception) {
                null
            }
            nodes?.firstOrNull()?.let { node ->
                val text = node.text?.toString()?.trim().orEmpty()
                if (text.isNotEmpty()) return text
            }
        }

        // Fallback for browsers that do not expose a stable resource id: only
        // accept an editable/url-like node in the top quarter of the screen.
        var found: String? = null
        val screenHeight = realScreenMetrics().heightPixels
        walk(root) { node ->
            if (found != null) return@walk
            val cls = node.className?.toString().orEmpty()
            val id = node.viewIdResourceName.orEmpty()
            val text = node.text?.toString()?.trim().orEmpty()
            if (text.isEmpty()) return@walk
            val looksEditable = cls.contains("EditText", ignoreCase = true) ||
                id.contains("url", ignoreCase = true) ||
                id.contains("location", ignoreCase = true)
            if (!looksEditable) return@walk
            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (rect.top > screenHeight / 4) return@walk
            if (StudyRules.normalizeDomain(text) != null || text.startsWith("http")) {
                found = text
            }
        }
        return found
    }

    private fun hideIfWebsite() {
        val showing = overlay?.showingFor ?: return
        if (showing.startsWith("web:")) {
            overlay?.hide()
            currentWebsite = null
        }
    }

    // ---- YouTube study channels ----

    private fun handleYouTube(g: Graph, pkg: String) {
        if (!g.prefs.youtubeStudyMode && !g.prefs.productiveMode) {
            hideIfChannel()
            return
        }
        val focus = g.focus.state.value
        if (!focus.running || focus.paused || focus.isBreak) {
            hideIfChannel()
            return
        }
        // A paused or background YouTube must not keep a block screen over
        // whatever the user is actually looking at.
        if (foregroundAppPackage() != pkg) {
            hideIfChannel()
            return
        }
        // A website block from the browser must not survive into YouTube.
        hideIfWebsite()

        val at = System.currentTimeMillis()
        if (at - lastChannelScanAt < 1_500L) return
        lastChannelScanAt = at

        val channels = g.db.channels()
        if (channels.isEmpty()) {
            showStudyBlock(
                spec = BlockSpec(
                    appId = pkg,
                    appLabel = g.apps.label(pkg),
                    reason = BlockReason.STUDY,
                    title = "Add a study channel first",
                    body = "YouTube study mode is on, but no channels are allowed yet. Open Study in Dhyan and add the channels you want to study with.",
                    canEndSession = false,
                    strict = true,
                    leaveLabel = "Go home",
                ),
                key = "channel",
                onAction = { action ->
                    if (action is OverlayAction.Leave) {
                        hideStudyOverlay()
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    }
                },
            )
            return
        }

        val root = rootFor(pkg) ?: return
        val texts = ArrayList<String>(80)
        walk(root) { node ->
            node.text?.toString()?.let { if (it.isNotBlank()) texts.add(it) }
            node.contentDescription?.toString()?.let { if (it.isNotBlank()) texts.add(it) }
        }

        val allowed = channels.any { rule ->
            texts.any { text -> StudyRules.channelAllowed(text, listOf(rule)) }
        }
        if (allowed) {
            hideIfChannel()
            return
        }

        val handle = texts.firstOrNull { StudyRules.isHandleLike(it) }
        val feed = StudyRules.looksLikeYouTubeFeed(texts)
        if (handle == null && !feed) {
            // Not enough evidence to tell a video from the home feed. Under-block
            // rather than interrupt a legitimate lecture.
            return
        }

        showStudyBlock(
            spec = BlockSpec(
                appId = pkg,
                appLabel = g.apps.label(pkg),
                reason = BlockReason.STUDY,
                title = "Study mode",
                body = if (handle != null) {
                    "$handle is not on your study list. Add it in Dhyan or open an allowed channel."
                } else {
                    "The YouTube home feed is off during focus. Open a channel from your study list."
                },
                canEndSession = false,
                strict = true,
                leaveLabel = "Go home",
            ),
            key = "channel",
            onAction = { action ->
                if (action is OverlayAction.Leave) {
                    hideStudyOverlay()
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
            },
        )
    }

    private fun hideIfChannel() {
        if (overlay?.showingFor == "channel") overlay?.hide()
    }

    // ---- Split screen and floating windows ----

    private fun checkSplitAndPopup(g: Graph) {
        if (!g.prefs.splitPopupBlock) return
        val focus = g.focus.state.value
        if (!focus.running || focus.paused || focus.isBreak) {
            if (lastWindowBlock) {
                lastWindowBlock = false
                hideIfWindow()
            }
            return
        }

        val at = System.currentTimeMillis()
        if (at - lastWindowScanAt < 1_200L) return
        lastWindowScanAt = at

        val allWindows = try {
            this.windows
        } catch (e: Exception) {
            null
        } ?: return

        val screen = realScreenMetrics()
        val screenArea = (screen.widthPixels.toLong() * screen.heightPixels.toLong()).coerceAtLeast(1L)
        val appWindows = ArrayList<AccessibilityWindowInfo>()
        var largestArea = 0L
        var largestPackage: String? = null

        for (w in allWindows) {
            if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val root = w.root ?: continue
            val pkg = root.packageName?.toString() ?: continue
            if (pkg == packageName) continue
            if (pkg == "com.android.systemui") continue
            if (pkg in AppsRepo.ALWAYS_ALLOWED) continue
            val rect = Rect()
            w.getBoundsInScreen(rect)
            val area = rect.width().toLong() * rect.height().toLong()
            val ratio = area.toDouble() / screenArea
            if (ratio < 0.02) continue
            appWindows.add(w)
            if (area > largestArea) {
                largestArea = area
                largestPackage = pkg
            }
        }

        val split = appWindows
            .map { w ->
                val rect = Rect()
                w.getBoundsInScreen(rect)
                val area = rect.width().toLong() * rect.height().toLong()
                area.toDouble() / screenArea
            }
            .count { it > 0.18 } >= 2

        val popup = appWindows.any { w ->
            val root = w.root ?: return@any false
            val pkg = root.packageName?.toString() ?: return@any false
            if (pkg == largestPackage) return@any false
            val rect = Rect()
            w.getBoundsInScreen(rect)
            val area = rect.width().toLong() * rect.height().toLong()
            val ratio = area.toDouble() / screenArea
            ratio in 0.02..0.35
        }

        if (!split && !popup) {
            if (lastWindowBlock) {
                lastWindowBlock = false
                hideIfWindow()
            }
            return
        }

        lastWindowBlock = true
        val key = "window"
        if (overlay?.showingFor == key) return

        val title = if (split) "Split screen is off during focus" else "Floating windows are off during focus"
        showStudyBlock(
            spec = BlockSpec(
                appId = packageName,
                appLabel = "Dhyan",
                reason = BlockReason.STUDY,
                title = title,
                body = "Close the second window to continue. The focus session is still running.",
                canEndSession = !focus.lockedIn,
                strict = focus.lockedIn,
                leaveLabel = "Go home",
            ),
            key = key,
            onAction = { action ->
                when (action) {
                    is OverlayAction.Leave -> {
                        hideStudyOverlay()
                        performGlobalAction(GLOBAL_ACTION_HOME)
                    }
                    is OverlayAction.EndSession -> {
                        g.focus.end(completed = false)
                        hideStudyOverlay()
                    }
                    else -> Unit
                }
            },
        )
    }

    private fun hideIfWindow() {
        if (overlay?.showingFor == "window") overlay?.hide()
    }

    // ---- shared ----

    private fun showStudyBlock(
        spec: BlockSpec,
        key: String,
        onAction: (OverlayAction) -> Unit,
    ) {
        val o = overlay ?: return
        if (o.showingFor == key) return
        val g = graph ?: return
        o.updatePalette(paletteFor(g.prefs.themeChoice))
        o.show(spec, key, onAction)
    }

    private fun hideStudyOverlay() {
        val o = overlay ?: return
        val showing = o.showingFor ?: return
        if (showing.startsWith("web:") || showing == "channel" || showing == "window") {
            o.hide()
            currentWebsite = null
            lastWindowBlock = false
        }
    }

    /**
     * The accessibility "active" window can become our own overlay while a
     * block screen is up. For content checks, prefer the application window of
     * the package that produced the event so the browser/YouTube tree is still
     * readable behind the overlay.
     */
    private fun rootFor(pkg: String): AccessibilityNodeInfo? {
        val active = rootInActiveWindow
        if (active?.packageName?.toString() == pkg) return active
        val all = try {
            windows
        } catch (e: Exception) {
            null
        } ?: return active
        for (w in all) {
            if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val root = w.root ?: continue
            if (root.packageName?.toString() == pkg) return root
        }
        return active
    }

    /**
     * Topmost real application package. Our overlay is not an application
     * window, so it is skipped and the app underneath is reported instead.
     */
    private fun foregroundAppPackage(): String? {
        val activePkg = rootInActiveWindow?.packageName?.toString()
        if (activePkg != null && activePkg != packageName) return activePkg
        val all = try {
            windows
        } catch (e: Exception) {
            null
        } ?: return activePkg
        var best: String? = null
        var bestLayer = -1
        for (w in all) {
            if (w.type != AccessibilityWindowInfo.TYPE_APPLICATION) continue
            val pkg = w.root?.packageName?.toString() ?: continue
            if (pkg == packageName) continue
            if (w.layer > bestLayer) {
                bestLayer = w.layer
                best = pkg
            }
        }
        return best ?: activePkg
    }

    private fun realScreenMetrics(): DisplayMetrics {
        val metrics = DisplayMetrics()
        val wm = getSystemService(android.content.Context.WINDOW_SERVICE) as android.view.WindowManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = wm.currentWindowMetrics.bounds
            metrics.widthPixels = bounds.width()
            metrics.heightPixels = bounds.height()
        } else {
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getRealMetrics(metrics)
        }
        return metrics
    }

    private inline fun walk(root: AccessibilityNodeInfo, action: (AccessibilityNodeInfo) -> Unit) {
        val stack = ArrayDeque<AccessibilityNodeInfo>()
        stack.add(root)
        var visited = 0
        while (stack.isNotEmpty() && visited < 600) {
            val node = stack.removeLast()
            visited++
            try {
                action(node)
            } catch (e: Exception) {
                // A node can be recycled while we walk a live window. Skip it.
            }
            for (i in 0 until node.childCount) {
                try {
                    node.getChild(i)?.let { stack.add(it) }
                } catch (e: Exception) {
                    // Same recycled-node race; the rest of the tree is still useful.
                }
            }
        }
    }

    companion object {
        private const val TAG = "InAppBlock"
        private val SHORTS_TARGETS = setOf(
            "com.google.android.youtube",
            "com.instagram.android",
            "com.zhiliaoapp.musically",
            "com.facebook.katana",
            "com.twitter.android",
            "com.reddit.frontpage",
        )
        private val TIMESTAMP = Regex("^\\d{1,2}:\\d{2}(:\\d{2})?$")
        private val URL_BAR_IDS = listOf(
            "com.android.chrome:id/url_bar",
            "com.brave.browser:id/url_bar",
            "com.microsoft.emmx:id/url_bar",
            "com.sec.android.app.sbrowser:id/location_bar_edit_text",
            "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
            "org.mozilla.firefox:id/url_bar_title",
            "com.duckduckgo.mobile.android:id/omnibarTextInput",
        )
    }
}
