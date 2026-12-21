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
import com.qeyd.kitabcasi.data.Categories
import com.qeyd.kitabcasi.data.Note
import com.qeyd.kitabcasi.data.Reminder
import com.qeyd.kitabcasi.data.Txn
import com.qeyd.kitabcasi.data.TxnType
import com.qeyd.kitabcasi.domain.ReceiptTotal
import com.qeyd.kitabcasi.domain.VoiceParser
import com.qeyd.kitabcasi.domain.VoiceTxn
import com.qeyd.kitabcasi.scan.ReceiptScanner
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

/** Aşağıda qısa görünən mesaj. [action] varsa yanında [actionLabel] düyməsi çıxır. */
class UiMessage(
    @StringRes val text: Int,
    val arg: Long? = null,
    @StringRes val actionLabel: Int = R.string.undo,
    val action: (() -> Unit)? = null,
)

/** Skan nəticəsi dəqiq olmayanda formaya qabaqcadan yazılan dəyərlər. */
data class TxnDraft(
    val amount: Long?,
    val receipt: String = "",
    val note: String = "",
    val type: TxnType? = null,
)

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
    val notes: StateFlow<List<Note>?> = repo.notes.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val locked = MutableStateFlow(settings.value.hasPin)
    val busy = MutableStateFlow(false)
    val permissions = MutableStateFlow(Permissions())
    val update = MutableStateFlow<UpdateState>(UpdateState.Idle)

    private val messageChannel = Channel<UiMessage>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    /** Açılmalı olan əməliyyat forması (0 = yeni). */
    private val openTxnChannel = Channel<Long>(Channel.BUFFERED)
    val openTxn = openTxnChannel.receiveAsFlow()
    private val openNoteChannel = Channel<Long>(Channel.BUFFERED)
    val openNote = openNoteChannel.receiveAsFlow()
    var draft: TxnDraft? = null

    /** Son səsli ödənişin necə başa düşüldüyü (önizləmə çipi üçün). */
    val lastVoice = MutableStateFlow<VoiceTxn?>(null)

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
        messageChannel.trySend(UiMessage(text, action = undo))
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

    // ---- Maliyyə ----

    /**
     * Qəbzi oxuyur. "YEKUN" tapılsa məbləğ dərhal xərclərə yazılır;
     * tapılmasa, səhv rəqəm yazılmasın deyə forma açılır və istifadəçi təsdiqləyir.
     */
    fun scanReceipt(uri: Uri) = runBusy(R.string.error_file) {
        val (receipt, total) = withContext(Dispatchers.IO) {
            app.files.importReceipt(uri) to readTotal(uri)
        }
        if (total != null && total.sure) {
            val id = repo.saveTxn(
                Txn(
                    amount = total.amount, type = TxnType.EXPENSE, category = Categories.GENERAL,
                    receipt = receipt, time = System.currentTimeMillis(),
                ),
            )
            messageChannel.trySend(
                UiMessage(R.string.scan_added, total.amount, R.string.edit) { openTxnChannel.trySend(id) },
            )
        } else {
            draft = TxnDraft(total?.amount, receipt)
            openTxnChannel.trySend(0)
            message(if (total == null) R.string.scan_not_found else R.string.scan_check)
        }
    }

    /** Formada qəbz əlavə ediləndə: şəkil + tapılan məbləğ. */
    fun importReceipt(uri: Uri, done: (String, Long?) -> Unit) = runBusy(R.string.error_file) {
        val (file, total) = withContext(Dispatchers.IO) { app.files.importReceipt(uri) to readTotal(uri) }
        done(file, total?.amount)
    }

    private suspend fun readTotal(uri: Uri): ReceiptTotal? = try {
        ReceiptScanner.scan(app.files.loadForScan(uri))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e("QeydKitabcasi", "Qəbz oxunmadı", e)
        null
    }

    /**
     * Səsli ödəniş: "50 çıxdı market". Məbləğ eşidilibsə dərhal yazılır,
     * eşidilməyibsə forma açılır.
     */
    fun voiceTxn(text: String) = run {
        val v = VoiceParser.parse(text)
        lastVoice.value = v
        if (v.amount == null) {
            draft = TxnDraft(null, note = v.title.ifBlank { text }, type = v.type)
            openTxnChannel.trySend(0)
            message(R.string.voice_no_amount)
            return@run
        }
        val type = v.type ?: TxnType.EXPENSE
        val id = repo.saveTxn(
            Txn(
                amount = v.amount, type = type, category = Categories.GENERAL, note = v.title,
                time = System.currentTimeMillis(),
            ),
        )
        messageChannel.trySend(
            UiMessage(
                if (type == TxnType.INCOME) R.string.voice_income else R.string.scan_added,
                v.amount, R.string.edit,
            ) { openTxnChannel.trySend(id) },
        )
    }

    // ---- Qeydlər ----

    fun saveNote(item: Note) = run { repo.saveNote(item) }
    fun deleteNote(item: Note) = run {
        repo.deleteNote(item.id)
        message(R.string.deleted) { saveNote(item) }
    }

    /** Səsli qeyd: deyilən mətn yeni qeyd kimi yazılır. */
    fun voiceNote(text: String, durationMs: Long) = run {
        val now = System.currentTimeMillis()
        val id = repo.saveNote(Note(title = "", text = text.replaceFirstChar { it.uppercase() }, time = now, voiceMs = durationMs))
        messageChannel.trySend(UiMessage(R.string.note_saved, actionLabel = R.string.edit) { openNoteChannel.trySend(id) })
    }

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
