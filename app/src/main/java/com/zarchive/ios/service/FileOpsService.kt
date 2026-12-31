package com.zarchive.ios.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.zarchive.ios.R
import com.zarchive.ios.archive.ArchiveEngine
import com.zarchive.ios.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

class FileOpsService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: return START_NOT_STICKY
        if (action == ACTION_CANCEL) {
            scope.cancel()
            stopSelf()
            return START_NOT_STICKY
        }

        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "zarchive:fileops")?.apply {
            acquire(30 * 60 * 1000L)
        }
        startForeground(NOTIF_ID, buildNotification("Preparing operation…", 0))

        scope.launch {
            try {
                when (action) {
                    ACTION_COPY, ACTION_MOVE -> {
                        val srcs = intent.getStringArrayListExtra(EXTRA_PATHS)?.map { File(it) }.orEmpty()
                        val dest = File(intent.getStringExtra(EXTRA_DEST) ?: return@launch)
                        val move = action == ACTION_MOVE
                        srcs.forEachIndexed { i, src ->
                            val target = File(dest, src.name)
                            updateNotification("${if (move) "Moving" else "Copying"}: ${src.name}", ((i + 1) * 100) / srcs.size.coerceAtLeast(1))
                            copyRecursive(src, target)
                            if (move) src.deleteRecursively()
                        }
                    }
                    ACTION_COMPRESS -> {
                        val srcs = intent.getStringArrayListExtra(EXTRA_PATHS)?.map { File(it) }.orEmpty()
                        val dest = File(intent.getStringExtra(EXTRA_DEST) ?: return@launch)
                        val format = intent.getStringExtra(EXTRA_FORMAT) ?: "zip"
                        val level = intent.getIntExtra(EXTRA_LEVEL, 5)
                        val pwd = intent.getStringExtra(EXTRA_PASSWORD)
                        ArchiveEngine.compress(srcs, dest, format, level, pwd) { name, pct ->
                            updateNotification("Compressing: $name", pct)
                        }
                    }
                    ACTION_EXTRACT -> {
                        val arc = File(intent.getStringExtra(EXTRA_SOURCE) ?: return@launch)
                        val dest = File(intent.getStringExtra(EXTRA_DEST) ?: return@launch)
                        val pwd = intent.getStringExtra(EXTRA_PASSWORD)
                        ArchiveEngine.extract(arc, dest, pwd) { name, pct ->
                            updateNotification("Extracting: $name", pct)
                        }
                    }
                }
                sendBroadcast(Intent(ACTION_OP_DONE).setPackage(packageName))
            } catch (e: Exception) {
                sendBroadcast(
                    Intent(ACTION_OP_DONE)
                        .setPackage(packageName)
                        .putExtra(EXTRA_ERROR, e.message ?: "Operation failed")
                )
            } finally {
                wakeLock?.takeIf { it.isHeld }?.release()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun copyRecursive(src: File, dst: File) {
        if (src.isDirectory) {
            dst.mkdirs()
            src.listFiles()?.forEach { child -> copyRecursive(child, File(dst, child.name)) }
        } else {
            dst.parentFile?.mkdirs()
            src.copyTo(dst, overwrite = true)
        }
    }

    private fun buildNotification(text: String, progress: Int): Notification {
        val openPi = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val cancelPi = PendingIntent.getService(
            this, 1, Intent(this, FileOpsService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_archive)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(text)
            .setProgress(100, progress, progress == 0)
            .setOngoing(true)
            .setContentIntent(openPi)
            .addAction(0, "Cancel", cancelPi)
            .build()
    }

    private fun updateNotification(text: String, progress: Int) {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        nm.notify(NOTIF_ID, buildNotification(text, progress))
    }

    override fun onDestroy() {
        scope.cancel()
        wakeLock?.takeIf { it.isHeld }?.release()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "zarchive_file_ops"
        const val NOTIF_ID = 4001
        const val ACTION_COPY = "com.zarchive.ios.ACTION_COPY"
        const val ACTION_MOVE = "com.zarchive.ios.ACTION_MOVE"
        const val ACTION_COMPRESS = "com.zarchive.ios.ACTION_COMPRESS"
        const val ACTION_EXTRACT = "com.zarchive.ios.ACTION_EXTRACT"
        const val ACTION_CANCEL = "com.zarchive.ios.ACTION_CANCEL"
        const val ACTION_OP_DONE = "com.zarchive.ios.ACTION_OP_DONE"
        const val EXTRA_PATHS = "paths"
        const val EXTRA_SOURCE = "source"
        const val EXTRA_DEST = "dest"
        const val EXTRA_FORMAT = "format"
        const val EXTRA_LEVEL = "level"
        const val EXTRA_PASSWORD = "password"
        const val EXTRA_ERROR = "error"
    }
}
