package com.shortsgrabbermobile

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class DownloadForegroundService : Service() {
    companion object {
        private const val CHANNEL_ID = "shorts_downloads"
        private const val NOTIF_ID = 4242

        private fun manager(ctx: Context) =
            ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        private fun ensureChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID, "Shorts downloads", NotificationManager.IMPORTANCE_LOW
                )
                manager(ctx).createNotificationChannel(channel)
            }
        }

        fun updateProgress(ctx: Context, title: String, progress: Float, etaSeconds: Long) {
            ensureChannel(ctx)
            val notif = NotificationCompat.Builder(ctx, CHANNEL_ID)
                .setContentTitle("Downloading: $title")
                .setContentText("$progress% · ETA ${etaSeconds}s")
                .setSmallIcon(android.R.drawable.stat_sys_download)
                .setProgress(100, progress.toInt(), false)
                .setOngoing(true)
                .build()
            manager(ctx).notify(NOTIF_ID, notif)
        }

        fun finish(ctx: Context) {
            manager(ctx).cancel(NOTIF_ID)
            ctx.stopService(Intent(ctx, DownloadForegroundService::class.java))
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel(this)
        val title = intent?.getStringExtra("title") ?: "Shorts"
        val notif = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Downloading: $title")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setProgress(100, 0, true)
            .setOngoing(true)
            .build()
        startForeground(NOTIF_ID, notif)
        return START_NOT_STICKY
    }
}
