package com.qeyd.kitabcasi

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.Calendar

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val now = System.currentTimeMillis()
        for (o in Store.loadNotifs(context)) {
            val id = o.optInt("id")
            var time = o.optLong("time", 0L)
            val repeat = o.optString("repeat", "bir dəfə")
            val title = o.optString("title", "Xəbərdarlıq")
            val soundStr = o.optString("sound", "")
            val sound = if (soundStr.isBlank()) null else Uri.parse(soundStr)
            if (repeat == "bir dəfə" && time <= now) continue
            if (time <= now) {
                // advance to next occurrence for repeating
                val cal = Calendar.getInstance().apply { timeInMillis = time }
                while (cal.timeInMillis <= now) {
                    when (repeat) {
                        "gündəlik" -> cal.add(Calendar.DAY_OF_YEAR, 1)
                        "həftəlik" -> cal.add(Calendar.WEEK_OF_YEAR, 1)
                        else -> break
                    }
                    if (repeat !in listOf("gündəlik", "həftəlik")) break
                }
                time = cal.timeInMillis
            }
            scheduleAlarm(context, id, time, title, sound, repeat)
        }
    }
}
