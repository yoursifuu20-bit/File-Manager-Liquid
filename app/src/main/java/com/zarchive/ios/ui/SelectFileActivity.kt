package com.zarchive.ios.ui

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Environment
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import java.io.File

class SelectFileActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dir = Environment.getExternalStorageDirectory()
        val files = dir.listFiles()?.sortedBy { it.name.lowercase() }.orEmpty()
        AlertDialog.Builder(this)
            .setTitle("Select file")
            .setItems(files.map { it.name }.toTypedArray()) { _, idx ->
                val picked: File = files[idx]
                val uri = FileProvider.getUriForFile(this, "$packageName.provider", picked)
                setResult(Activity.RESULT_OK, Intent().setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                finish()
            }
            .setOnCancelListener { finish() }
            .show()
    }
}
