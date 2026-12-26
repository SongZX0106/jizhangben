package uts.sdk.modules.shijiHongguo

internal object HongguoRules {
    const val TARGET = "com.phoenix.read"
    const val SKIP_ID = "com.byted.pangle:id/tt_splash_skip_btn"
    const val AD_CONTAINER_ID = "com.phoenix.read.appbrand:id/microapp_video_ad_container"
    const val MINIGAME_VIEW_ID = "com.phoenix.read.appbrand:id/microapp_m_minigame_view"
    const val MINIGAME_SURFACE_ID = "com.phoenix.read.appbrand:id/mgl_heilium_surface_view"
    private val skip = Regex("""(?:跳过(?:广告)?(?:[|丨·]?\d{1,2}[sS秒]?)?|\d{1,2}[sS秒]?[|丨·]?跳过)""")
    private val continuePrompt = Regex(
        """(?:\d{1,2}秒后可)?(?:继续)?上滑继续(?:观看|看)?短剧|上滑继续观看|继续上滑(?:观看|看)?短剧"""
    )

    fun isSkip(label: String, knownId: Boolean, upperCorner: Boolean): Boolean {
        val text = label.filterNot { it.isWhitespace() }
        return (knownId && text.isEmpty()) || ((knownId || upperCorner) && skip.matches(text))
    }

    fun isContinue(label: String): Boolean {
        val text = label.filterNot { it.isWhitespace() }
        return text.length in 4..24 && continuePrompt.containsMatchIn(text)
    }

    fun isPlayableAdId(id: String?): Boolean =
        id == AD_CONTAINER_ID || id == MINIGAME_VIEW_ID || id == MINIGAME_SURFACE_ID
}

// 广告还在时允许按冷却时间再滑一次。倒计时阶段的无效上滑不应把后续提示锁死。
internal class PromptGate {
    private var lastAction = 0L
    private var absentSince: Long? = null

    fun allow(visible: Boolean, now: Long): Boolean {
        if (!visible) {
            if (absentSince == null) absentSince = now
            if (now - (absentSince ?: now) >= 1500) lastAction = 0L
            return false
        }
        absentSince = null
        return lastAction == 0L || now - lastAction >= 1100
    }

    fun markHandled(now: Long) { lastAction = now }
}
