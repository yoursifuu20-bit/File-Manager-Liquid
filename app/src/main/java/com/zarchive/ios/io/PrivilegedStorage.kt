package com.zarchive.ios.io

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.io.File

object PrivilegedStorage {

    fun isShizukuAvailable(): Boolean = try {
        Shizuku.pingBinder()
    } catch (_: Throwable) {
        false
    }

    fun hasShizukuPermission(): Boolean = try {
        isShizukuAvailable() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) {
        false
    }

    fun requestShizukuPermission(requestCode: Int = 1001) {
        if (isShizukuAvailable()) {
            Shizuku.requestPermission(requestCode)
        }
    }

    fun isRootAvailable(): Boolean = try {
        val p = Runtime.getRuntime().exec(arrayOf("su", "-c", "id"))
        val code = p.waitFor()
        code == 0
    } catch (_: Throwable) {
        false
    }

    fun runRootCommand(command: String): Pair<Int, String> = try {
        val proc = Runtime.getRuntime().exec(arrayOf("su", "-c", command))
        val out = proc.inputStream.bufferedReader().readText()
        val err = proc.errorStream.bufferedReader().readText()
        val code = proc.waitFor()
        code to (out + err).trim()
    } catch (e: Throwable) {
        -1 to (e.message ?: "Root error")
    }

    fun isRestrictedAndroidDir(file: File): Boolean {
        val p = file.absolutePath
        return p.contains("/Android/data") || p.contains("/Android/obb")
    }
}
