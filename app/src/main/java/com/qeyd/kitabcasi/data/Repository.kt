package com.qeyd.kitabcasi.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.qeyd.kitabcasi.alarm.AlarmScheduler
import com.qeyd.kitabcasi.alarm.Notifier
import com.qeyd.kitabcasi.domain.Period
import com.qeyd.kitabcasi.domain.Repeat
import com.qeyd.kitabcasi.domain.nextAfter
import com.qeyd.kitabcasi.domain.range
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray

/** Bütün məlumat əməliyyatları buradan keçir: baza, zəngli saatlar və büdcə həmişə uyğun qalır. */
class Repository(
    private val context: Context,
    private val db: AppDatabase,
    private val settings: SettingsStore,
    private val files: FileStore,
    private val scheduler: AlarmScheduler,
    private val notifier: Notifier,
) {
    private val migrationLock = Mutex()

    val reminders: Flow<List<Reminder>> = flow { migrateOldData(); emitAll(db.reminders().observe()) }
    val txns: Flow<List<Txn>> = flow { migrateOldData(); emitAll(db.txns().observe()) }
    val notes: Flow<List<Note>> = db.notes().observe()

    suspend fun saveNote(item: Note): Long = db.notes().save(item)
    suspend fun deleteNote(id: Long) = db.notes().delete(id)

    /** Tətbiq açılanda və telefon yenidən yüklənəndə çağırılır. */
    suspend fun restoreSchedules() = withContext(Dispatchers.IO) {
        migrateOldData()
        val now = System.currentTimeMillis()
        for (r in db.reminders().all().filter { it.enabled }) {
            when {
                // Yeni çatmış xəbərdarlığı AlarmReceiver emal edir; ona müdaxilə etmirik
                r.time > now - GRACE_MS -> scheduler.schedule(r)
                r.repeat == Repeat.NONE -> {
                    db.reminders().save(r.copy(enabled = false))
                    notifier.showMissed(r)
                }
                else -> r.copy(time = nextAfter(r.time, r.repeat, now)!!).let {
                    db.reminders().save(it)
                    scheduler.schedule(it)
                }
            }
        }
        processRecurring()
    }

    suspend fun cleanupFiles() = withContext(Dispatchers.IO) {
        migrateOldData()
        files.cleanup(
            db.txns().all().map { it.receipt }.toSet(),
            db.reminders().all().map { it.sound }.toSet(),
        )
    }

    // ---- Xəbərdarlıqlar ----

    suspend fun saveReminder(item: Reminder) {
        val id = db.reminders().save(item).toInt()
        val saved = item.copy(id = id)
        if (saved.enabled) scheduler.schedule(saved) else scheduler.cancel(id)
    }

    suspend fun deleteReminder(id: Int) {
        scheduler.cancel(id)
        db.reminders().delete(id)
    }

    suspend fun setReminderEnabled(item: Reminder, enabled: Boolean) {
        val now = System.currentTimeMillis()
        // Vaxtı keçmiş xəbərdarlıq yandırılanda eyni saatda növbəti günə keçir
        val time = if (item.time > now) item.time
        else nextAfter(item.time, if (item.repeat == Repeat.NONE) Repeat.DAILY else item.repeat, now)!!
        saveReminder(item.copy(enabled = enabled, time = if (enabled) time else item.time))
    }

    /** Zəng çalanda çağırılır: növbəti təkrarı qurur və çalınacaq xəbərdarlığı qaytarır. */
    suspend fun onReminderFired(id: Int, snoozed: Boolean): Reminder? {
        val item = db.reminders().get(id) ?: return null
        if (snoozed) return item
        if (!item.enabled) return null
        val next = nextAfter(item.time, item.repeat, System.currentTimeMillis())
        saveReminder(if (next == null) item.copy(enabled = false) else item.copy(time = next))
        return item
    }

    // ---- Maliyyə ----

    /** Əməliyyatı yazır və onun id-sini qaytarır. */
    suspend fun saveTxn(item: Txn): Long {
        val old = if (item.id != 0L) db.txns().get(item.id) else null
        val next = when {
            item.repeat == Repeat.NONE -> null
            old != null && old.repeat == item.repeat && old.time == item.time -> old.nextTime
            else -> nextAfter(item.time, item.repeat, maxOf(item.time, System.currentTimeMillis()))
        }
        val id = db.txns().save(item.copy(nextTime = next))
        afterTxnChange()
        return id
    }

    suspend fun restoreTxn(item: Txn) {
        db.txns().save(item)
        afterTxnChange()
    }

    suspend fun deleteTxn(id: Long) {
        db.txns().delete(id)
        afterTxnChange()
    }

    /** Vaxtı çatmış təkrarlanan ödənişlərdən yeni əməliyyatlar yaradır (buraxılmışlar da daxil). */
    suspend fun processRecurring() {
        migrateOldData()
        val now = System.currentTimeMillis()
        db.withTransaction {
            for (t in db.txns().due(now)) {
                var next = t.nextTime
                val created = mutableListOf<Txn>()
                while (next != null && next <= now) {
                    created += t.copy(
                        id = 0, time = next, repeat = Repeat.NONE, nextTime = null, parentId = t.id, receipt = "",
                    )
                    next = nextAfter(t.time, t.repeat, next)
                }
                db.txns().saveAll(created)
                db.txns().save(t.copy(nextTime = next))
            }
        }
        afterTxnChange()
    }

    private suspend fun afterTxnChange() {
        scheduler.scheduleRecurring(db.txns().earliestNext())
        checkBudget()
    }

    /** Aylıq xərc büdcənin 80%-nə və 100%-nə çatanda ayda bir dəfə xəbər verir. */
    private suspend fun checkBudget() {
        val budget = settings.flow.value.budget
        if (budget <= 0) return
        val month = Period.MONTH.range(System.currentTimeMillis())
        val spent = db.txns().expenseBetween(month.start, month.end)
        val level = when {
            spent > budget -> 2
            spent * 100 >= budget * 80 -> 1
            else -> 0
        }
        val saved = (settings.prefs.getString("budget_level", "") ?: "").split(":")
        val notified = if (saved.first() == month.start.toString()) saved.last().toIntOrNull() ?: 0 else 0
        if (level != notified) settings.prefs.edit().putString("budget_level", "${month.start}:$level").apply()
        if (level > notified) notifier.showBudget(spent, budget, exceeded = level == 2)
    }

    suspend fun setBudget(value: Long) {
        settings.setBudget(value)
        checkBudget()
    }

    // ---- Ehtiyat nüsxəsi ----

    suspend fun exportTo(uri: Uri) = withContext(Dispatchers.IO) {
        migrateOldData()
        val s = settings.flow.value
        val out = requireNotNull(context.contentResolver.openOutputStream(uri, "wt"))
        out.use { Backup.write(it, BackupData(db.reminders().all(), db.txns().all(), db.notes().all(), s.budget, s.currency), files) }
    }

    suspend fun importFrom(uri: Uri) = withContext(Dispatchers.IO) {
        migrateOldData()
        val data = requireNotNull(context.contentResolver.openInputStream(uri))
            .use { Backup.read(it, files, System.currentTimeMillis()) }
        val old = db.reminders().all()
        // Hamısı bir əməliyyatda: ya tam əvəz olunur, ya da heç nə dəyişmir
        db.withTransaction {
            db.reminders().clear()
            db.txns().clear()
            db.reminders().saveAll(data.reminders)
            db.txns().saveAll(data.txns)
            data.notes?.let { db.notes().clear(); db.notes().saveAll(it) }
        }
        old.forEach { scheduler.cancel(it.id) }
        data.budget?.let(settings::setBudget)
        data.currency?.takeIf { it.isNotBlank() }?.let(settings::setCurrency)
        restoreSchedules()
    }

    /** 1.x məlumatını (SharedPreferences) bir dəfə Room bazasına köçürür. Köhnə nüsxə silinmir. */
    private suspend fun migrateOldData() = migrationLock.withLock {
        val prefs = settings.prefs
        if (prefs.getBoolean("data_v2", false)) return@withLock
        withContext(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val oldReminders = readOldArray("notifications").map { reminderFromJson(it, now) }
            val oldTxns = readOldArray("finance").map { txnFromJson(it, now) }.map { t ->
                // Qəbz şəkli tətbiqin öz qovluğuna köçürülür; alınmasa köhnə ünvan qalır
                if (t.receipt.isBlank()) t
                else t.copy(receipt = runCatching { files.importReceipt(Uri.parse(t.receipt)) }.getOrDefault(t.receipt))
            }
            db.withTransaction {
                db.reminders().saveAll(oldReminders)
                db.txns().saveAll(oldTxns)
            }
            prefs.edit().putBoolean("data_v2", true).commit()
        }
    }

    private fun readOldArray(key: String) = runCatching {
        val arr = JSONArray(settings.prefs.getString(key, "[]"))
        (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }.getOrDefault(emptyList())

    private companion object {
        const val GRACE_MS = 120_000L
    }
}
