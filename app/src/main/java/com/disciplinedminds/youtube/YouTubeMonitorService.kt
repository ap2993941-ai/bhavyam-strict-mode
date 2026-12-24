// SPDX-License-Identifier: GPL-3.0-or-later
// Reels/Shorts/18+/Split-screen/Website detection adapted from Curbox, reels-blocker,
// and Bhavyam-v14 (ShortsGuard), unified inside BHAVYAM Focus.
package com.disciplinedminds.youtube

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.disciplinedminds.distraction.DistractionPopupActivity
import com.disciplinedminds.focus.AppClassifier
import com.disciplinedminds.guard.GUARD_TARGETS
import com.disciplinedminds.guard.GuardRewards
import com.disciplinedminds.guard.GuardRulesStore
import com.disciplinedminds.guard.ShortVideoTarget
import com.disciplinedminds.pref.PreferenceDataHelper
import com.disciplinedminds.reels.BreakGate
import com.disciplinedminds.reels.Bucket
import com.disciplinedminds.reels.Detect
import com.disciplinedminds.reels.ReelsLimitStore
import kotlin.math.min

/**
 * Unified Accessibility Service combining:
 * 1. Always-on 18+ content blocking (Chrome, Brave, Edge, Samsung Internet, Firefox + YouTube titles).
 * 2. Custom website blocking (skipped while URL bar is focused).
 * 3. Split-screen & floating window / PiP blocking for limited & short-video apps.
 * 4. Per-app daily limits + 5-hour/day (35h/week) smart weekly cap tracking.
 * 5. Expanded short-video targets (YT Videos/Shorts, Snapchat Spotlight, FB Reels, TikTok, Moj, Josh).
 * 6. Daily Instagram / non-study YouTube / Shorts+FB Reels limits with YouTube study detection.
 * 7. Daily clean-day coin & streak rewards.
 * 8. Existing distraction time-budget popup + 1-tap Study Apps switcher.
 */
