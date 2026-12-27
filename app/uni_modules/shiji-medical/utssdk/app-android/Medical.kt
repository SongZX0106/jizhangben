package uts.sdk.modules.shijiMedical

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import androidx.core.content.FileProvider
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.security.KeyStore
import java.util.UUID
import java.util.concurrent.Executors
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class ArchiveProvider : FileProvider()

object Medical {
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private const val alias = "shiji.medical.v1"
    private var callback: ((String) -> Unit)? = null
    var request = JSONObject()
        private set

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = ks.getKey(alias, null)
        if (existing is SecretKey) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return generator.generateKey()
    }

    // 原子替换加密后的文字档案。读取失败不返回空档案，以免下一次保存覆盖数据。
    @Synchronized
    fun store(context: Context, data: String): String {
        if (Build.VERSION.SDK_INT < 23) return ""
        return try {
            val file = AtomicFile(File(context.noBackupFilesDir, "medical-v1.bin"))
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            if (data.isEmpty()) {
                clearOldShares(context)
                val bytes = try { file.readFully() } catch (_: java.io.FileNotFoundException) { return "{}" }
                cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
                String(cipher.doFinal(bytes, 12, bytes.size - 12), Charsets.UTF_8)
            } else {
                cipher.init(Cipher.ENCRYPT_MODE, key())
                val bytes = cipher.iv + cipher.doFinal(data.toByteArray())
                val out = file.startWrite()
                try {
                    out.write(bytes)
                    file.finishWrite(out)
                } catch (e: Exception) {
                    file.failWrite(out)
                    throw e
                }
                "ok"
            }
        } catch (_: Exception) { "" }
    }

    fun material(context: Context, id: String): File {
        require(Regex("[a-f0-9-]{36}\\.(jpg|png|webp|heic|heif|pdf|gif|bmp|avif)").matches(id))
        return File(File(context.noBackupFilesDir, "medical-files").apply { mkdirs() }, id)
    }

    fun newFile(context: Context, ext: String) = material(context, UUID.randomUUID().toString() + "." + ext)

    fun describe(file: File) = JSONObject().put("name", file.name).put("path", file.absolutePath)

    fun start(activity: Activity, options: String, done: (String) -> Unit) {
        main.post {
            if (callback != null) {
                done(error("请等待当前操作完成").toString())
                return@post
            }
            callback = done
            try {
                request = JSONObject(options)
                val args = request
                when (args.getString("op")) {
                    "camera", "pick", "save", "preview" ->
                        activity.startActivity(Intent(activity, MaterialActivity::class.java))
                    "pdf" -> work("无法读取 PDF，可手动填写", {
                        val file = material(activity, args.getString("name"))
                        PDFBoxResourceLoader.init(activity.applicationContext)
                        PDDocument.load(file).use { doc ->
                            val data = JSONObject().put("pages", doc.numberOfPages)
                            if (doc.numberOfPages == 1) {
                                val stripper = PDFTextStripper().apply { sortByPosition = true }
                                data.put("text", stripper.getText(doc).take(40000))
                            }
                            data
                        }
                    })
                    "image" -> work("无法读取发票图像，请手动填写", {
                        val file = material(activity, args.getString("name"))
                        val bitmap = if (file.extension == "pdf") {
                            render(file, 0, true).first
                        } else readPhoto(file)
                        try {
                            val bytes = ByteArrayOutputStream()
                            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, bytes)
                            require(bytes.size() <= 2800000)
                            JSONObject().put("base64", Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP))
                        } finally { bitmap.recycle() }
                    })
                    "delete" -> work("部分本地材料清理失败", {
                        val names = args.getJSONArray("names")
                        for (i in 0 until names.length()) {
                            val file = material(activity, names.getString(i))
                            if (file.exists()) check(file.delete())
                        }
                        JSONObject()
                    })
                    "share" -> share(activity, args)
                    else -> finish(error("未知操作"))
                }
            } catch (_: Exception) { finish(error("请检查自定义基座是否包含医疗报销插件")) }
        }
    }

    fun active() = callback != null
    fun error(message: String) = JSONObject().put("error", message)
    fun finish(result: JSONObject) {
        val done = callback
        request = JSONObject()
        callback = null
        done?.invoke(result.toString())
    }

    fun work(message: String, block: () -> JSONObject, complete: (JSONObject) -> Unit = ::finish) {
        worker.execute {
            val result = try { block() } catch (_: Exception) { error(message) }
                catch (_: OutOfMemoryError) { error("文件过大，请分批操作") }
            main.post { complete(result) }
        }
    }

    // 只对云识别的临时副本采样和旋转，归档时始终使用原始文件。
    private fun readPhoto(file: File): Bitmap {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true; inSampleSize = 1 }
        BitmapFactory.decodeFile(file.path, options)
        options.inJustDecodeBounds = false
        while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > 2600) {
            options.inSampleSize *= 2
        }
        val bitmap = requireNotNull(BitmapFactory.decodeFile(file.path, options))
        val rotation = when (runCatching {
            ExifInterface(file.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1)
        }.getOrDefault(1)) { 6 -> 90f; 3 -> 180f; 8 -> 270f; else -> return bitmap }
        val result = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height,
            Matrix().apply { postRotate(rotation) }, true)
        if (result !== bitmap) bitmap.recycle()
        return result
    }

    fun render(file: File, page: Int, single: Boolean): Pair<Bitmap, Int> {
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
            PdfRenderer(descriptor).use { renderer ->
                if (single) require(renderer.pageCount == 1)
                renderer.openPage(page).use {
                    val scale = 2200.0 / maxOf(it.width, it.height)
                    val bitmap = Bitmap.createBitmap((it.width * scale).toInt(), (it.height * scale).toInt(), Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    it.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    return bitmap to renderer.pageCount
                }
            }
        }
    }

    private fun clearOldShares(context: Context) {
        File(context.cacheDir, "medical-share").listFiles()?.forEach { dir ->
            if (System.currentTimeMillis() - dir.lastModified() > 86400000L) {
                dir.listFiles()?.forEach { it.delete() }
                dir.delete()
            }
        }
    }

    private fun share(activity: Activity, args: JSONObject) {
        val directory = File(activity.cacheDir, "medical-share/" + UUID.randomUUID())
        val name = args.getString("title")
        require(File(name).name == name && name.endsWith(".zip"))
        val file = File(directory, name)
        work("打包失败，请检查材料和可用空间", {
            check(directory.mkdirs())
            file.outputStream().buffered().use { archive(activity, args, it) }
            JSONObject()
        }) { result ->
            if (result.has("error")) {
                file.delete()
                finish(result)
            } else try {
                val uri = FileProvider.getUriForFile(activity, activity.packageName + ".shiji.medical", file)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "application/zip"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    clipData = android.content.ClipData.newRawUri("ZIP", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                activity.startActivity(Intent.createChooser(send, "分享报销材料"))
                finish(JSONObject())
            } catch (_: Exception) { finish(error("未能调起分享，请尝试保存到手机")) }
        }
    }

    fun archive(context: Context, args: JSONObject, stream: OutputStream) {
        val entries = args.getJSONArray("entries")
        val parts = (0 until entries.length()).map { i ->
            val item = entries.getJSONObject(i)
            val path = item.getString("path")
            if (item.has("name")) ArchivePart(path, file = material(context, item.getString("name")))
            else ArchivePart(path, text = item.getString("text"))
        }
        writeArchive(stream, parts)
    }
}

