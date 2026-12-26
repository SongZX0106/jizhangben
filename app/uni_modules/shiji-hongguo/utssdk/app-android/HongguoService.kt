package uts.sdk.modules.shijiHongguo

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.app.Activity
import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo

class HongguoService : AccessibilityService() {
    companion object {
        private const val PREFS = "shiji_hongguo"
        private const val SPLASH = "splash"
        private const val SWIPE = "swipe"

        fun state(context: Context): String {
            val component = ComponentName(context, HongguoService::class.java)
            try {
                context.packageManager.getServiceInfo(component, 0)
            } catch (_: PackageManager.NameNotFoundException) {
                return "missing"
            }
            val manager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
            val enabled = manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
                .any { ComponentName.unflattenFromString(it.id) == component }
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            return listOf(enabled, prefs.getBoolean(SPLASH, false), prefs.getBoolean(SWIPE, false),
                Build.VERSION.SDK_INT >= 24).joinToString(",")
        }

        fun configure(context: Context, splash: Boolean, swipe: Boolean): Boolean {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putBoolean(SPLASH, splash).putBoolean(SWIPE, swipe && Build.VERSION.SDK_INT >= 24).apply()
            return true
        }

        fun openSettings(activity: Activity): Boolean = try {
            activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            true
        } catch (_: android.content.ActivityNotFoundException) { false }
    }

    private val prefs by lazy { getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    private val handler = Handler(Looper.getMainLooper())
    private val gate = PromptGate()
    private var lastEvent = -1L
    private var splashUntil = 0L
    private var pendingConfirm = false
    private var scheduled = false
    private var inMiniGame = false
    private val check = Runnable { inspect() }
    private val watch = Runnable { inspect() }
    private val confirmSwipe = Runnable {
        pendingConfirm = false
        inspect(true)
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo?.apply {
            flags = flags or
                AccessibilityServiceInfo.FLAG_INCLUDE_NOT_IMPORTANT_VIEWS or
                AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.packageName?.toString() != HongguoRules.TARGET) return
        if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val name = event.className?.toString().orEmpty()
            if (name.contains("Activity")) {
                inMiniGame = name.contains("MiniGameActivity")
            }
        }
        if (!prefs.getBoolean(SPLASH, false) && !prefs.getBoolean(SWIPE, false)) return
        val now = SystemClock.elapsedRealtime()
        if (lastEvent < 0 || now - lastEvent > 15000) splashUntil = now + 10000
        lastEvent = now
        if (!scheduled) {
            scheduled = true
            handler.postDelayed(check, 120)
        }
    }

    private fun inspect(confirming: Boolean = false) {
        if (!confirming) scheduled = false
        val locked = (getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isKeyguardLocked
        if (locked || resources.configuration.orientation != Configuration.ORIENTATION_PORTRAIT) return
        val roots = hongguoRoots()
        if (roots.isEmpty()) return
        val active = roots.first()
        val frame = portraitFrame(roots) ?: return
        val now = SystemClock.elapsedRealtime()
        if (!confirming && prefs.getBoolean(SPLASH, false) && now < splashUntil) {
            val button = findSkip(active, frame)
            if (button != null && button.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                splashUntil = 0
                return
            }
        }
        if (Build.VERSION.SDK_INT < 24 || !prefs.getBoolean(SWIPE, false)) return
        val visible = adVisible(roots)
        if (!visible) {
            gate.allow(false, now)
            handler.removeCallbacks(confirmSwipe)
            handler.removeCallbacks(watch)
            pendingConfirm = false
            return
        }
        handler.removeCallbacks(watch)
        handler.postDelayed(watch, 800)
        if (!gate.allow(true, now)) return
        if (!confirming) {
            if (!pendingConfirm) {
                pendingConfirm = true
                handler.postDelayed(confirmSwipe, 650)
            }
            return
        }
        val path = Path().apply {
            moveTo(frame.exactCenterX(), frame.top + frame.height() * 0.72f)
            lineTo(frame.exactCenterX(), frame.top + frame.height() * 0.27f)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, 320)
        if (dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)) {
            gate.markHandled(now)
            handler.postDelayed(watch, 900)
        }
    }

    private fun hongguoRoots(): List<AccessibilityNodeInfo> {
        val roots = ArrayList<AccessibilityNodeInfo>()
        fun add(node: AccessibilityNodeInfo?) {
            if (node?.packageName?.toString() != HongguoRules.TARGET) return
            if (roots.any { it.windowId == node.windowId }) return
            roots.add(node)
        }
        add(rootInActiveWindow)
        if (Build.VERSION.SDK_INT >= 21) {
            windows?.forEach { window ->
                if (window.type == AccessibilityWindowInfo.TYPE_APPLICATION ||
                    window.type == AccessibilityWindowInfo.TYPE_SYSTEM) add(window.root)
            }
        }
        return roots
    }

