package com.zarchive.ios.ui

import android.content.Intent
import android.os.Bundle
import android.os.Environment
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.zarchive.ios.service.FileOpsService
import java.io.File

class ExtractActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val path = intent.getStringExtra("path") ?: intent.data?.path
        val file = path?.let { File(it) }
        if (file == null || !file.exists()) {
            Toast.makeText(this, "Archive not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        val dest = File(file.parentFile ?: Environment.getExternalStorageDirectory(), file.nameWithoutExtension)
        AlertDialog.Builder(this)
            .setTitle("Extract ${file.name}?")
            .setMessage("Destination: ${dest.absolutePath}")
            .setPositiveButton("Extract") { _, _ ->
                ContextCompat.startForegroundService(
                    this,
                    Intent(this, FileOpsService::class.java)
                        .setAction(FileOpsService.ACTION_EXTRACT)
                        .putExtra(FileOpsService.EXTRA_SOURCE, file.absolutePath)
                        .putExtra(FileOpsService.EXTRA_DEST, dest.absolutePath)
                )
                finish()
            }
            .setNegativeButton("Cancel") { _, _ -> finish() }
            .show()
    }
}
