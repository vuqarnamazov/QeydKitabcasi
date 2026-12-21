package com.qeyd.kitabcasi

import android.app.Application
import android.content.Context
import com.qeyd.kitabcasi.alarm.AlarmScheduler
import com.qeyd.kitabcasi.alarm.Notifier
import com.qeyd.kitabcasi.data.AppDatabase
import com.qeyd.kitabcasi.data.FileStore
import com.qeyd.kitabcasi.data.Repository
import com.qeyd.kitabcasi.data.SettingsStore

/** Tətbiqin ümumi obyektləri burada bir dəfə yaradılır və hər yerdən istifadə olunur. */
class QeydApp : Application() {
    val settings by lazy { SettingsStore(this) }
    val files by lazy { FileStore(this) }
    val notifier by lazy { Notifier(this) }
    val scheduler by lazy { AlarmScheduler(this) }
    val repository by lazy {
        Repository(this, AppDatabase.create(this), settings, files, scheduler, notifier)
    }

    override fun onCreate() {
        super.onCreate()
        notifier.createChannels()
    }
}

/** İstənilən Context-dən tətbiq obyektinə qısa yol. */
val Context.app: QeydApp get() = applicationContext as QeydApp
