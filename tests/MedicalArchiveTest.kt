package uts.sdk.modules.shijiMedical

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

fun main() {
    val source = kotlin.io.path.createTempFile("medical-archive-test", ".jpg").toFile()
    try {
        val bytes = ByteArray(120000) { (it % 256).toByte() }
        source.writeBytes(bytes)
        val output = ByteArrayOutputStream()
        writeArchive(output, listOf(
            ArchivePart("00_费用汇总.txt", text = "总费用 12.34 元"),
            ArchivePart("02_病历材料/病历材料_01.jpg", file = source)
        ))
        ZipInputStream(ByteArrayInputStream(output.toByteArray())).use { zip ->
            check(zip.nextEntry.name == "00_费用汇总.txt")
            check(zip.readBytes().toString(Charsets.UTF_8) == "\uFEFF总费用 12.34 元")
            check(zip.nextEntry.name == "02_病历材料/病历材料_01.jpg")
            check(zip.readBytes().contentEquals(bytes))
            check(zip.nextEntry == null)
        }
        for (bad in listOf("../越界", "/绝对路径", "a\\..\\b", "C:/越界")) {
            check(runCatching { writeArchive(ByteArrayOutputStream(), listOf(ArchivePart(bad, text = ""))) }.isFailure)
        }
        println("ZIP round trip passed")
    } finally { source.delete() }
}
