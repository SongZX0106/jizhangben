@file:Suppress("DEPRECATION")
package uts.sdk.modules.shijiMedical

import android.app.Activity
import android.graphics.*
import android.graphics.drawable.GradientDrawable
import android.hardware.Camera
import android.text.TextUtils
import android.view.Gravity
import android.view.TextureView
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.abs

// 预览和辅助框是两个独立的 View，相机输出的 JPEG 不经过画布或二次编码。
class DocumentCamera(private val owner: Activity, label: String, private val complete: (JSONObject) -> Unit) :
    TextureView.SurfaceTextureListener {
    private val density = owner.resources.displayMetrics.density
    private fun dp(value: Int) = (value * density).toInt()
    val root = LinearLayout(owner).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.BLACK) }
    private val stage = FrameLayout(owner)
    private val preview = TextureView(owner)
    private val files = mutableListOf<File>()
    private val status = TextView(owner)
    private var camera: Camera? = null
    private var busy = false
    private var writing = false
    private var mode = CameraMode.forLabel(label)
    private var previewAspect = 0f
    private val controls = CameraControls(owner, mode, ::selectMode, ::undo, ::shoot, ::done)
    private val guide = object : View(owner) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val corners = Path()
        override fun onDraw(canvas: Canvas) {
            val (x, y, w, h) = guideFrame(mode, width, height, dp(52), dp(16)) ?: return
            paint.color = 0x68040e0e
            paint.style = Paint.Style.FILL
            canvas.drawRect(0f, 0f, width.toFloat(), y, paint)
            canvas.drawRect(0f, y + h, width.toFloat(), height.toFloat(), paint)
            canvas.drawRect(0f, y, x, y + h, paint)
            canvas.drawRect(x + w, y, width.toFloat(), y + h, paint)
            paint.style = Paint.Style.STROKE
            paint.color = 0x99ffffff.toInt()
            paint.strokeWidth = density
            val radius = 6 * density
            canvas.drawRoundRect(x, y, x + w, y + h, radius, radius, paint)
            val length = minOf(22 * density, w / 4, h / 4)
            corners.rewind()
            for (i in 0..3) {
                val dx = if (i % 2 == 0) 1 else -1
                val dy = if (i < 2) 1 else -1
                val cx = if (dx == 1) x else x + w
                val cy = if (dy == 1) y else y + h
                corners.moveTo(cx + dx * length, cy)
                corners.lineTo(cx + dx * radius, cy)
                corners.quadTo(cx, cy, cx, cy + dy * radius)
                corners.lineTo(cx, cy + dy * length)
            }
            paint.strokeWidth = 3 * density
            paint.strokeCap = Paint.Cap.ROUND
            paint.color = cameraMint
            canvas.drawPath(corners, paint)
        }
    }

    init {
        root.addView(stage, LinearLayout.LayoutParams(-1, 0, 1f))
        stage.addView(preview)
        stage.addView(guide)
        val header = LinearLayout(owner).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), 0, dp(16), dp(8))
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0xa6000000.toInt(), Color.TRANSPARENT))
        }
        header.addView(TextView(owner).apply {
            text = if (label == "医疗发票") "发票" else label.ifBlank { "拍摄材料" }
            textSize = 16f
            setTextColor(Color.WHITE)
            setSingleLine()
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, 0, dp(10), 0)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        status.apply {
            gravity = Gravity.CENTER
            textSize = 13f
            setTextColor(cameraMint)
            setPadding(dp(12), 0, dp(12), 0)
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(0xb3101717.toInt())
            }
        }
        header.addView(status, -2, dp(28))
        stage.addView(header, -1, dp(56))
        root.addView(controls, -1, -2)
        update()
        preview.surfaceTextureListener = this
        stage.setOnClickListener {
            if (!busy) runCatching { camera?.autoFocus { _, c -> runCatching { c.cancelAutoFocus() } } }
        }
    }

    private fun selectMode(selected: CameraMode) {
        mode = selected
        guide.invalidate()
    }

    private fun undo() {
        if (files.isEmpty()) return
        files.removeAt(files.lastIndex).delete()
        update()
    }

    private fun update() {
        status.text = if (busy) "正在保存…" else "已拍 ${files.size} 张"
        controls.update(busy, files.isNotEmpty())
    }

    private fun fitPreview() {
        val w = preview.width
        val h = preview.height
        if (w <= 0 || h <= 0 || previewAspect <= 0f) return
        val (sx, sy) = previewScale(w, h, previewAspect)
        preview.setTransform(Matrix().apply { setScale(sx, sy, w / 2f, h / 2f) })
    }

    fun resume() {
        if (!preview.isAvailable || camera != null) return
        try {
            val info = Camera.CameraInfo()
            val id = (0 until Camera.getNumberOfCameras()).first {
                Camera.getCameraInfo(it, info)
                info.facing == Camera.CameraInfo.CAMERA_FACING_BACK
            }
            val c = Camera.open(id)
            camera = c
            val params = c.parameters
            val picture = params.supportedPictureSizes.maxByOrNull { it.width.toLong() * it.height }!!
            val aspect = picture.width.toDouble() / picture.height
            val size = params.supportedPreviewSizes.minByOrNull {
                abs(it.width.toDouble() / it.height - aspect) * 10000 + abs(it.width - 1440) / 1440.0
            }!!
            params.setPictureSize(picture.width, picture.height)
            params.setPreviewSize(size.width, size.height)
            params.jpegQuality = 100
            if (params.supportedFocusModes?.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE) == true)
                params.focusMode = Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE
            params.setRotation(info.orientation)
            c.parameters = params
            c.setDisplayOrientation(info.orientation)
            previewAspect = if (info.orientation % 180 == 0) size.width.toFloat() / size.height
                else size.height.toFloat() / size.width
            fitPreview()
            c.setPreviewTexture(preview.surfaceTexture)
            c.startPreview()
        } catch (_: Exception) {
            pause()
            if (files.isEmpty()) complete(Medical.error("相机无法启动，请关闭其他相机应用或从相册导入"))
            else done()
        }
    }

    private fun shoot() {
        val c = camera ?: return
        busy = true
        update()
        try {
            c.takePicture(null, null, Camera.PictureCallback { bytes, source ->
                if (source !== camera) return@PictureCallback
                writing = true
                val file = Medical.newFile(owner, "jpg")
                Medical.work("照片保存失败", {
                    require(bytes != null && bytes.isNotEmpty())
                    file.writeBytes(bytes)
                    JSONObject()
                }) {
                    if (it.has("error")) {
                        file.delete()
                        Toast.makeText(owner, "保存失败，请重拍", Toast.LENGTH_SHORT).show()
                    } else files.add(file)
                    writing = false
                    busy = false
                    update()
                    if (source === camera) runCatching { source.startPreview() }.onFailure { pause(); resume() }
                }
            })
        } catch (_: Exception) { busy = false; update(); pause(); resume() }
    }

    fun done() {
        if (busy) return
        val array = JSONArray()
        files.forEach { array.put(Medical.describe(it)) }
        complete(JSONObject().put("files", array))
    }

    fun pause() {
        camera?.release()
        camera = null
        // 切到后台可能使驱动丢弃尚未返回的快门回调。
        if (busy && !writing) { busy = false; update() }
    }
    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, w: Int, h: Int) = resume()
    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean { pause(); return true }
    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, w: Int, h: Int) = fitPreview()
    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {}
}
