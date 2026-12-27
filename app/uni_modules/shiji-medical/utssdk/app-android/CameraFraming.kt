package uts.sdk.modules.shijiMedical

// 比例均为竖屏预览中的宽 / 高。长票据按连续打印的医院费用清单取景。
internal enum class CameraMode(val title: String, val ratio: Float) {
    A4("A4", .707f),
    RECEIPT("长票据", 3f / 7f),
    CARD("卡片", 1.586f),
    FREE("自由", 0f);

    companion object {
        fun forLabel(label: String) = when (label) {
            "医疗发票", "发票", "票据", "费用清单", "长票据" -> RECEIPT
            "身份证明" -> CARD
            else -> A4
        }
    }
}

internal data class CameraFrame(val x: Float, val y: Float, val width: Float, val height: Float)

// TextureView 默认把画面拉伸到视图大小，只放大被压缩的轴，居中铺满预览区。
internal fun previewScale(width: Int, height: Int, aspect: Float): Pair<Float, Float> {
    val factor = height * aspect / width
    return maxOf(1f, factor) to maxOf(1f, 1f / factor)
}

internal fun guideFrame(mode: CameraMode, width: Int, height: Int, header: Int, margin: Int): CameraFrame? {
    if (mode == CameraMode.FREE || width <= 2 * margin || height <= header + margin) return null
    val w = minOf((width - 2 * margin).toFloat(), (height - header - margin) * mode.ratio)
    val h = w / mode.ratio
    // 长票据尽量占满可用高度，A4 靠上，横向卡片居中。
    val bias = if (mode == CameraMode.A4) .35f else .5f
    val y = maxOf(header.toFloat(), (height - h) * bias)
    return CameraFrame((width - w) / 2, y, w, h)
}
