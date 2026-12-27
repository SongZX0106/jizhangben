@file:Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
package uts.sdk.modules.shijiMedical

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class MaterialActivity : Activity() {
    private var camera: DocumentCamera? = null
    private var busy = false
    private var ended = false
    private lateinit var args: JSONObject

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (android.os.Build.VERSION.SDK_INT >= 35) {
            window.decorView.setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }
        if (!Medical.active()) { finish(); return }
        args = Medical.request
        try {
            when (args.getString("op")) {
                "camera" -> if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                    showCamera()
                } else requestPermissions(arrayOf(Manifest.permission.CAMERA), 1)
                "preview" -> preview()
                "pick" -> {
                    val pdf = args.optBoolean("pdf")
                    val intent = Intent(if (pdf) Intent.ACTION_OPEN_DOCUMENT else Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = if (pdf) "application/pdf" else "image/*"
                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                    startActivityForResult(intent, 2)
                }
                "save" -> startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/zip"
                    putExtra(Intent.EXTRA_TITLE, args.getString("title"))
                }, 2)
            }
        } catch (_: Exception) { complete(Medical.error("无法打开系统文件或相机界面")) }
    }

    private fun showCamera() {
        camera = DocumentCamera(this, args.optString("label")) { complete(it) }
        setContentView(camera!!.root)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, results)
        if (results.firstOrNull() == PackageManager.PERMISSION_GRANTED) showCamera()
        else complete(Medical.error("请在应用设置中允许相机权限，或从相册选择"))
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) { complete(); return }
        busy = true
        val output = args.optString("op") == "save"
        setContentView(android.widget.TextView(this).apply {
            gravity = Gravity.CENTER
            text = if (output) "正在打包原件…" else "正在保存原件…"
        })
        Medical.work(if (output) "保存失败，请检查原件和剩余空间" else "导入失败，请选择有效的图片或 PDF", {
            if (output) {
                val uri = requireNotNull(data.data)
                requireNotNull(contentResolver.openOutputStream(uri, "w")).buffered().use {
                    Medical.archive(this, args, it)
                }
                JSONObject().put("saved", true)
            } else {
                val items = linkedSetOf<Uri>()
                data.data?.let { items.add(it) }
                data.clipData?.let { clips ->
                    for (i in 0 until clips.itemCount) items.add(clips.getItemAt(i).uri)
                }
                check(items.isNotEmpty())
                importFiles(items)
            }
        }, ::complete)
    }

    private fun importFiles(items: Set<Uri>): JSONObject {
        val files = mutableListOf<File>()
        try {
            val list = JSONArray()
            for (uri in items) {
                require(uri.scheme == "content")
                val pdf = args.optBoolean("pdf")
                val ext = if (pdf) "pdf" else when (contentResolver.getType(uri)) {
                    "image/png" -> "png"
                    "image/gif" -> "gif"
                    "image/webp" -> "webp"
                    "image/heic" -> "heic"
                    "image/heif" -> "heif"
                    "image/avif" -> "avif"
                    "image/bmp" -> "bmp"
                    else -> "jpg"
                }
                val file = Medical.newFile(this, ext)
                files.add(file)
                requireNotNull(contentResolver.openInputStream(uri)).use { source ->
                    file.outputStream().use { source.copyTo(it) }
                }
                if (pdf) {
                    val header = ByteArray(1024)
                    file.inputStream().use { it.read(header) }
                    require(String(header, Charsets.US_ASCII).contains("%PDF-"))
                } else {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.path, opts)
                    require(opts.outWidth > 0)
                }
                list.put(Medical.describe(file))
            }
            return JSONObject().put("files", list)
        } catch (e: Exception) {
            files.forEach { it.delete() }
            throw e
        }
    }

    private fun preview() {
        val image = ImageView(this)
        val file = Medical.material(this, args.getString("name"))
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val bar = LinearLayout(this).apply { gravity = Gravity.CENTER }
        panel.addView(image, LinearLayout.LayoutParams(-1, 0, 1f))
        panel.addView(bar)
        setContentView(panel)
        var page = 0
        var count = 1
        val close = Button(this)
        fun load(index: Int) {
            if (busy || index !in 0 until count) return
            busy = true
            var bitmap: Bitmap? = null
            Medical.work("PDF 受保护或无法预览", {
                val pair = Medical.render(file, index, false)
                bitmap = pair.first
                JSONObject().put("count", pair.second)
            }) {
                busy = false
                if (it.has("error")) complete(it)
                else {
                    page = index
                    count = it.getInt("count")
                    close.text = "关闭  " + (page + 1) + "/" + count
                    image.setImageBitmap(bitmap)
                }
            }
        }
        bar.addView(Button(this).apply { text = "上一页"; setOnClickListener { load(page - 1) } })
        bar.addView(close.apply { text = "读取中"; setOnClickListener { if (!busy) complete() } })
        bar.addView(Button(this).apply { text = "下一页"; setOnClickListener { load(page + 1) } })
        load(0)
    }

    private fun complete(result: JSONObject = JSONObject()) {
        if (ended) return
        ended = true
        finish()
        Medical.finish(result)
    }

    override fun onResume() { super.onResume(); camera?.resume() }
    override fun onPause() { camera?.pause(); super.onPause() }
    override fun onBackPressed() {
        if (!busy) camera?.done() ?: complete()
    }
    override fun onDestroy() {
        if (!ended && !busy && Medical.active() && ::args.isInitialized && args === Medical.request) complete()
        super.onDestroy()
    }
}
