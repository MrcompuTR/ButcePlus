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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.*

class EngagementWorker(private val context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    companion object {
        const val EXTRA_TITLE = "extra_article_title"
        const val EXTRA_CONTENT = "extra_article_content"
    }

    private data class EngagementTopic(val title: String, val message: String, val content: String)

    override suspend fun doWork(): Result = coroutineScope {
        try {
            val prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
            if (!prefs.getBoolean(Constants.KEY_ENGAGEMENT_NOTIFICATIONS_ENABLED, true)) {
                return@coroutineScope Result.success()
            }

            // Bütçe tercihli gün kontrolü (Maaş / Bütçe Başlangıç Günü)
            val settingsPrefs = context.getSharedPreferences("Settings", Context.MODE_PRIVATE)
            val preferredDay = settingsPrefs.getInt(Constants.KEY_PREFERRED_DAY, 1).coerceIn(1, 31)

            val nowCal = Calendar.getInstance()
            val today = nowCal.get(Calendar.DAY_OF_MONTH)
            val maxDayInMonth = nowCal.getActualMaximum(Calendar.DAY_OF_MONTH)

            // Bütçe dönemi sonu günü: preferredDay 1 ise ayın son günü (veya son 2 günü),
            // preferredDay > 1 ise (preferredDay - 1) günü.
            val budgetEndDay = if (preferredDay == 1) maxDayInMonth else (preferredDay - 1).coerceAtLeast(1)

            // SADECE bütçe dönemi sonunda (bütçe dönemi bitiş gününde veya ay sonunun son 2 gününde) çalışsın
            val isBudgetPeriodEnd = (today == budgetEndDay || (preferredDay == 1 && today >= maxDayInMonth - 1))
            if (!isBudgetPeriodEnd) {
                return@coroutineScope Result.success()
            }

            val db = PaymentDatabase.getDatabase(context)
            
            // 1. Son 20 günde gönderilen aylık analiz bildirimlerini kontrol et (Aynı bütçe döneminde tekrar gönderilmesini önle)
            val recentNotifications = db.notificationDao().getEducationalNotifications().value ?: emptyList()
            val twentyDaysAgo = System.currentTimeMillis() - (20L * 24 * 60 * 60 * 1000)
            val recentTitles = recentNotifications.filter { it.timestamp > twentyDaysAgo }.map { it.title }

            if (recentTitles.any { it.contains("Analizi", true) || it.contains("İlerleme", true) || it.contains("Raporu", true) }) {
                return@coroutineScope Result.success()
            }

            // 2. Geçmiş bütçe dönemi ile bu bütçe dönemini mukayese et (Aylık Gider Karşılaştırma Analizi)
            val currentStartCal = Calendar.getInstance().apply {
                val currentDay = get(Calendar.DAY_OF_MONTH)
                if (currentDay < preferredDay) {
                    add(Calendar.MONTH, -1)
                }
                val maxDays = getActualMaximum(Calendar.DAY_OF_MONTH)
                set(Calendar.DAY_OF_MONTH, preferredDay.coerceAtMost(maxDays))
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val currentStart = currentStartCal.timeInMillis

            val currentEndCal = (currentStartCal.clone() as Calendar).apply {
                add(Calendar.MONTH, 1)
            }
            val currentEnd = currentEndCal.timeInMillis

            val lastStartCal = (currentStartCal.clone() as Calendar).apply {
                add(Calendar.MONTH, -1)
            }
            val lastStart = lastStartCal.timeInMillis
            val lastEnd = currentStart

            val currentPayments = db.paymentDao().getPaymentsBetweenDatesSync(currentStart, currentEnd)
            val lastPayments = db.paymentDao().getPaymentsBetweenDatesSync(lastStart, lastEnd)

            val currentTotal = currentPayments.filter { !it.isDeleted }.sumOf { it.amount }
            val lastTotal = lastPayments.filter { !it.isDeleted }.sumOf { it.amount }

            val df = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale("tr", "TR")))

            if (lastTotal > 0.0) {
                val diff = currentTotal - lastTotal
                val percent = (kotlin.math.abs(diff) / lastTotal) * 100
                val percentStr = String.format(Locale("tr", "TR"), "%.1f", percent)
                val diffFormatted = df.format(kotlin.math.abs(diff))
                val currentFormatted = df.format(currentTotal)

                val selectedTopic = if (diff > 0) {
                    EngagementTopic(
                        "⚠️ Aylık Gider Analizi & Uyarı",
                        "Bu ayki toplam giderleriniz ($currentFormatted ₺) geçen aya göre %$percentStr arttı. Detaylar ve bütçe dengeleme önerileri için dokunun.",
                        "• Gider Artış Analizi:\nGeçen aya kıyasla toplam harcamalarınızda yaklaşık %$percentStr ($diffFormatted ₺) artış tespit edildi.\n\n• Nasıl Düzeltebilirsiniz?\n1. Sabit Giderler ve Abonelikler: Kullanmadığınız dijital abonelikleri ve otomatik ödemeleri gözden geçirin.\n2. Kategori Limiti: Bütçe Plus istatistik ekranından en çok harcama yaptığınız kategoriyi inceleyerek önümüzdeki dönem için harcama sınırı belirleyin."
                    )
                } else if (diff < 0) {
                    EngagementTopic(
                        "🎉 Harika İlerleme: Giderleriniz Düştü!",
                        "Tebrikler! Bu ayki toplam giderleriniz ($currentFormatted ₺) geçen aya göre %$percentStr azaldı. İstatistikler için dokunun.",
                        "• Harika Finansal Performans:\nGeçen aya kıyasla harcamalarınızı %$percentStr oranında düşürmeyi ve tasarruf sağlamayı başardınız.\n\n• Tavsiye:\nElde ettiğiniz bu tasarruf miktarını Bütçe Plus 'Birikim Kasası' bölümüne aktararak gelecekteki hedefleriniz için bir adım daha atabilirsiniz. Böyle devam edin!"
                    )
                } else {
                    EngagementTopic(
                        "📊 Aylık Bütçe Durum Raporu",
                        "Bu ayki toplam giderleriniz ($currentFormatted ₺) geçen ayla aynı seviyede dengeli bir seyir izliyor. İncelemek için dokunun.",
                        "• Bütçe Dengesi:\nHarcamalarınız kontrol altında ve geçen ayla benzer bir oranda ilerliyor. Bütçe Plus ile hedeflerinize sadık kalmaya devam edin."
                    )
                }

                showEngagementNotification(selectedTopic.title, selectedTopic.message, selectedTopic.content)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        Result.success()
    }

    private fun showEngagementNotification(title: String, message: String, articleContent: String) {
        val channelId = "engagement_notifications"
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val notifType = if (title.contains("Analizi", true) || title.contains("İlerleme", true) || title.contains("Raporu", true)) "MONTHLY_COMPARISON" else "ENGAGEMENT"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Bütçe Plus Asistan & İpuçları",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Yapay zeka destekli aylık bütçe analizleri ve bakım rehberleri"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_CONTENT, articleContent)
            putExtra("notification_type", notifType)
        }
        val notifId = (System.currentTimeMillis() % 100000).toInt()
        val pendingIntent = PendingIntent.getActivity(
            context, 
            notifId, 
            intent, 
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.uygulama_logosu)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(notifId, notification)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = PaymentDatabase.getDatabase(context)
                db.notificationDao().insert(
                    AppNotification(
                        title = title,
                        message = message,
                        articleContent = articleContent,
                        type = notifType,
                        timestamp = System.currentTimeMillis(),
                        isEducational = true,
                        remoteId = null
                    )
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
