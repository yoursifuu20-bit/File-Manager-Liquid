package com.zarchive.ios.installer

import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import net.lingala.zip4j.ZipFile
import java.io.File

class InstallApkActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = intent.getStringExtra("path") ?: intent.data?.path
        val file = path?.let { File(it) }
        if (file == null || !file.exists()) {
            Toast.makeText(this, "Package not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        if (file.extension.lowercase() in setOf("apks", "xapk", "apkm")) {
            AlertDialog.Builder(this)
                .setTitle("Install Split APK")
                .setMessage("Install bundle ${file.name} via PackageInstaller?")
                .setPositiveButton("Install") { _, _ -> installSplitBundle(file) }
                .setNegativeButton("Cancel") { _, _ -> finish() }
                .show()
        } else {
            val uri: Uri = FileProvider.getUriForFile(this, "$packageName.provider", file)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(intent)
            finish()
        }
    }

    private fun installSplitBundle(bundle: File) {
        val tempDir = File(cacheDir, "split_apk_${System.currentTimeMillis()}").apply { mkdirs() }
        runCatching {
            ZipFile(bundle).extractAll(tempDir.absolutePath)
            val apkFiles = tempDir.walkTopDown().filter { it.isFile && it.extension.equals("apk", true) }.toList()
            if (apkFiles.isEmpty()) error("No APK splits found inside bundle")

            val installer = packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            val sessionId = installer.createSession(params)
            installer.openSession(sessionId).use { session ->
                apkFiles.forEach { apk ->
                    session.openWrite(apk.name, 0, apk.length()).use { out ->
                        apk.inputStream().use { it.copyTo(out) }
                        session.fsync(out)
                    }
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val pi = PendingIntent.getBroadcast(this, sessionId, Intent("com.zarchive.ios.INSTALL_RESULT"), flags)
                session.commit(pi.intentSender)
            }
            Toast.makeText(this, "Split APK installation started", Toast.LENGTH_LONG).show()
        }.onFailure {
            Toast.makeText(this, "Install failed: ${it.message}", Toast.LENGTH_LONG).show()
        }.also {
            tempDir.deleteRecursively()
            finish()
        }
    }
}
