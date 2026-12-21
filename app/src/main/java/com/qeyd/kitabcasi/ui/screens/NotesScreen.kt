package com.qeyd.kitabcasi.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qeyd.kitabcasi.R
import com.qeyd.kitabcasi.data.Note
import com.qeyd.kitabcasi.ui.cardBorder
import com.qeyd.kitabcasi.ui.EmptyState
import com.qeyd.kitabcasi.ui.GlowButton
import com.qeyd.kitabcasi.ui.Loading
import com.qeyd.kitabcasi.ui.NeonViolet
import com.qeyd.kitabcasi.ui.Waveform
import com.qeyd.kitabcasi.ui.tabular
import com.qeyd.kitabcasi.ui.MainViewModel
import com.qeyd.kitabcasi.ui.dateText
import com.qeyd.kitabcasi.ui.rememberVoiceInput
import com.qeyd.kitabcasi.ui.timeText

/** Gündəlik qeydlər: 2 sütunlu kartlar, uzunluğa görə hündürlük. */
@Composable
fun NotesScreen(vm: MainViewModel, onEdit: (Long) -> Unit) {
    val all = vm.notes.collectAsStateWithLifecycle().value ?: return Loading()
    var query by rememberSaveable { mutableStateOf("") }
    val voice = rememberVoiceInput(vm, R.string.voice_note_prompt, vm::voiceNote)
    val shown = all.filter { query.isBlank() || it.title.contains(query, true) || it.text.contains(query, true) }

    LazyVerticalStaggeredGrid(
        StaggeredGridCells.Fixed(2), Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        verticalItemSpacing = 10.dp, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(span = StaggeredGridItemSpan.FullLine) {
            OutlinedTextField(
                query, { query = it }, Modifier.fillMaxWidth().padding(top = 8.dp), singleLine = true,
                shape = MaterialTheme.shapes.medium, placeholder = { Text(stringResource(R.string.search_notes)) },
                leadingIcon = { Icon(Icons.Outlined.Search, null) },
            )
        }
        item(span = StaggeredGridItemSpan.FullLine) {
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                GlowButton(stringResource(R.string.voice_note), Modifier.weight(1f), Icons.Outlined.Mic, onClick = voice)
                GlowButton(stringResource(R.string.new_note), Modifier.weight(1f), Icons.Outlined.EditNote) { onEdit(0) }
            }
        }
        if (all.isEmpty()) item(span = StaggeredGridItemSpan.FullLine) {
            EmptyState(Icons.Outlined.EditNote, stringResource(R.string.empty_notes), stringResource(R.string.empty_notes_hint))
        } else if (shown.isEmpty()) item(span = StaggeredGridItemSpan.FullLine) { NothingFound() }
        items(shown, key = { it.id }) { NoteCard(it, maxLines = 8) { onEdit(it.id) } }
    }
}

@Composable
fun NoteCard(note: Note, modifier: Modifier = Modifier, maxLines: Int = 3, onClick: () -> Unit) = Card(
    modifier.fillMaxWidth().clickable(onClick = onClick),
    colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow),
    border = cardBorder(),
) {
    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (note.voiceMs > 0) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Mic, null, Modifier.size(16.dp), NeonViolet)
            Waveform(note.id, Modifier.weight(1f).height(22.dp))
            val sec = note.voiceMs / 1000
            Text(
                "%02d:%02d".format(sec / 60, sec % 60), style = MaterialTheme.typography.labelSmall.tabular,
                color = NeonViolet,
            )
        }
        if (note.title.isNotBlank()) Text(
            note.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
        )
        if (note.text.isNotBlank()) Text(
            note.text, style = MaterialTheme.typography.bodyMedium, maxLines = maxLines, overflow = TextOverflow.Ellipsis,
        )
        Text(
            "${dateText(note.updated, "dMMM")} · ${timeText(note.updated)}",
            style = MaterialTheme.typography.labelSmall.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Qeydin yazılması və dəyişdirilməsi. Mikrofon deyilən mətni sona əlavə edir. */
@Composable
fun NoteEditor(vm: MainViewModel, id: Long, onClose: () -> Unit) {
    val list = vm.notes.collectAsStateWithLifecycle().value ?: return Loading()
    val old = remember(id) { list.firstOrNull { it.id == id } }
    val busy by vm.busy.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf(old?.title.orEmpty()) }
    var text by rememberSaveable { mutableStateOf(old?.text.orEmpty()) }
    val voice = rememberVoiceInput(vm, R.string.voice_note_prompt) { spoken, _ ->
        text = if (text.isBlank()) spoken else "${text.trimEnd()} $spoken"
    }
    BackHandler(onBack = onClose)
    EditorFrame(
        title = stringResource(if (old == null) R.string.new_note else R.string.edit_note),
        busy = busy, canSave = title.isNotBlank() || text.isNotBlank(), onClose = onClose,
        onDelete = old?.let { { vm.deleteNote(it); onClose() } },
        onSave = {
            val now = System.currentTimeMillis()
            vm.saveNote(Note(old?.id ?: 0, title.trim(), text.trim(), old?.time ?: now, now, old?.voiceMs ?: 0))
            onClose()
        },
    ) {
        OutlinedTextField(
            title, { title = it }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text(stringResource(R.string.title)) },
        )
        OutlinedTextField(
            text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 200.dp),
            label = { Text(stringResource(R.string.note_text)) },
        )
        Box { GlowButton(stringResource(R.string.voice_add), icon = Icons.Outlined.Mic, onClick = voice) }
    }
}
