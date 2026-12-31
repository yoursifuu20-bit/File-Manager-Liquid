package com.zarchive.ios.archive

import com.github.junrar.Archive as RarArchive
import com.github.luben.zstd.ZstdInputStream
import com.github.luben.zstd.ZstdOutputStream
import com.zarchive.ios.model.FileItem
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.CompressionLevel
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import org.apache.commons.compress.compressors.gzip.GzipCompressorOutputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorOutputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.nio.charset.Charset

object ArchiveEngine {

    fun listEntries(archiveFile: File, password: String? = null, charset: String = "UTF-8"): List<FileItem> {
        val name = archiveFile.name.lowercase()
        val items = mutableListOf<FileItem>()
        when {
            name.endsWith(".zip") || name.endsWith(".jar") || name.endsWith(".apk") ||
                name.endsWith(".apks") || name.endsWith(".xapk") || name.endsWith(".apkm") -> {
                val zf = ZipFile(archiveFile)
                zf.charset = Charset.forName(charset)
                if (!password.isNullOrEmpty() && zf.isEncrypted) zf.setPassword(password.toCharArray())
                zf.fileHeaders.forEach { h ->
                    items += FileItem(
                        name = h.fileName.trimEnd('/'),
                        path = h.fileName,
                        isDirectory = h.isDirectory,
                        size = h.uncompressedSize,
                        lastModified = h.lastModifiedTimeEpoch,
                        isArchiveEntry = true
                    )
                }
            }
            name.endsWith(".7z") -> {
                val builder = SevenZFile.builder().setFile(archiveFile)
                if (!password.isNullOrEmpty()) builder.setPassword(password.toCharArray())
                builder.get().use { sz ->
                    var entry = sz.nextEntry
                    while (entry != null) {
                        items += FileItem(
                            name = entry.name.trimEnd('/'),
                            path = entry.name,
                            isDirectory = entry.isDirectory,
                            size = entry.size,
                            lastModified = entry.lastModifiedDate?.time ?: 0L,
                            isArchiveEntry = true
                        )
                        entry = sz.nextEntry
                    }
                }
            }
            name.endsWith(".rar") -> {
                RarArchive(archiveFile, password).use { rar ->
                    rar.fileHeaders.forEach { h ->
                        items += FileItem(
                            name = h.fileName.trimEnd('\\', '/'),
                            path = h.fileName,
                            isDirectory = h.isDirectory,
                            size = h.fullUnpackSize,
                            lastModified = h.mTime?.time ?: 0L,
                            isArchiveEntry = true
                        )
                    }
                }
            }
            isTarFamily(name) -> {
                openTarStream(archiveFile, name).use { tis ->
                    var entry = tis.nextEntry
                    while (entry != null) {
                        items += FileItem(
                            name = entry.name.trimEnd('/'),
                            path = entry.name,
                            isDirectory = entry.isDirectory,
                            size = entry.size,
                            lastModified = entry.modTime?.time ?: 0L,
                            isArchiveEntry = true
                        )
                        entry = tis.nextEntry
                    }
                }
            }
        }
        return items
    }

