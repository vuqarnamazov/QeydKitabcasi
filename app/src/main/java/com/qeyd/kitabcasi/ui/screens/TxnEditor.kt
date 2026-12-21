package com.qeyd.kitabcasi.ui.screens

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qeyd.kitabcasi.R
import com.qeyd.kitabcasi.app
import com.qeyd.kitabcasi.data.Categories
import com.qeyd.kitabcasi.data.Txn
import com.qeyd.kitabcasi.data.TxnType
import com.qeyd.kitabcasi.domain.Repeat
import com.qeyd.kitabcasi.domain.amountToInput
import com.qeyd.kitabcasi.domain.parseAmount
import com.qeyd.kitabcasi.ui.ChipRow
import com.qeyd.kitabcasi.ui.Loading
import com.qeyd.kitabcasi.ui.LocalCurrency
import com.qeyd.kitabcasi.ui.MainViewModel
import com.qeyd.kitabcasi.ui.ReceiptImage
import com.qeyd.kitabcasi.ui.categoryName
import com.qeyd.kitabcasi.ui.repeatName

/** Yeni əməliyyat (id = 0) və ya mövcudun redaktəsi. */
@Composable
fun TxnEditor(vm: MainViewModel, id: Long, onClose: () -> Unit) {
    val list = vm.txns.collectAsStateWithLifecycle().value ?: return Loading()
    val old = remember(id) { list.firstOrNull { it.id == id } }
    val busy by vm.busy.collectAsStateWithLifecycle()

    var type by rememberSaveable { mutableStateOf(old?.type ?: TxnType.EXPENSE) }
    var amount by rememberSaveable { mutableStateOf(old?.let { amountToInput(it.amount) }.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(old?.category ?: Categories.GENERAL) }
    var note by rememberSaveable { mutableStateOf(old?.note.orEmpty()) }
    var time by rememberSaveable { mutableLongStateOf(old?.time ?: System.currentTimeMillis()) }
    var repeat by rememberSaveable { mutableStateOf(old?.repeat ?: Repeat.NONE) }
    var receipt by rememberSaveable { mutableStateOf(old?.receipt.orEmpty()) }
    var askCategory by remember { mutableStateOf(false) }

    BackHandler(onBack = onClose)
    val minor = parseAmount(amount)

    EditorFrame(
        title = stringResource(if (old == null) R.string.new_txn else R.string.edit_txn),
        busy = busy, canSave = minor != null, onClose = onClose,
        onDelete = old?.let { { vm.deleteTxn(it); onClose() } },
        onSave = {
            vm.saveTxn(
                Txn(old?.id ?: 0, minor ?: return@EditorFrame, type, category, note.trim(), receipt, time, repeat, parentId = old?.parentId),
            )
            onClose()
        },
    ) {
        TypeSwitch(type) {
            type = it
            // Digər növün hazır kateqoriyası uyğun gəlmirsə, "Ümumi"yə qaytarılır
            if (category in Categories.builtIn && category !in categoriesFor(it)) category = Categories.GENERAL
        }
        OutlinedTextField(
            amount, { amount = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(stringResource(R.string.amount)) },
            suffix = { Text(LocalCurrency.current) },
            textStyle = MaterialTheme.typography.headlineSmall,
            isError = amount.isNotBlank() && minor == null,
            supportingText = if (amount.isNotBlank() && minor == null) {
                { Text(stringResource(R.string.amount_error)) }
            } else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
        Labeled(stringResource(R.string.category)) {
            val custom = remember(list, type) {
                list.filter { it.type == type && it.category !in Categories.builtIn }.map { it.category }.distinct()
            }
            ChipRow(
                (categoriesFor(type) + custom + category).distinct(), category, { categoryName(it) },
                trailing = { AssistChip({ askCategory = true }, { Text(stringResource(R.string.category_new)) }) },
            ) { category = it }
        }
        OutlinedTextField(
            note, { note = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.note)) }, maxLines = 4,
        )
        Labeled(stringResource(R.string.date_time)) { DateTimeFields(time) { time = it } }
        // Avtomatik yaranmış əməliyyatın öz təkrarı olmur
        if (old?.parentId == null) Labeled(stringResource(R.string.repeat)) {
            ChipRow(Repeat.entries, repeat, { repeatName(it) }) { repeat = it }
            if (repeat != Repeat.NONE) Text(
                stringResource(R.string.repeat_hint), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Labeled(stringResource(R.string.receipt)) { ReceiptField(vm, receipt) { receipt = it } }
    }

    if (askCategory) TextDialog(
        stringResource(R.string.category_new), stringResource(R.string.category), onDismiss = { askCategory = false },
    ) { if (it.isNotBlank()) category = it.trim() }
}

private fun categoriesFor(type: TxnType) = if (type == TxnType.INCOME) Categories.income else Categories.expense

@Composable
private fun TypeSwitch(type: TxnType, onChange: (TxnType) -> Unit) {
    val options = listOf(TxnType.EXPENSE to R.string.expense, TxnType.INCOME to R.string.income)
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, (value, label) ->
            SegmentedButton(
                selected = value == type, onClick = { onChange(value) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
            ) { Text(stringResource(label)) }
        }
    }
}

/** Qəbz: qalereyadan seç və ya kamera ilə çək; toxunanda böyük açılır. */
@Composable
private fun ReceiptField(vm: MainViewModel, receipt: String, onChange: (String) -> Unit) {
    val context = LocalContext.current
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var preview by remember { mutableStateOf(false) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.importReceipt(uri, onChange)
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        cameraUri?.takeIf { taken }?.let { vm.importReceipt(it, onChange) }
    }
    if (receipt.isNotBlank()) {
        ReceiptImage(
            receipt, 800,
            Modifier.fillMaxWidth().height(160.dp).clip(MaterialTheme.shapes.medium).clickable { preview = true },
        )
        TextButton({ onChange("") }) { Text(stringResource(R.string.remove)) }
    } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(
            { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            Modifier.weight(1f),
        ) {
            Icon(Icons.Outlined.PhotoLibrary, null, Modifier.padding(end = 8.dp))
            Text(stringResource(R.string.gallery), maxLines = 1)
        }
        OutlinedButton({
            val uri = context.app.files.newCameraUri()
            cameraUri = uri
            try { camera.launch(uri) } catch (_: ActivityNotFoundException) { vm.message(R.string.no_camera) }
        }, Modifier.weight(1f)) {
            Icon(Icons.Outlined.PhotoCamera, null, Modifier.padding(end = 8.dp))
            Text(stringResource(R.string.camera), maxLines = 1)
        }
    }
    if (preview) Dialog({ preview = false }) {
        ReceiptImage(
            receipt, 1600, Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { preview = false },
            ContentScale.FillWidth,
        )
    }
}

/** Bir sətirlik mətn soruşan sadə pəncərə. */
@Composable
fun TextDialog(
    title: String,
    label: String,
    initial: String = "",
    keyboard: KeyboardType = KeyboardType.Text,
    valid: (String) -> Boolean = { true },
    onDismiss: () -> Unit,
    onDone: (String) -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                text, { text = it }, label = { Text(label) }, singleLine = true, isError = !valid(text),
                keyboardOptions = KeyboardOptions(keyboardType = keyboard),
            )
        },
        confirmButton = {
            TextButton({ onDone(text); onDismiss() }, enabled = valid(text)) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
