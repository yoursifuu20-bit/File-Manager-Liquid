package com.zarchive.ios.model

import java.io.File

data class FileItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val isParent: Boolean = false,
    val isArchiveEntry: Boolean = false,
    val extension: String = name.substringAfterLast('.', "").lowercase()
) {
    val file: File get() = File(path)

    val isArchive: Boolean
        get() = !isDirectory && extension in ARCHIVE_EXTENSIONS

    val isApk: Boolean
        get() = !isDirectory && extension == "apk"

    val isSplitApk: Boolean
        get() = !isDirectory && extension in SPLIT_APK_EXTENSIONS

    val isImage: Boolean
        get() = !isDirectory && extension in IMAGE_EXTENSIONS

    val isAudio: Boolean
        get() = !isDirectory && extension in AUDIO_EXTENSIONS

    val isVideo: Boolean
        get() = !isDirectory && extension in VIDEO_EXTENSIONS

    val isText: Boolean
        get() = !isDirectory && extension in TEXT_EXTENSIONS

    companion object {
        val ARCHIVE_EXTENSIONS = setOf(
            "zip", "7z", "rar", "tar", "gz", "tgz", "bz2", "tbz", "tbz2",
            "xz", "txz", "zst", "zstd", "tzst", "jar", "zipx"
        )
        val SPLIT_APK_EXTENSIONS = setOf("apks", "xapk", "apkm")
        val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic")
        val AUDIO_EXTENSIONS = setOf("mp3", "flac", "wav", "m4a", "ogg", "opus", "aac")
        val VIDEO_EXTENSIONS = setOf("mp4", "mkv", "webm", "avi", "mov", "3gp")
        val TEXT_EXTENSIONS = setOf(
            "txt", "md", "json", "xml", "html", "htm", "css", "js", "ts",
            "kt", "java", "py", "c", "cpp", "h", "hpp", "rs", "sh", "ini",
            "cfg", "conf", "prop", "properties", "gradle", "yml", "yaml", "log", "csv"
        )
    }
}
