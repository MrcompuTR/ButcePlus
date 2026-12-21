package com.my.butceyonetimi

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UpdateCheckWorker(private val context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    private fun getVersionPatch(versionStr: String): Int {
        val clean = versionStr.replace("v", "").trim()
        val parts = clean.split(".")
        return if (parts.size >= 3) {
            parts[2].toIntOrNull() ?: 0
        } else {
            clean.replace(Regex("[^0-9]"), "").toIntOrNull() ?: 0
        }
    }

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        try {
            val url = java.net.URL("https://api.github.com/repos/MrcompuTR/ButcePlus/tags")
            val connection = url.openConnection() as java.net.HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github.v3+json")

            if (connection.responseCode == 200) {
                val jsonStr = connection.inputStream.bufferedReader().use { it.readText() }
                val nameTag = "\"name\":\""
                val startIndex = jsonStr.indexOf(nameTag)
                if (startIndex != -1) {
                    val endIndex = jsonStr.indexOf("\"", startIndex + nameTag.length)
                    if (endIndex != -1) {
                        val latestTag = jsonStr.substring(startIndex + nameTag.length, endIndex)
                        val latestPatch = getVersionPatch(latestTag)

                        val (currentVersionName, currentCode) = try {
                            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                            val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pInfo.longVersionCode else pInfo.versionCode.toLong()
                            Pair(pInfo.versionName ?: "1.0.0", code)
                        } catch (e: Exception) { Pair("1.0.0", 0L) }

                        val currentPatch = getVersionPatch(currentVersionName).coerceAtLeast(currentCode.toInt())

                        if (latestPatch > currentPatch) {
                            showUpdateNotification(latestTag)
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        Result.success()
    }

    private fun showUpdateNotification(latestTag: String) {
        val channelId = "app_updates_channel"
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Uygulama Güncellemeleri",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Bütçe Plus yeni sürüm bildirimleri"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("SHOW_UPDATE_DIALOG", true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            1001,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.uygulama_logosu)
            .setContentTitle("🚀 Yeni Güncelleme Yayında ($latestTag)")
            .setContentText("Bütçe Plus uygulamasının yeni sürümü hazır. Dokunarak hemen güncelleyin.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("Bütçe Plus uygulamasının $latestTag sürümü yayınlandı. Dokunarak hemen güncelleyin."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(1001, notification)
    }
}
