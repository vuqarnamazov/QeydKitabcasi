package com.qeyd.kitabcasi.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.qeyd.kitabcasi.R
import com.qeyd.kitabcasi.app
import com.qeyd.kitabcasi.data.Reminder
import com.qeyd.kitabcasi.data.Txn
import com.qeyd.kitabcasi.update.Release
import com.qeyd.kitabcasi.update.UpdateChecker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Aşağıda qısa görünən mesaj. [undo] varsa "Geri qaytar" düyməsi çıxır. */
class UiMessage(@StringRes val text: Int, val undo: (() -> Unit)? = null)

data class Permissions(val notifications: Boolean = true, val exactAlarms: Boolean = true)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val progress: Float) : UpdateState
}

/** Ekranlarla məlumat qatı arasında körpü. */
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application.app
    private val repo = app.repository
    private val updater = UpdateChecker(application)

    val settingsStore = app.settings
    val settings = app.settings.flow

    /** null = hələ yüklənir */
    val reminders: StateFlow<List<Reminder>?> = repo.reminders.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val txns: StateFlow<List<Txn>?> = repo.txns.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val locked = MutableStateFlow(settings.value.hasPin)
    val busy = MutableStateFlow(false)
    val permissions = MutableStateFlow(Permissions())
    val update = MutableStateFlow<UpdateState>(UpdateState.Idle)

    private val messageChannel = Channel<UiMessage>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    init {
        run { repo.restoreSchedules(); repo.cleanupFiles() }
        checkUpdate(manual = false)
    }

    /** Xəta olarsa tətbiq dayanmır, istifadəçiyə mesaj göstərilir. */
    private fun run(@StringRes error: Int = R.string.error_generic, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("QeydKitabcasi", "Əməliyyat alınmadı", e)
                message(error)
            }
        }
    }

    private fun runBusy(@StringRes error: Int, block: suspend () -> Unit) = run(error) {
        busy.value = true
        try { block() } finally { busy.value = false }
    }

    fun message(@StringRes text: Int, undo: (() -> Unit)? = null) {
        messageChannel.trySend(UiMessage(text, undo))
    }

    fun refreshPermissions() {
        val old = permissions.value
        permissions.value = Permissions(
            NotificationManagerCompat.from(app).areNotificationsEnabled(),
            app.scheduler.canScheduleExact(),
        )
        if (!old.exactAlarms && permissions.value.exactAlarms) run { repo.restoreSchedules() }
    }

    // ---- Kilid ----

    fun lock() { if (settings.value.hasPin) locked.value = true }
    fun unlock() { locked.value = false }

    suspend fun tryPin(pin: String): Boolean {
        val ok = withContext(Dispatchers.Default) { settingsStore.checkPin(pin) }
        if (ok) unlock()
        return ok
    }

    // ---- Xəbərdarlıqlar ----

    fun saveReminder(item: Reminder) = run { repo.saveReminder(item) }
    fun toggleReminder(item: Reminder, enabled: Boolean) = run { repo.setReminderEnabled(item, enabled) }
    fun deleteReminder(item: Reminder) = run {
        repo.deleteReminder(item.id)
        message(R.string.deleted) { saveReminder(item) }
    }

    /** Səs/şəkil kopyalanır, hazır olanda [done] çağırılır. */
    fun importSound(uri: Uri, done: (String, String) -> Unit) = runBusy(R.string.error_file) {
        val (file, name) = withContext(Dispatchers.IO) { app.files.importSound(uri) }
        done(file, name)
    }

    fun importReceipt(uri: Uri, done: (String) -> Unit) = runBusy(R.string.error_file) {
        done(withContext(Dispatchers.IO) { app.files.importReceipt(uri) })
    }

    // ---- Maliyyə ----

    fun saveTxn(item: Txn) = run { repo.saveTxn(item) }
    fun deleteTxn(item: Txn) = run {
        repo.deleteTxn(item.id)
        message(R.string.deleted) { run { repo.restoreTxn(item) } }
    }

    fun setBudget(value: Long) = run { repo.setBudget(value) }

    // ---- Ehtiyat nüsxəsi ----

    fun export(uri: Uri) = runBusy(R.string.error_export) { repo.exportTo(uri); message(R.string.export_done) }
    fun import(uri: Uri) = runBusy(R.string.error_import) { repo.importFrom(uri); message(R.string.import_done) }

    // ---- Yeniləmə ----

    /** Avtomatik yoxlama gündə bir dəfə və səssizdir; əl ilə yoxlama nəticəni göstərir. */
    fun checkUpdate(manual: Boolean) {
        val prefs = settingsStore.prefs
        val now = System.currentTimeMillis()
        if (!manual && now - prefs.getLong("update_checked", 0) < 86_400_000L) return
        viewModelScope.launch {
            if (manual) update.value = UpdateState.Checking
            try {
                val release = updater.check()
                prefs.edit().putLong("update_checked", now).apply()
                update.value = release?.let { UpdateState.Available(it) } ?: UpdateState.Idle
                if (manual && release == null) message(R.string.update_none)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                update.value = UpdateState.Idle
                if (manual) message(R.string.error_network)
            }
        }
    }

    fun downloadUpdate(release: Release) {
        update.value = UpdateState.Downloading(0f)
        viewModelScope.launch {
            try {
                val file = updater.download(release) { update.value = UpdateState.Downloading(it) }
                updater.install(file)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                message(R.string.error_network)
            }
            update.value = UpdateState.Idle
        }
    }

    fun dismissUpdate() { update.value = UpdateState.Idle }
}
