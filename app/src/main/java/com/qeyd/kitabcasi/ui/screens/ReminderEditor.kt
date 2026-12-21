package com.qeyd.kitabcasi.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qeyd.kitabcasi.R
import com.qeyd.kitabcasi.data.Reminder
import com.qeyd.kitabcasi.domain.Repeat
import com.qeyd.kitabcasi.domain.nextAfter
import com.qeyd.kitabcasi.ui.ChipRow
import com.qeyd.kitabcasi.ui.Loading
import com.qeyd.kitabcasi.ui.MainViewModel
import com.qeyd.kitabcasi.ui.repeatName
import java.util.Calendar

/** Yeni xəbərdarlıq (id = 0) və ya mövcudun redaktəsi. */
@Composable
fun ReminderEditor(vm: MainViewModel, id: Int, onClose: () -> Unit) {
    val list = vm.reminders.collectAsStateWithLifecycle().value ?: return Loading()
    // Açılış anındakı nüsxə yadda saxlanır ki, silinəndə forma sıçramasın
    val old = remember(id) { list.firstOrNull { it.id == id } }
    val busy by vm.busy.collectAsStateWithLifecycle()

    var title by rememberSaveable { mutableStateOf(old?.title.orEmpty()) }
    var note by rememberSaveable { mutableStateOf(old?.note.orEmpty()) }
    var time by rememberSaveable { mutableLongStateOf(old?.time ?: nextHour()) }
    var repeat by rememberSaveable { mutableStateOf(old?.repeat ?: Repeat.NONE) }
    var sound by rememberSaveable { mutableStateOf(old?.sound.orEmpty()) }
    var soundName by rememberSaveable { mutableStateOf(old?.soundName.orEmpty()) }

    BackHandler(onBack = onClose)
    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importSound(uri) { file, name -> sound = file; soundName = name }
    }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.refreshPermissions()
        onClose()
    }
    val inPast = repeat == Repeat.NONE && time <= System.currentTimeMillis()

    EditorFrame(
        title = stringResource(if (old == null) R.string.new_reminder else R.string.edit_reminder),
        busy = busy, canSave = !inPast, onClose = onClose,
        onDelete = old?.let { { vm.deleteReminder(it); onClose() } },
        onSave = {
            val next = nextAfter(time, repeat, System.currentTimeMillis()) ?: time
            vm.saveReminder(
                Reminder(old?.id ?: 0, title.trim(), note.trim(), next, repeat, sound, soundName, enabled = true),
            )
            // İcazə məhz ehtiyac olanda soruşulur
            if (!vm.permissions.value.notifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else onClose()
        },
    ) {
        OutlinedTextField(
            title, { title = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(stringResource(R.string.title)) },
        )
        OutlinedTextField(
            note, { note = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.note)) }, maxLines = 4,
        )
        Labeled(stringResource(R.string.date_time)) {
            DateTimeFields(time) { time = it }
            if (inPast) Text(
                stringResource(R.string.time_in_past), color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Labeled(stringResource(R.string.repeat)) {
            ChipRow(listOf(Repeat.NONE, Repeat.DAILY, Repeat.WEEKLY), repeat, { repeatName(it) }) { repeat = it }
        }
        Labeled(stringResource(R.string.sound)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton({ soundPicker.launch(arrayOf("audio/*", "application/ogg")) }, Modifier.weight(1f)) {
                    Icon(Icons.Outlined.MusicNote, null, Modifier.padding(end = 8.dp))
                    Text(
                        when {
                            sound.isBlank() -> stringResource(R.string.sound_default)
                            soundName.isBlank() -> stringResource(R.string.sound_custom)
                            else -> soundName
                        },
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (sound.isNotBlank()) TextButton({ sound = ""; soundName = "" }) { Text(stringResource(R.string.remove)) }
            }
        }
    }
}

/** Yeni xəbərdarlıq üçün rahat başlanğıc: növbəti tam saat. */
private fun nextHour(): Long = Calendar.getInstance().apply {
    add(Calendar.HOUR_OF_DAY, 1)
    set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis
