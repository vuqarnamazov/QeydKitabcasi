package com.qeyd.kitabcasi.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qeyd.kitabcasi.R
import com.qeyd.kitabcasi.data.Reminder
import com.qeyd.kitabcasi.domain.Repeat
import com.qeyd.kitabcasi.ui.cardBorder
import com.qeyd.kitabcasi.ui.EmptyState
import com.qeyd.kitabcasi.ui.Loading
import com.qeyd.kitabcasi.ui.MainViewModel
import com.qeyd.kitabcasi.ui.dateText
import com.qeyd.kitabcasi.ui.repeatName
import com.qeyd.kitabcasi.ui.tabular
import com.qeyd.kitabcasi.ui.timeText

@Composable
fun RemindersScreen(vm: MainViewModel, onEdit: (Int) -> Unit) {
    val all = vm.reminders.collectAsStateWithLifecycle().value ?: return Loading()
    var query by rememberSaveable { mutableStateOf("") }
    val shown = all.filter { query.isBlank() || it.title.contains(query, true) || it.note.contains(query, true) }

    if (all.isEmpty()) return Box(Modifier.fillMaxSize(), Alignment.Center) {
        EmptyState(
            Icons.Outlined.NotificationsActive, stringResource(R.string.empty_reminders),
            stringResource(R.string.empty_reminders_hint),
            action = stringResource(R.string.new_reminder), onAction = { onEdit(0) },
        )
    }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item { PermissionBanner(vm) }
        item { SearchField(query) { query = it } }
        if (shown.isEmpty()) item { NothingFound() }
        items(shown, key = { it.id }) { item ->
            ReminderCard(item, Modifier.animateItem(), { vm.toggleReminder(item, it) }) { onEdit(item.id) }
        }
    }
}

@Composable
fun SearchField(value: String, onChange: (String) -> Unit) = OutlinedTextField(
    value, onChange, Modifier.fillMaxWidth(), singleLine = true, shape = MaterialTheme.shapes.medium,
    placeholder = { Text(stringResource(R.string.search)) },
    leadingIcon = { Icon(Icons.Outlined.Search, null) },
    trailingIcon = {
        if (value.isNotEmpty()) IconButton({ onChange("") }) { Icon(Icons.Outlined.Close, stringResource(R.string.clear)) }
    },
)

@Composable
fun NothingFound() = EmptyState(
    Icons.Outlined.SearchOff, stringResource(R.string.nothing_found), stringResource(R.string.nothing_found_hint),
)

/** Xəbərdarlıq kartı. [onToggle] null olanda (xülasədə) açar göstərilmir. */
@Composable
fun ReminderCard(item: Reminder, modifier: Modifier, onToggle: ((Boolean) -> Unit)?, onClick: () -> Unit) {
    val fade = if (item.enabled) 1f else 0.55f
    val main = MaterialTheme.colorScheme.onSurface.copy(alpha = fade)
    Card(
        modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow),
        border = cardBorder(),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                timeText(item.time), color = main,
                style = MaterialTheme.typography.headlineMedium.tabular, fontWeight = FontWeight.SemiBold,
            )
            Column(Modifier.weight(1f)) {
                Text(
                    item.title.ifBlank { stringResource(R.string.reminder) }, color = main,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge,
                )
                val whenText = dateText(item.time, "EEEdMMM")
                Text(
                    if (item.repeat == Repeat.NONE) whenText else "$whenText · ${repeatName(item.repeat)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = fade),
                )
                Row(
                    Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.MusicNote, null, Modifier.size(14.dp), MaterialTheme.colorScheme.secondary.copy(alpha = fade))
                    Text(
                        item.soundName.ifBlank { stringResource(R.string.sound_default) }, Modifier.weight(1f, fill = false),
                        maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = fade),
                    )
                    Text(
                        stringResource(R.string.snooze_short),
                        Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary.copy(alpha = fade),
                    )
                }
            }
            if (onToggle != null) Switch(item.enabled, onToggle)
        }
    }
}

/** Bildiriş və ya dəqiq vaxt icazəsi yoxdursa, izah və "İcazə ver" düyməsi göstərir. */
@SuppressLint("InlinedApi")
@Composable
fun PermissionBanner(vm: MainViewModel) {
    val permissions by vm.permissions.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val packageUri = Uri.parse("package:${context.packageName}")
    fun openNotificationSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        } else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
        context.startActivity(intent)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Rədd edilibsə sistem bir daha soruşmur, ona görə ayarlar səhifəsi açılır
        if (granted) vm.refreshPermissions() else openNotificationSettings()
    }
    when {
        !permissions.notifications -> Banner(R.string.perm_notifications) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else openNotificationSettings()
        }
        !permissions.exactAlarms -> Banner(R.string.perm_exact) {
            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, packageUri))
        }
    }
}

@Composable
private fun Banner(text: Int, onClick: () -> Unit) = Card(
    Modifier.fillMaxWidth().padding(bottom = 12.dp),
    colors = CardDefaults.cardColors(MaterialTheme.colorScheme.secondaryContainer),
) {
    Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(text), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick) { Text(stringResource(R.string.allow)) }
    }
}
