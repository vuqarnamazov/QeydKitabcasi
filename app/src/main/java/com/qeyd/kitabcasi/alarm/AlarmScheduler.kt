package com.qeyd.kitabcasi.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.qeyd.kitabcasi.data.Reminder

/** Android-in AlarmManager xidməti ilə işləyən hissə. */
class AlarmScheduler(private val context: Context) {
    private val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /** Android 12-də istifadəçi dəqiq xəbərdarlıq icazəsini bağlaya bilər. */
    fun canScheduleExact(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()

    fun schedule(item: Reminder) = set(item.time, reminderIntent(item.id, snoozed = false))

    fun snooze(id: Int, delayMs: Long) =
        set(System.currentTimeMillis() + delayMs, reminderIntent(id, snoozed = true))

    fun cancel(id: Int) {
        manager.cancel(reminderIntent(id, snoozed = false))
        manager.cancel(reminderIntent(id, snoozed = true))
    }

    /** Ən yaxın təkrarlanan ödəniş üçün oyanma vaxtı. */
    fun scheduleRecurring(time: Long?) {
        val intent = broadcast(0, Intent(context, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_RECURRING))
        if (time == null) manager.cancel(intent)
        else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
    }

    private fun set(time: Long, intent: PendingIntent) {
        if (canScheduleExact()) {
            try {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
                return
            } catch (_: SecurityException) {
                // İcazə elə bu anda geri alınıb: aşağıdakı təxmini üsula keçirik
            }
        }
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
    }

    private fun reminderIntent(id: Int, snoozed: Boolean): PendingIntent = broadcast(
        id,
        Intent(context, AlarmReceiver::class.java)
            .setAction(if (snoozed) AlarmReceiver.ACTION_SNOOZED else AlarmReceiver.ACTION_REMIND)
            .putExtra(AlarmReceiver.EXTRA_ID, id),
    )

    private fun broadcast(code: Int, intent: Intent): PendingIntent = PendingIntent.getBroadcast(
        context, code, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
}
