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
    private var pendingWindow: Int? = null
    private var scheduled = false
    private val check = Runnable { inspect() }
    private val confirmSwipe = Runnable {
        val window = pendingWindow
        pendingWindow = null
        if (window != null) inspect(window)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.packageName?.toString() != HongguoRules.TARGET) return
        if (!prefs.getBoolean(SPLASH, false) && !prefs.getBoolean(SWIPE, false)) return
        val now = SystemClock.elapsedRealtime()
        if (lastEvent < 0 || now - lastEvent > 15000) splashUntil = now + 10000
        lastEvent = now
        if (!scheduled) {
            scheduled = true
            handler.postDelayed(check, 120)
        }
    }

    private fun inspect(confirmWindow: Int? = null) {
        if (confirmWindow == null) scheduled = false
        val locked = (getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager).isKeyguardLocked
        if (locked || resources.configuration.orientation != Configuration.ORIENTATION_PORTRAIT) return
        val root = rootInActiveWindow ?: return
        if (root.packageName?.toString() != HongguoRules.TARGET ||
            (confirmWindow != null && root.windowId != confirmWindow)) return
        val frame = Rect().also { root.getBoundsInScreen(it) }
        if (frame.isEmpty || frame.width() >= frame.height()) return
        val now = SystemClock.elapsedRealtime()
        if (confirmWindow == null && prefs.getBoolean(SPLASH, false) && now < splashUntil) {
            val button = findSkip(root, frame)
            if (button != null && button.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                splashUntil = 0
                return
            }
        }
        if (Build.VERSION.SDK_INT < 24 || !prefs.getBoolean(SWIPE, false)) return
        val visible = root.findAccessibilityNodeInfosByText("上滑").any {
            it.isVisibleToUser && it.packageName?.toString() == HongguoRules.TARGET &&
                HongguoRules.isContinue(label(it)) && inside(it, frame)
        }
        if (!gate.allow(visible, now)) {
            handler.removeCallbacks(confirmSwipe)
            pendingWindow = null
            return
        }
        if (confirmWindow == null) {
            if (pendingWindow == null) {
                pendingWindow = root.windowId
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
            gate.markHandled()
            handler.postDelayed(check, 900)
        }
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
        pendingWindow = null
        scheduled = false
    }

    override fun onDestroy() {
        onInterrupt()
        super.onDestroy()
    }
}