    fun compress(
        sources: List<File>,
        destArchive: File,
        format: String,
        level: Int = 5,
        password: String? = null,
        splitBytes: Long = 0L,
        onProgress: (String, Int) -> Unit = { _, _ -> }
    ) {
        destArchive.parentFile?.mkdirs()
        when (format.lowercase()) {
            "zip" -> {
                val zf = if (!password.isNullOrEmpty()) {
                    ZipFile(destArchive, password.toCharArray())
                } else {
                    ZipFile(destArchive)
                }
                val params = ZipParameters().apply {
                    compressionLevel = mapZipLevel(level)
                    if (!password.isNullOrEmpty()) {
                        isEncryptFiles = true
                        encryptionMethod = EncryptionMethod.AES
                    }
                }
                sources.forEachIndexed { idx, f ->
                    onProgress(f.name, ((idx + 1) * 100) / sources.size.coerceAtLeast(1))
                    if (splitBytes > 0L) {
                        if (f.isDirectory) zf.addFolder(f, params)
                        else zf.createSplitZipFile(listOf(f), params, true, splitBytes)
                    } else {
                        if (f.isDirectory) zf.addFolder(f, params) else zf.addFile(f, params)
                    }
                }
            }
            "7z" -> {
                SevenZOutputFile(destArchive).use { sz ->
                    val all = collectFiles(sources)
                    all.forEachIndexed { idx, (base, file) ->
                        val rel = file.toRelativeString(base.parentFile ?: base)
                        onProgress(file.name, ((idx + 1) * 100) / all.size.coerceAtLeast(1))
                        val entry = sz.createArchiveEntry(file, rel)
                        sz.putArchiveEntry(entry)
                        if (file.isFile) {
                            file.inputStream().buffered().use { inp ->
                                val buf = ByteArray(64 * 1024)
                                while (true) {
                                    val n = inp.read(buf)
                                    if (n <= 0) break
                                    sz.write(buf, 0, n)
                                }
                            }
                        }
                        sz.closeArchiveEntry()
                    }
                }
            }
            "tar", "tar.gz", "tgz", "tar.bz2", "tbz2", "tar.xz", "txz", "tar.zst", "tzst" -> {
                val rawOut = BufferedOutputStream(FileOutputStream(destArchive))
                val compOut = when (format.lowercase()) {
                    "tar.gz", "tgz" -> GzipCompressorOutputStream(rawOut)
                    "tar.bz2", "tbz2" -> BZip2CompressorOutputStream(rawOut)
                    "tar.xz", "txz" -> XZCompressorOutputStream(rawOut)
                    "tar.zst", "tzst" -> ZstdOutputStream(rawOut)
                    else -> rawOut
                }
                TarArchiveOutputStream(compOut).use { tos ->
                    tos.setLongFileMode(TarArchiveOutputStream.LONGFILE_POSIX)
                    val all = collectFiles(sources)
                    all.forEachIndexed { idx, (base, file) ->
                        val rel = file.toRelativeString(base.parentFile ?: base)
                        onProgress(file.name, ((idx + 1) * 100) / all.size.coerceAtLeast(1))
                        val entry = TarArchiveEntry(file, rel)
                        tos.putArchiveEntry(entry)
                        if (file.isFile) {
                            file.inputStream().buffered().use { it.copyTo(tos) }
                        }
                        tos.closeArchiveEntry()
                    }
                    tos.finish()
                }
            }
            else -> throw IllegalArgumentException("Unsupported format: $format")
        }
    }

    fun extract(
        archiveFile: File,
        destDir: File,
        password: String? = null,
        onProgress: (String, Int) -> Unit = { _, _ -> }
    ) {
        destDir.mkdirs()
        val destCanonical = destDir.canonicalPath
        val name = archiveFile.name.lowercase()
        when {
            name.endsWith(".zip") || name.endsWith(".jar") || name.endsWith(".apk") ||
                name.endsWith(".apks") || name.endsWith(".xapk") || name.endsWith(".apkm") -> {
                val zf = ZipFile(archiveFile)
                if (!password.isNullOrEmpty() && zf.isEncrypted) zf.setPassword(password.toCharArray())
                onProgress(archiveFile.name, 50)
                zf.extractAll(destDir.absolutePath)
                onProgress(archiveFile.name, 100)
            }
            name.endsWith(".7z") -> {
                val builder = SevenZFile.builder().setFile(archiveFile)
                if (!password.isNullOrEmpty()) builder.setPassword(password.toCharArray())
                builder.get().use { sz ->
                    var entry = sz.nextEntry
                    while (entry != null) {
                        val out = safeChild(destDir, destCanonical, entry.name)
                        onProgress(entry.name, 50)
                        if (entry.isDirectory) out.mkdirs()
                        else {
                            out.parentFile?.mkdirs()
                            FileOutputStream(out).buffered().use { fos ->
                                val buf = ByteArray(64 * 1024)
                                while (true) {
                                    val n = sz.read(buf)
                                    if (n <= 0) break
                                    fos.write(buf, 0, n)
                                }
                            }
                        }
                        entry = sz.nextEntry
                    }
                }
            }
            name.endsWith(".rar") -> {
                RarArchive(archiveFile, password).use { rar ->
                    rar.fileHeaders.forEach { h ->
                        val rel = h.fileName.replace('\\', '/')
                        val out = safeChild(destDir, destCanonical, rel)
                        onProgress(rel, 50)
                        if (h.isDirectory) out.mkdirs()
                        else {
                            out.parentFile?.mkdirs()
                            FileOutputStream(out).buffered().use { fos -> rar.extractFile(h, fos) }
                        }
                    }
                }
            }
            isTarFamily(name) -> {
                openTarStream(archiveFile, name).use { tis ->
                    var entry = tis.nextEntry
                    while (entry != null) {
                        val out = safeChild(destDir, destCanonical, entry.name)
                        onProgress(entry.name, 50)
                        if (entry.isDirectory) out.mkdirs()
                        else {
                            out.parentFile?.mkdirs()
                            FileOutputStream(out).buffered().use { tis.copyTo(it) }
                        }
                        entry = tis.nextEntry
                    }
                }
            }
            name.endsWith(".gz") || name.endsWith(".bz2") || name.endsWith(".xz") ||
                name.endsWith(".zst") || name.endsWith(".zstd") -> {
                val outName = archiveFile.nameWithoutExtension
                val out = safeChild(destDir, destCanonical, outName)
                openSingleCompressor(archiveFile, name).use { inp ->
                    FileOutputStream(out).buffered().use { inp.copyTo(it) }
                }
            }
            else -> throw IllegalArgumentException("Unsupported archive: ${archiveFile.name}")
        }
    }

