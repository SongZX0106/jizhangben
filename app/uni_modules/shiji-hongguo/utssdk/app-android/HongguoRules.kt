package uts.sdk.modules.shijiHongguo

internal object HongguoRules {
    const val TARGET = "com.phoenix.read"
    const val SKIP_ID = "com.byted.pangle:id/tt_splash_skip_btn"
    private val skip = Regex("""(?:跳过(?:广告)?(?:[|丨·]?\d{1,2}[sS秒]?)?|\d{1,2}[sS秒]?[|丨·]?跳过)""")

    fun isSkip(label: String, knownId: Boolean, upperCorner: Boolean): Boolean {
        val text = label.filterNot { it.isWhitespace() }
        return (knownId && text.isEmpty()) || ((knownId || upperCorner) && skip.matches(text))
    }

    fun isContinue(label: String): Boolean {
        val text = label.filterNot { it.isWhitespace() }
        return text == "上滑继续观看短剧" || text == "上滑继续看短剧"
    }
}

// 只对一次连续出现的提示操作一次。短暂的界面刷新不应触发第二次滑动。
internal class PromptGate {
    private var handled = false
    private var absentSince: Long? = null

    fun allow(visible: Boolean, now: Long): Boolean {
        if (!visible && absentSince == null) absentSince = now
        if (now - (absentSince ?: now) >= 1500) handled = false
        if (visible) absentSince = null
        return visible && !handled
    }

    fun markHandled() { handled = true }
}
