package uts.sdk.modules.shijiMedical

import kotlin.math.abs

fun main() {
    for (label in listOf("医疗发票", "发票", "费用清单", "票据")) {
        check(CameraMode.forLabel(label) == CameraMode.RECEIPT)
    }
    check(CameraMode.forLabel("身份证明") == CameraMode.CARD)
    check(CameraMode.forLabel("门诊材料") == CameraMode.A4)
    check(CameraMode.forLabel("病历信息") == CameraMode.A4)

    // 预览区的尺寸（已扣除系统栏和底部操作区），含短屏、长屏、平板。
    for ((width, height) in listOf(320 to 340, 360 to 554, 393 to 660, 412 to 760, 800 to 820)) {
        for (aspect in listOf(.75f, 9f / 16, 4f / 3)) {
            val (sx, sy) = previewScale(width, height, aspect)
            check(minOf(sx, sy) == 1f)
            check(abs(width * sx / (height * sy) - aspect) < .0001f)
        }
        for (mode in CameraMode.values()) {
            val frame = guideFrame(mode, width, height, 52, 16)
            if (mode == CameraMode.FREE) {
                check(frame == null)
                continue
            }
            val (x, y, w, h) = checkNotNull(frame)
            check(x >= 15.99f && y >= 52f)
            check(abs(2 * x + w - width) < .01f && y + h <= height - 15.99f)
            check(abs(w / h - mode.ratio) < .001f)
            if (mode == CameraMode.RECEIPT) {
                check(w / h in 0.40f..0.45f)
                check(abs(h - (height - 68)) < .01f)
            }
        }
    }
    println("Camera framing passed")
}
