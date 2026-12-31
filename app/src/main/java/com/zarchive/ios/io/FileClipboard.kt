package com.zarchive.ios.io

import java.io.File

object FileClipboard {
    enum class Mode { COPY, CUT }

    var mode: Mode? = null
        private set
    val items: MutableList<File> = mutableListOf()

    fun set(files: List<File>, opMode: Mode) {
        items.clear()
        items.addAll(files)
        mode = opMode
    }

    fun clear() {
        items.clear()
        mode = null
    }

    val hasItems: Boolean get() = items.isNotEmpty() && mode != null
}
