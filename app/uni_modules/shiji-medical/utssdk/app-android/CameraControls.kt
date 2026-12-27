package uts.sdk.modules.shijiMedical

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.RippleDrawable
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.PathShape
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.roundToInt

internal val cameraMint = Color.rgb(153, 238, 203)
private val panelColor = Color.rgb(16, 23, 23)

internal class CameraControls(
    context: Context,
    initialMode: CameraMode,
    onMode: (CameraMode) -> Unit,
    onUndo: () -> Unit,
    onShoot: () -> Unit,
    onDone: () -> Unit
) : LinearLayout(context) {
    private fun dp(value: Int) = (value * resources.displayMetrics.density).roundToInt()
    private fun pill(color: Int) = GradientDrawable().apply {
        cornerRadius = dp(28).toFloat()
        setColor(color)
    }

    private fun label(title: String, size: Float) = TextView(context).apply {
        text = title
        textSize = size
        gravity = Gravity.CENTER
        setSingleLine()
        ellipsize = TextUtils.TruncateAt.END
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    private val modes = CameraMode.values().associateWith { label(it.title, 14f) }
    private val undo: View
    private val done: View
    private val shutter = View(context)

    init {
        orientation = VERTICAL
        setBackgroundColor(panelColor)
        setPadding(dp(12), dp(8), dp(12), dp(6))
        val selector = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            background = pill(0x12ffffff)
        }
        addView(selector, LayoutParams(-1, dp(48)))
        for ((mode, button) in modes) {
            selector.addView(button, LayoutParams(0, -1, 1f))
            button.setOnClickListener { select(mode); onMode(mode) }
        }
        select(initialMode)

        val actions = LinearLayout(context).apply { gravity = Gravity.CENTER }
        addView(actions, LayoutParams(-1, dp(94)))
        val arrow = Path().apply {
            moveTo(9f, 4f); lineTo(3f, 10f); lineTo(9f, 16f)
            moveTo(3f, 10f); lineTo(14f, 10f); quadTo(21f, 10f, 21f, 17f); lineTo(21f, 19f)
        }
        val check = Path().apply { moveTo(4f, 12f); lineTo(10f, 18f); lineTo(21f, 6f) }
        fun action(title: String, icon: Path, ink: Int, fill: Int, click: () -> Unit): View {
            val button = label(title, 14f)
            button.setTextColor(ink)
            val mark = ShapeDrawable(PathShape(icon, 24f, 24f)).apply {
                paint.apply {
                    color = ink
                    style = Paint.Style.STROKE
                    strokeWidth = 2.2f
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    isAntiAlias = true
                }
                setBounds(0, 0, dp(18), dp(18))
            }
            button.compoundDrawablePadding = dp(5)
            // 图标和文字作为一个整体居中。
            val group = LinearLayout(context).apply {
                gravity = Gravity.CENTER
                background = RippleDrawable(ColorStateList.valueOf(0x33ffffff), pill(fill), null)
                contentDescription = title
                setOnClickListener { click() }
            }
            button.setCompoundDrawables(mark, null, null, null)
            button.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            group.addView(button, LayoutParams(-2, -1))
            actions.addView(group, LayoutParams(0, dp(48), 1f))
            return group
        }
        undo = action("撤销", arrow, Color.WHITE, 0x18ffffff, onUndo)
        undo.contentDescription = "撤销上一张"
        shutter.contentDescription = "拍摄"
        val rim = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setStroke(dp(2), Color.WHITE)
        }
        val disc = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
        shutter.background = LayerDrawable(arrayOf(rim, disc)).apply {
            val gap = dp(6)
            setLayerInset(1, gap, gap, gap, gap)
        }
        shutter.setOnClickListener { onShoot() }
        actions.addView(shutter, LayoutParams(dp(76), dp(76)).apply {
            setMargins(dp(20), 0, dp(20), 0)
        })
        done = action("完成", check, panelColor, cameraMint, onDone)
    }

    private fun select(mode: CameraMode) {
        for ((item, button) in modes) {
            val active = item == mode
            button.isSelected = active
            button.setTextColor(if (active) cameraMint else 0xffccd4d1.toInt())
            button.background = if (active) pill(0x2499eecb).apply {
                setStroke(dp(1), 0x5599eecb)
            } else null
        }
    }

    fun update(busy: Boolean, hasPhotos: Boolean) {
        modes.values.forEach { it.isEnabled = !busy }
        shutter.isEnabled = !busy
        shutter.alpha = if (busy) .55f else 1f
        val scale = if (busy) .9f else 1f
        shutter.animate().scaleX(scale).scaleY(scale).setDuration(100).start()
        fun enable(button: View, enabled: Boolean) {
            button.isEnabled = enabled
            button.alpha = if (enabled) 1f else .38f
        }
        enable(undo, !busy && hasPhotos)
        enable(done, !busy)
    }
}
