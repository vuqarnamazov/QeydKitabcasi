package com.qeyd.kitabcasi.ui.screens

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.qeyd.kitabcasi.R
import com.qeyd.kitabcasi.ui.GlowButton
import com.qeyd.kitabcasi.ui.LocalSnackbar
import com.qeyd.kitabcasi.ui.dateText
import com.qeyd.kitabcasi.ui.timeText
import java.util.Calendar
import java.util.TimeZone

/** Hər iki redaktə ekranının ümumi çərçivəsi: bağla, sil, saxla. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorFrame(
    title: String,
    busy: Boolean,
    canSave: Boolean,
    onClose: () -> Unit,
    onDelete: (() -> Unit)?,
    onSave: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) = Scaffold(
    topBar = {
        TopAppBar(
            title = { Text(title) },
            navigationIcon = { IconButton(onClose) { Icon(Icons.Outlined.Close, stringResource(R.string.cancel)) } },
            actions = {
                if (onDelete != null) IconButton(onDelete) { Icon(Icons.Outlined.Delete, stringResource(R.string.delete)) }
            },
        )
    },
    // Düymə aşağı paneldədir ki, mesaj onu örtməsin (mesaj düymənin üstündə çıxır)
    bottomBar = {
        GlowButton(
            stringResource(R.string.save),
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp),
            enabled = canSave && !busy, onClick = onSave,
        )
    },
    snackbarHost = { SnackbarHost(LocalSnackbar.current) },
) { padding ->
    Column(Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) {
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp), content = content,
        )
    }
}

/** Forma daxilində başlıqlı hissə. */
@Composable
fun Labeled(label: String, content: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    content()
}

/** Tarix və saat seçimi: iki düymə, hər biri öz pəncərəsini açır. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateTimeFields(time: Long, onChange: (Long) -> Unit) {
    var pickDate by remember { mutableStateOf(false) }
    var pickTime by remember { mutableStateOf(false) }
    val cal = Calendar.getInstance().apply { timeInMillis = time }

    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ pickDate = true }, Modifier.weight(1.4f)) {
            Icon(Icons.Outlined.CalendarMonth, null, Modifier.padding(end = 8.dp))
            Text(dateText(time, "dMMMyyyy"), maxLines = 1)
        }
        OutlinedButton({ pickTime = true }, Modifier.weight(1f)) {
            Icon(Icons.Outlined.Schedule, null, Modifier.padding(end = 8.dp))
            Text(timeText(time), maxLines = 1)
        }
    }

    if (pickDate) {
        // Təqvim UTC ilə işləyir, ona görə yerli tarix çevrilir
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear(); set(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
        }
        val state = rememberDatePickerState(utc.timeInMillis)
        DatePickerDialog(
            { pickDate = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { ms ->
                        utc.timeInMillis = ms
                        cal.set(utc.get(Calendar.YEAR), utc.get(Calendar.MONTH), utc.get(Calendar.DAY_OF_MONTH))
                        onChange(cal.timeInMillis)
                    }
                    pickDate = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton({ pickDate = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state) }
    }
    if (pickTime) {
        val state = rememberTimePickerState(
            cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), DateFormat.is24HourFormat(LocalContext.current),
        )
        AlertDialog(
            onDismissRequest = { pickTime = false },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton({
                    cal.set(Calendar.HOUR_OF_DAY, state.hour)
                    cal.set(Calendar.MINUTE, state.minute)
                    cal.set(Calendar.SECOND, 0)
                    cal.set(Calendar.MILLISECOND, 0)
                    onChange(cal.timeInMillis)
                    pickTime = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton({ pickTime = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}