    private fun portraitFrame(roots: List<AccessibilityNodeInfo>): Rect? {
        var best: Rect? = null
        for (root in roots) {
            val box = Rect().also { root.getBoundsInScreen(it) }
            if (box.isEmpty || box.width() >= box.height()) continue
            if (best == null || box.height() * box.width() > best.height() * best.width()) best = box
        }
        return best
    }

    private fun adVisible(roots: List<AccessibilityNodeInfo>): Boolean {
        var prompt = false
        var playable = false
        var dramaChrome = false
        for (root in roots) {
            val frame = Rect().also { root.getBoundsInScreen(it) }
            if (frame.isEmpty || frame.width() >= frame.height()) continue
            if (hasContinuePrompt(root, frame)) prompt = true
            if (hasPlayableAd(root, frame)) playable = true
            if (hasDramaChrome(root, frame)) dramaChrome = true
        }
        if (prompt) return true
        return playable && !dramaChrome && !inMiniGame
    }

    private fun hasContinuePrompt(root: AccessibilityNodeInfo, frame: Rect): Boolean {
        val queries = arrayOf("上滑", "继续上滑", "继续观看短剧", "继续看短剧")
        for (query in queries) {
            val nodes = root.findAccessibilityNodeInfosByText(query) ?: continue
            if (nodes.any {
                    it.isVisibleToUser && it.packageName?.toString() == HongguoRules.TARGET &&
                        HongguoRules.isContinue(label(it)) && inside(it, frame)
                }) return true
        }
        return false
    }

    private fun hasPlayableAd(root: AccessibilityNodeInfo, frame: Rect): Boolean {
        val ids = arrayOf(
            HongguoRules.AD_CONTAINER_ID,
            HongguoRules.MINIGAME_VIEW_ID,
            HongguoRules.MINIGAME_SURFACE_ID
        )
        for (id in ids) {
            val nodes = root.findAccessibilityNodeInfosByViewId(id) ?: continue
            if (nodes.any { it.isVisibleToUser && coversMost(it, frame) }) return true
        }
        return HongguoRules.isPlayableAdId(root.viewIdResourceName) && coversMost(root, frame)
    }

    private fun hasDramaChrome(root: AccessibilityNodeInfo, frame: Rect): Boolean {
        val nodes = root.findAccessibilityNodeInfosByText("选集") ?: return false
        return nodes.any { it.isVisibleToUser && inside(it, frame) }
    }

    private fun coversMost(node: AccessibilityNodeInfo, frame: Rect): Boolean {
        val bounds = Rect().also { node.getBoundsInScreen(it) }
        return !bounds.isEmpty && bounds.width() >= frame.width() * 0.8f &&
            bounds.height() >= frame.height() * 0.55f
    }

    private fun label(node: AccessibilityNodeInfo) =
        (node.text ?: node.contentDescription ?: "").toString()

    private fun inside(node: AccessibilityNodeInfo, frame: Rect): Boolean {
        val bounds = Rect().also { node.getBoundsInScreen(it) }
        return !bounds.isEmpty && frame.contains(bounds)
    }

    private fun findSkip(root: AccessibilityNodeInfo, frame: Rect): AccessibilityNodeInfo? {
        val nodes = root.findAccessibilityNodeInfosByViewId(HongguoRules.SKIP_ID) +
            root.findAccessibilityNodeInfosByText("跳过")
        for (node in nodes) {
            if (!node.isVisibleToUser || !node.isEnabled || !inside(node, frame) ||
                node.packageName?.toString() != HongguoRules.TARGET) continue
            val rect = Rect().also { node.getBoundsInScreen(it) }
            val corner = rect.centerY() < frame.top + frame.height() / 4 &&
                rect.centerX() > frame.left + frame.width() * 2 / 3
            if (!HongguoRules.isSkip(label(node), node.viewIdResourceName == HongguoRules.SKIP_ID, corner)) continue
            val target = if (node.isClickable) node else node.parent ?: continue
            val box = Rect().also { target.getBoundsInScreen(it) }
            if (target.isClickable && target.isEnabled && target.isVisibleToUser &&
                target.packageName?.toString() == HongguoRules.TARGET && frame.contains(box) &&
                box.width() < frame.width() / 2 && box.height() < frame.height() / 6) return target
        }
        return null
    }

    override fun onInterrupt() {
        handler.removeCallbacksAndMessages(null)
        pendingConfirm = false
        scheduled = false
    }

    override fun onDestroy() {
        onInterrupt()
        super.onDestroy()
    }
}