class YouTubeMonitorService : AccessibilityService() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var preferenceHelper: PreferenceDataHelper
    private val store by lazy { ReelsLimitStore(this) }
    private val guardRules by lazy { GuardRulesStore(this) }

    private var studying = false
    private var dialogView: View? = null
    private var lastPopupPackage = ""
    private var lastPopupTimeMillis = 0L
    private var lastActionElapsed = 0L

    private val hideDialog = Runnable { removeDialog() }
    private val tick = object : Runnable {
        override fun run() {
            checkAll()
            handler.postDelayed(this, STEP_SECONDS * 1000L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        preferenceHelper = PreferenceDataHelper.getInstance(this)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg == packageName || preferenceHelper.isSilentlyProtected(pkg)) return
        if (!AppClassifier.isDistractionPopupTarget(pkg)) return

        // If strictly blocked right now, AppBlockService handles the block overlay
        val isBlockingNow = (preferenceHelper.isStudyMode() ||
            (preferenceHelper.isTimerBlockingEnabled() &&
                preferenceHelper.isTimerActive() &&
                preferenceHelper.getRemainingTimerTime() > 0)) && !preferenceHelper.isInBreak()
        if (isBlockingNow && preferenceHelper.isBlocked(pkg)) return

        // Skip budget popup if daily limit is already exceeded
        val bucket = when (pkg) {
            INSTAGRAM -> Bucket.INSTA
            YOUTUBE -> Bucket.YOUTUBE
            else -> null
        }
        if (bucket != null && store.isOver(bucket)) return
        if (guardRules.appBlockReason(pkg) != null) return

        // If user already picked a budget that hasn't expired, let them watch
        if (preferenceHelper.hasActiveBudget(pkg)) return

        val now = System.currentTimeMillis()
        if (pkg == lastPopupPackage && now - lastPopupTimeMillis < 4_000L) return
        lastPopupPackage = pkg
        lastPopupTimeMillis = now

        try {
            val intent = Intent(this, DistractionPopupActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(DistractionPopupActivity.EXTRA_PACKAGE_NAME, pkg)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Unable to launch distraction popup", e)
        }
    }

    private fun checkAll() {
        try {
            store.rollDay()
            GuardRewards.evaluateDaily(guardRules)
            val pm = getSystemService(PowerManager::class.java) ?: return
            if (!pm.isInteractive) return

            // 1. Split-screen / floating window anti-bypass for limited or short-video apps
            if (checkSplitOrFloatingWindow()) return

            val root = rootInActiveWindow ?: return
            val pkg = root.packageName?.toString() ?: return
            if (pkg == packageName || preferenceHelper.isSilentlyProtected(pkg)) return

            // 2. Always-on 18+ blocking + custom blocked websites (never paused, even in breaks)
            val urlId = BROWSERS[pkg]
            if (urlId != null) {
                val bar = findOnScreen(root, "$pkg:id/$urlId")
                if (bar != null && !bar.isFocused) {
                    val urlText = bar.text?.toString().orEmpty()
                    if (Detect.isAdult(urlText)) {
                        blockWithOverlay(GLOBAL_ACTION_BACK, "18+ content blocked", markHit = true)
                        return
                    }
                    if (guardRules.isSiteBlocked(urlText)) {
                        blockWithOverlay(GLOBAL_ACTION_BACK, "Website blocked", markHit = true)
                        return
                    }
                }
                return
            }

            var title = ""
            var player: AccessibilityNodeInfo? = null
            if (pkg == YOUTUBE) {
                player = findOnScreen(root, "$YOUTUBE:id/watch_player")
                player?.let { title = textBelow(root, bounds(it).bottom) }
                if (Detect.isAdult(title)) {
                    blockWithOverlay(GLOBAL_ACTION_HOME, "18+ content blocked", markHit = true)
                    return
                }
            }

            // Pause daily limits during Strict Mode break windows
            if (BreakGate.isPaused(this) || preferenceHelper.isInBreak()) return

            // 3. Per-app daily limit & 5h/day weekly cap check
            val isYouTubeStudying = pkg == YOUTUBE && player != null && isYouTubeStudy(title)
            if (guardRules.appLimitMinutes(pkg) > 0 && !isYouTubeStudying) {
                val reason = guardRules.appBlockReason(pkg)
                if (reason != null) {
                    blockWithOverlay(GLOBAL_ACTION_HOME, reason, markHit = true)
                    return
                }
                guardRules.tickApp(pkg, STEP_SECONDS)
            }

            // 4. Expanded short-video targets (Snapchat Spotlight, TikTok, Moj, Josh, FB Reels, YT Shorts)
            val matchedTarget = findActiveTarget(root, pkg, isYouTubeStudying)
            if (matchedTarget != null) {
                if (guardRules.isTargetOver(matchedTarget)) {
                    guardRules.addTargetBlock(matchedTarget)
                    val action = if (matchedTarget.viewId == null) GLOBAL_ACTION_HOME else GLOBAL_ACTION_BACK
                    blockWithOverlay(action, "${matchedTarget.name}: daily limit reached", markHit = true)
                    return
                } else if (guardRules.targetLimitMinutes(matchedTarget) > 0) {
                    guardRules.tickTarget(matchedTarget, STEP_SECONDS)
                }
            }

            // 5. Daily Reels/Insta/YouTube bucket limits & study points
            val bucket = when (pkg) {
                INSTAGRAM -> Bucket.INSTA
                FACEBOOK -> if (isFacebookReel(root)) Bucket.SHORTS else return
                YOUTUBE -> when {
                    findOnScreen(root, "$YOUTUBE:id/reel_recycler") != null -> Bucket.SHORTS
                    player != null -> {
                        if (isYouTubeStudying) {
                            store.addStudy(STEP_SECONDS)
                            return
                        }
                        Bucket.YOUTUBE
                    }
                    else -> return
                }
                else -> return
            }

            if (store.isOver(bucket)) {
                val action = if (bucket == Bucket.SHORTS) GLOBAL_ACTION_BACK else GLOBAL_ACTION_HOME
                blockWithOverlay(
                    action,
                    "${bucket.label}: aaj ka limit khatam. Raat 12 baje ke baad khulega.",
                    markHit = true
                )
            } else {
                store.add(bucket, STEP_SECONDS)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error during unified accessibility check", e)
        }
    }

    private fun isYouTubeStudy(title: String): Boolean {
        if (title.isNotBlank()) studying = Detect.isStudy(title)
        return studying
    }

    private fun findActiveTarget(
        root: AccessibilityNodeInfo,
        pkg: String,
        isYouTubeStudying: Boolean
    ): ShortVideoTarget? {
        return GUARD_TARGETS
            .filter { it.pkg == pkg && guardRules.isTargetEnabled(it) }
            .sortedBy { it.isVideo } // Check Shorts before normal video player
            .firstOrNull { target ->
                val visible = isTargetVisible(root, target)
                visible && !(target.isVideo && isYouTubeStudying)
            }
    }

    private fun isTargetVisible(root: AccessibilityNodeInfo, t: ShortVideoTarget): Boolean {
        val id = t.viewId ?: return true
        if (id.startsWith("tab:")) {
            val label = id.removePrefix("tab:")
            return root.findAccessibilityNodeInfosByText(label).any { it.isVisibleToUser && it.isSelected } ||
                isFacebookReel(root)
        }
        return root.findAccessibilityNodeInfosByViewId("${t.pkg}:id/$id").any { it.isVisibleToUser }
    }

    private fun checkSplitOrFloatingWindow(): Boolean {
        val blockSplit = guardRules.isSplitScreenBlocked()
        val blockFloat = guardRules.isFloatingWindowBlocked()
        if (!blockSplit && !blockFloat) return false
        if (BreakGate.isPaused(this) || preferenceHelper.isInBreak()) return false

        val screen = resources.displayMetrics
        val appWindows = try {
            windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
        } catch (_: Exception) {
            return false
        }

        for (w in appWindows) {
            val pkg = w.root?.packageName?.toString() ?: continue
            if (pkg == packageName || preferenceHelper.isSilentlyProtected(pkg)) continue
            val isMonitored = guardRules.appLimitMinutes(pkg) > 0 ||
                GUARD_TARGETS.any { it.pkg == pkg && guardRules.isTargetEnabled(it) } ||
                preferenceHelper.isBlocked(pkg)
            if (!isMonitored) continue

            val rect = Rect().also { w.getBoundsInScreen(it) }
            val isSmall = rect.width() < screen.widthPixels * 0.9 || rect.height() < screen.heightPixels * 0.7
            val isPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) w.isInPictureInPictureMode else false
            val splitHit = appWindows.size > 1 && blockSplit
            val floatHit = (isSmall || isPip) && blockFloat

            if (splitHit || floatHit) {
                blockWithOverlay(GLOBAL_ACTION_HOME, "Split screen / floating window blocked", markHit = false)
                return true
            }
        }
        return false
    }

    private fun blockWithOverlay(action: Int, message: String, markHit: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastActionElapsed < 1500L) return
        lastActionElapsed = now
        if (markHit) GuardRewards.markLimitHit(guardRules)
        performGlobalAction(action)
        preferenceHelper.incrementBlockedAttempts()
        showPastelDialog(message)
    }

    /** Text just below the YouTube player, where the video title sits. */
    private fun textBelow(root: AccessibilityNodeInfo, top: Int): String {
        val end = top + resources.displayMetrics.heightPixels / 5
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        val out = StringBuilder()
        var visited = 0
        while (queue.isNotEmpty() && visited++ < 1500) {
            val node = queue.removeFirst()
            if (isOnScreen(node) && bounds(node).top in top..end) {
                node.text?.let { out.append(it).append(' ') }
                node.contentDescription?.let { out.append(it).append(' ') }
            }
            queue.addAll(children(node))
        }
        return out.toString()
    }

    private fun isFacebookReel(root: AccessibilityNodeInfo): Boolean {
        val screen = resources.displayMetrics
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited++ < 1500) {
            val node = queue.removeFirst()
            if (node.contentDescription?.toString() == "Reels tab details" && isOnScreen(node)) return true
            if (node.className == "androidx.recyclerview.widget.RecyclerView" && isOnScreen(node)) {
                val box = bounds(node)
                if (box.width() >= screen.widthPixels * 0.9 &&
                    box.height() >= screen.heightPixels * 0.7 &&
                    children(node).any { isReelPage(it) }
                ) return true
            }
            queue.addAll(children(node))
        }
        return false
    }

    private fun isReelPage(page: AccessibilityNodeInfo): Boolean {
        val pageBox = bounds(page)
        if (!isOnScreen(page) || pageBox.width() < resources.displayMetrics.widthPixels * 0.9) return false
        var node = page
        repeat(8) {
            node = node.getChild(0) ?: return false
            val box = bounds(node)
            if (box.width() < pageBox.width() * 0.5 || box.height() < pageBox.height() * 0.5) return false
            if (node.className == "android.widget.FrameLayout") return true
        }
        return false
    }

    private fun children(node: AccessibilityNodeInfo) =
        (0 until node.childCount).mapNotNull { node.getChild(it) }

    private fun bounds(node: AccessibilityNodeInfo) = Rect().also { node.getBoundsInScreen(it) }

    private fun isOnScreen(node: AccessibilityNodeInfo): Boolean {
        if (!node.isVisibleToUser) return false
        val box = bounds(node)
        val screen = resources.displayMetrics
        return box.right > 0 && box.left < screen.widthPixels &&
            box.bottom > 0 && box.top < screen.heightPixels
    }

    private fun findOnScreen(root: AccessibilityNodeInfo, id: String) =
        root.findAccessibilityNodeInfosByViewId(id).firstOrNull { isOnScreen(it) }

    private fun showPastelDialog(message: String) {
        if (dialogView != null) return
        val dp = resources.displayMetrics.density
        val pad = (22 * dp).toInt()
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(pad, pad, pad, pad)
            background = GradientDrawable().apply {
                setColor(Color.WHITE)
                cornerRadius = 24 * dp
                setStroke((1 * dp).toInt(), Color.parseColor("#D6ECFA"))
            }
            addView(TextView(context).apply {
                text = message
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#0F172A"))
                gravity = Gravity.CENTER
            })
            addView(Button(context).apply {
                text = "OK"
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#0EA5E9"))
                    cornerRadius = 14 * dp
                }
                setOnClickListener { removeDialog() }
            }, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (44 * dp).toInt()
            ).apply {
                topMargin = (14 * dp).toInt()
            })
        }
        val params = WindowManager.LayoutParams(
            min(resources.displayMetrics.widthPixels - (32 * dp).toInt(), (310 * dp).toInt()),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        try {
            getSystemService(WindowManager::class.java)?.addView(box, params)
            dialogView = box
            handler.postDelayed(hideDialog, 2500L)
        } catch (e: Exception) {
            Log.e(TAG, "Unable to show block dialog", e)
        }
    }

    private fun removeDialog() {
        handler.removeCallbacks(hideDialog)
        dialogView?.let { view ->
            try {
                getSystemService(WindowManager::class.java)?.removeView(view)
            } catch (_: Exception) {
            }
        }
        dialogView = null
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        removeDialog()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "YouTubeMonitorService"
        private const val STEP_SECONDS = 2
        private val BROWSERS = mapOf(
            "com.android.chrome" to "url_bar",
            "com.brave.browser" to "url_bar",
            "com.microsoft.emmx" to "url_bar",
            "com.sec.android.app.sbrowser" to "location_bar_edit_text",
            "org.mozilla.firefox" to "mozac_browser_toolbar_url_view"
        )
        private const val INSTAGRAM = "com.instagram.android"
        private const val YOUTUBE = "com.google.android.youtube"
        private const val FACEBOOK = "com.facebook.katana"
    }
}
