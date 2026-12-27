package uts.sdk.modules.shijiMedical

import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

internal data class ArchivePart(val path: String, val file: File? = null, val text: String? = null)

internal fun writeArchive(stream: OutputStream, parts: List<ArchivePart>) {
    require(parts.isNotEmpty())
    for (part in parts) {
        require(part.path.split('/').none { it == ".." || it == "." || it.isEmpty() })
        require(!part.path.contains('\\') && !part.path.contains(':'))
        require(part.file?.isFile ?: (part.text != null))
    }
    ZipOutputStream(stream).use { zip ->
        // 相机照片和 PDF 通常已压缩，快速打包，原件逐字节复制。
        zip.setLevel(1)
        for (part in parts) {
            zip.putNextEntry(ZipEntry(part.path))
            if (part.file != null) part.file.inputStream().use { it.copyTo(zip) }
            else zip.write(("\uFEFF" + requireNotNull(part.text)).toByteArray())
            zip.closeEntry()
        }
    }
}
