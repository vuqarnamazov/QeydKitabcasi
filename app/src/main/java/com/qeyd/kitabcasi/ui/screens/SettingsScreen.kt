package com.qeyd.kitabcasi.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.CurrencyExchange
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qeyd.kitabcasi.BuildConfig
import com.qeyd.kitabcasi.R
import com.qeyd.kitabcasi.data.Settings
import com.qeyd.kitabcasi.data.ThemeMode
import com.qeyd.kitabcasi.domain.amountToInput
import com.qeyd.kitabcasi.domain.parseAmount
import com.qeyd.kitabcasi.ui.cardBorder
import com.qeyd.kitabcasi.ui.MainViewModel
import com.qeyd.kitabcasi.ui.SectionTitle
import com.qeyd.kitabcasi.ui.UpdateState
import com.qeyd.kitabcasi.ui.money
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SettingsDialog { THEME, LANGUAGE, CURRENCY, BUDGET, PIN, PIN_REMOVE }

@Composable
fun SettingsScreen(vm: MainViewModel, settings: Settings) {
    val activity = LocalContext.current as FragmentActivity
    val store = vm.settingsStore
    val busy by vm.busy.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    var importUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        if (it != null) vm.export(it)
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { importUri = it }

    val languages = listOf(
        "az" to "Azərbaycanca", "en" to "English", "ru" to "Русский", "system" to stringResource(R.string.system_default),
    )
    val themes = listOf(
        ThemeMode.SYSTEM to stringResource(R.string.system_default),
        ThemeMode.LIGHT to stringResource(R.string.theme_light),
        ThemeMode.DARK to stringResource(R.string.theme_dark),
    )
    val currencies = listOf("₼", "$", "€", "₽", "₺", "£").map { it to it }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
        PermissionBanner(vm)
        Group(stringResource(R.string.appearance)) {
            Item(Icons.Outlined.DarkMode, stringResource(R.string.theme), themes.toMap()[settings.theme]) { dialog = SettingsDialog.THEME }
            Item(Icons.Outlined.Language, stringResource(R.string.language), languages.toMap()[settings.language]) { dialog = SettingsDialog.LANGUAGE }
        }
        Group(stringResource(R.string.tab_finance)) {
            Item(
                Icons.Outlined.Savings, stringResource(R.string.budget_month),
                if (settings.budget > 0) money(settings.budget) else stringResource(R.string.not_set),
            ) { dialog = SettingsDialog.BUDGET }
            Item(Icons.Outlined.CurrencyExchange, stringResource(R.string.currency), settings.currency) { dialog = SettingsDialog.CURRENCY }
        }
        Group(stringResource(R.string.security)) {
            fun togglePin() { dialog = if (settings.hasPin) SettingsDialog.PIN_REMOVE else SettingsDialog.PIN }
            Item(
                Icons.Outlined.Lock, stringResource(R.string.pin_lock), stringResource(R.string.pin_hint),
                trailing = { Switch(settings.hasPin, { togglePin() }) },
            ) { togglePin() }
            if (settings.hasPin) {
                val available = remember { canUseBiometric(activity) }
                fun toggleBiometric() {
                    // Yandırmazdan əvvəl barmaq izi bir dəfə yoxlanır
                    if (settings.biometric) store.setBiometric(false)
                    else if (available) showBiometric(activity) { store.setBiometric(true) }
                }
                Item(
                    Icons.Outlined.Fingerprint, stringResource(R.string.biometric),
                    if (available) null else stringResource(R.string.biometric_missing),
                    trailing = { Switch(settings.biometric, { toggleBiometric() }, enabled = available) },
                ) { toggleBiometric() }
            }
        }
        Group(stringResource(R.string.backup)) {
            Item(Icons.Outlined.CloudUpload, stringResource(R.string.export), stringResource(R.string.export_hint)) {
                val day = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())
                if (!busy) exporter.launch("qeyd_backup_$day.json")
            }
            Item(Icons.Outlined.CloudDownload, stringResource(R.string.import_), stringResource(R.string.import_hint)) {
                if (!busy) importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            }
        }
        Group(stringResource(R.string.about)) {
            val checking = update == UpdateState.Checking
            Item(
                Icons.Outlined.SystemUpdate, stringResource(R.string.update_check),
                stringResource(R.string.version, BuildConfig.VERSION_NAME),
                trailing = { if (checking) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp) },
            ) { if (!checking) vm.checkUpdate(manual = true) }
        }
    }

    fun close() { dialog = null }
    when (dialog) {
        SettingsDialog.THEME -> ChoiceDialog(stringResource(R.string.theme), themes, settings.theme, ::close, store::setTheme)
        SettingsDialog.LANGUAGE -> ChoiceDialog(stringResource(R.string.language), languages, settings.language, ::close) {
            store.setLanguage(it)
            activity.app().notifier.createChannels() // kanal adları da yeni dildə olsun
            activity.recreate()
        }
        SettingsDialog.CURRENCY -> ChoiceDialog(stringResource(R.string.currency), currencies, settings.currency, ::close, store::setCurrency)
        SettingsDialog.BUDGET -> TextDialog(
            stringResource(R.string.budget_month), stringResource(R.string.budget_input),
            initial = if (settings.budget > 0) amountToInput(settings.budget) else "",
            keyboard = KeyboardType.Decimal, valid = { it.isBlank() || parseAmount(it) != null }, onDismiss = ::close,
        ) { vm.setBudget(parseAmount(it) ?: 0) }
        SettingsDialog.PIN -> NewPinDialog(::close, store::setPin)
        SettingsDialog.PIN_REMOVE -> ConfirmDialog(
            stringResource(R.string.pin_remove), stringResource(R.string.pin_remove_text),
            stringResource(R.string.remove), ::close, store::removePin,
        )
        null -> Unit
    }
    importUri?.let { uri ->
        ConfirmDialog(
            stringResource(R.string.import_), stringResource(R.string.import_warning),
            stringResource(R.string.import_confirm), { importUri = null },
        ) { vm.import(uri) }
    }
}