    fun testArchive(archiveFile: File, password: String? = null): Boolean {
        return try {
            listEntries(archiveFile, password)
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun safeChild(base: File, baseCanonical: String, entryName: String): File {
        val out = File(base, entryName)
        if (!out.canonicalPath.startsWith(baseCanonical + File.separator) &&
            out.canonicalPath != baseCanonical
        ) {
            throw SecurityException("Blocked zip-slip entry: $entryName")
        }
        return out
    }

    private fun isTarFamily(name: String): Boolean =
        name.endsWith(".tar") || name.endsWith(".tar.gz") || name.endsWith(".tgz") ||
            name.endsWith(".tar.bz2") || name.endsWith(".tbz") || name.endsWith(".tbz2") ||
            name.endsWith(".tar.xz") || name.endsWith(".txz") ||
            name.endsWith(".tar.zst") || name.endsWith(".tar.zstd") || name.endsWith(".tzst")

    private fun openTarStream(file: File, name: String): TarArchiveInputStream {
        val bis = BufferedInputStream(FileInputStream(file))
        val inner: InputStream = when {
            name.endsWith(".gz") || name.endsWith(".tgz") -> GzipCompressorInputStream(bis)
            name.endsWith(".bz2") || name.endsWith(".tbz") || name.endsWith(".tbz2") -> BZip2CompressorInputStream(bis)
            name.endsWith(".xz") || name.endsWith(".txz") -> XZCompressorInputStream(bis)
            name.endsWith(".zst") || name.endsWith(".zstd") || name.endsWith(".tzst") -> ZstdInputStream(bis)
            else -> bis
        }
        return TarArchiveInputStream(inner)
    }

    private fun openSingleCompressor(file: File, name: String): InputStream {
        val bis = BufferedInputStream(FileInputStream(file))
        return when {
            name.endsWith(".gz") -> GzipCompressorInputStream(bis)
            name.endsWith(".bz2") -> BZip2CompressorInputStream(bis)
            name.endsWith(".xz") -> XZCompressorInputStream(bis)
            else -> ZstdInputStream(bis)
        }
    }

    private fun mapZipLevel(level: Int): CompressionLevel = when {
        level <= 0 -> CompressionLevel.NO_COMPRESSION
        level <= 2 -> CompressionLevel.FASTEST
        level <= 4 -> CompressionLevel.FAST
        level <= 6 -> CompressionLevel.NORMAL
        level <= 8 -> CompressionLevel.MAXIMUM
        else -> CompressionLevel.ULTRA
    }

    private fun collectFiles(roots: List<File>): List<Pair<File, File>> {
        val out = mutableListOf<Pair<File, File>>()
        fun walk(root: File, f: File) {
            out += root to f
            if (f.isDirectory) f.listFiles()?.forEach { walk(root, it) }
        }
        roots.forEach { walk(it, it) }
        return out
    }
}
