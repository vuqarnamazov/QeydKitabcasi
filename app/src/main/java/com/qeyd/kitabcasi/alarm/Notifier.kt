package com.qeyd.kitabcasi.alarm

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.qeyd.kitabcasi.MainActivity
import com.qeyd.kitabcasi.R
import com.qeyd.kitabcasi.app
import com.qeyd.kitabcasi.data.Reminder
import com.qeyd.kitabcasi.data.localized
import com.qeyd.kitabcasi.domain.formatAmount

/** Bildirişlərin görünüşü və kanalları. */
class Notifier(private val context: Context) {
    private val manager = NotificationManagerCompat.from(context)
    private val text get() = context.localized()

    fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val res = text
        val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val attrs = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
        val nm = context.getSystemService(NotificationManager::class.java)
        nm.deleteNotificationChannel("qeyd_channel") // 1.x kanalı
        nm.createNotificationChannels(
            listOf(
                // Səsi AlarmService çalır, ona görə bu kanal səssizdir
                NotificationChannel(RINGING, res.getString(R.string.channel_ringing), NotificationManager.IMPORTANCE_HIGH)
                    .apply { setSound(null, null); enableVibration(false) },
                NotificationChannel(PLAIN, res.getString(R.string.channel_plain), NotificationManager.IMPORTANCE_HIGH)
                    .apply { setSound(alarmSound, attrs); enableVibration(true) },
                NotificationChannel(BUDGET, res.getString(R.string.channel_budget), NotificationManager.IMPORTANCE_DEFAULT),
            ),
        )
    }

    /** Səs çalınarkən görünən bildiriş: "Dayandır" və "10 dəqiqə sonra" düymələri ilə. */
    fun ringing(id: Int, title: String, note: String): Notification = base(RINGING, title, note)
        .setOngoing(true)
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .addAction(0, text.getString(R.string.stop), AlarmService.actionIntent(context, AlarmService.ACTION_STOP, id))
        .addAction(0, text.getString(R.string.snooze), AlarmService.actionIntent(context, AlarmService.ACTION_SNOOZE, id))
        .build()

    /** Səs bitəndən sonra qalan sakit bildiriş. */
    fun showQuiet(id: Int, title: String, note: String) =
        show(id, base(RINGING, title, note).setSilent(true).build())

    fun showReminder(item: Reminder) = show(item.id, base(PLAIN, titleOf(item), item.note).build())

    fun showMissed(item: Reminder) =
        show(item.id, base(PLAIN, titleOf(item), text.getString(R.string.missed)).build())

    fun showBudget(spent: Long, budget: Long, exceeded: Boolean) {
        val res = text
        val locale = res.resources.configuration.locales[0]
        val currency = context.app.settings.flow.value.currency
        val title = res.getString(if (exceeded) R.string.budget_exceeded else R.string.budget_near)
        val body = "${formatAmount(spent, locale)} / ${formatAmount(budget, locale)} $currency"
        show(BUDGET_ID, base(BUDGET, title, body).build())
    }

    fun titleOf(item: Reminder) = item.title.ifBlank { text.getString(R.string.reminder) }

    private fun base(channel: String, title: String, body: String) =
        NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF3949AB.toInt())
            .setContentTitle(title)
            .setContentText(body.ifBlank { text.getString(R.string.time_is_up) })
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
            // Hər növ ayrıca qalsın: birləşəndə "Dayandır" düyməsi gizlənirdi
            .setGroup(channel)
            .setContentIntent(
                PendingIntent.getActivity(
                    context, 0, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ),
            )

    @SuppressLint("MissingPermission") // İcazə yoxdursa bildiriş sadəcə göstərilmir
    private fun show(id: Int, notification: Notification) {
        if (manager.areNotificationsEnabled()) manager.notify(id, notification)
    }

    private companion object {
        const val RINGING = "reminders_ringing"
        const val PLAIN = "reminders_plain"
        const val BUDGET = "budget"
        const val BUDGET_ID = -100
    }
}