private fun FragmentActivity.app() = application as com.qeyd.kitabcasi.QeydApp

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    SectionTitle(title)
    Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow), border = cardBorder()) { Column { content() } }
}

@Composable
private fun Item(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) = ListItem(
    headlineContent = { Text(title) },
    supportingContent = subtitle?.let { { Text(it) } },
    leadingContent = { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) },
    trailingContent = trailing,
    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    modifier = Modifier.clickable(onClick = onClick),
)

@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onDismiss: () -> Unit,
    onSelect: (T) -> Unit,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            options.forEach { (value, label) ->
                val pick = { onDismiss(); if (value != selected) onSelect(value) }
                ListItem(
                    headlineContent = { Text(label) },
                    leadingContent = { RadioButton(value == selected, pick) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.clickable(onClick = pick),
                )
            }
        }
    },
    confirmButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
)

@Composable
private fun ConfirmDialog(title: String, text: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) =
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(text) },
        confirmButton = { TextButton({ onDismiss(); onConfirm() }) { Text(confirm) } },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )

/** Yeni PIN iki dəfə yazılır ki, səhv yazılıb tətbiq bağlı qalmasın. */
@Composable
private fun NewPinDialog(onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    val mismatch = again.isNotEmpty() && !pin.startsWith(again)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.pin_new)) },
        text = {
            Column {
                PinField(pin, stringResource(R.string.pin_new_label), false) { pin = it }
                PinField(again, stringResource(R.string.pin_repeat), mismatch) { again = it }
                Text(
                    stringResource(R.string.pin_forget_warning), Modifier.padding(top = 12.dp),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton({ onDone(pin); onDismiss() }, enabled = pin.length >= 4 && pin == again) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun PinField(value: String, label: String, error: Boolean, onChange: (String) -> Unit) = OutlinedTextField(
    value, { onChange(it.filter(Char::isDigit).take(12)) }, label = { Text(label) }, singleLine = true, isError = error,
    visualTransformation = PasswordVisualTransformation(),
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
)
