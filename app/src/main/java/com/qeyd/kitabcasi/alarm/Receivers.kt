package com.qeyd.kitabcasi.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.qeyd.kitabcasi.app
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Bazaya müraciət vaxt aparır, ona görə iş arxa planda görülür və sonda finish() çağırılır. */
private fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            block()
        } catch (e: Exception) {
            Log.e("QeydKitabcasi", "Arxa plan işi alınmadı", e)
        } finally {
            pending.finish()
        }
    }
}

/** Xəbərdarlığın və ya təkrarlanan ödənişin vaxtı çatanda işə düşür. */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.app
        when (intent.action) {
            ACTION_RECURRING -> runAsync { app.repository.processRecurring() }
            ACTION_REMIND, ACTION_SNOOZED -> runAsync {
                val id = intent.getIntExtra(EXTRA_ID, 0)
                val item = app.repository.onReminderFired(id, intent.action == ACTION_SNOOZED)
                    ?: return@runAsync
                try {
                    ContextCompat.startForegroundService(app, AlarmService.ringIntent(app, item))
                } catch (_: Exception) {
                    // Sistem arxa plandan səs xidmətinə icazə vermədi: adi bildiriş göstərilir
                    app.notifier.showReminder(item)
                }
            }
        }
    }

    companion object {
        const val ACTION_REMIND = "com.qeyd.kitabcasi.REMIND"
        const val ACTION_SNOOZED = "com.qeyd.kitabcasi.SNOOZED"
        const val ACTION_RECURRING = "com.qeyd.kitabcasi.RECURRING"
        const val EXTRA_ID = "id"
    }
}

/** Telefon sönəndə Android bütün zəngləri silir; bu sinif onları yenidən qurur. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACTIONS) return
        runAsync { context.app.repository.restoreSchedules() }
    }

    private companion object {
        val ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED",
        )
    }
}
