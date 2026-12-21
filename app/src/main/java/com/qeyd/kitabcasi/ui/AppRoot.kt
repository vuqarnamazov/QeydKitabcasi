package com.qeyd.kitabcasi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qeyd.kitabcasi.R
import com.qeyd.kitabcasi.data.Settings
import com.qeyd.kitabcasi.domain.formatAmount
import com.qeyd.kitabcasi.ui.screens.DashboardScreen
import com.qeyd.kitabcasi.ui.screens.FinanceScreen
import com.qeyd.kitabcasi.ui.screens.LockScreen
import com.qeyd.kitabcasi.ui.screens.NoteEditor
import com.qeyd.kitabcasi.ui.screens.NotesScreen
import com.qeyd.kitabcasi.ui.screens.ReminderEditor
import com.qeyd.kitabcasi.ui.screens.RemindersScreen
import com.qeyd.kitabcasi.ui.screens.SettingsScreen
import com.qeyd.kitabcasi.ui.screens.TxnEditor
import kotlinx.coroutines.launch

enum class Tab(val title: Int, val icon: ImageVector) {
    DASHBOARD(R.string.tab_dashboard, Icons.Outlined.Dashboard),
    FINANCE(R.string.tab_finance, Icons.Outlined.Payments),
    NOTES(R.string.tab_notes, Icons.Outlined.EditNote),
    REMINDERS(R.string.tab_reminders, Icons.Outlined.Notifications),
    SETTINGS(R.string.tab_settings, Icons.Outlined.Settings),
}

/** Redaktə pəncərəsi: hansı növ və hansı id (0 = yeni). */
private const val NO_EDITOR = 0
private const val EDIT_REMINDER = 1
private const val EDIT_TXN = 2
private const val EDIT_NOTE = 3

/** Mesajlar həm siyahı, həm də forma ekranında görünür. */
val LocalSnackbar = staticCompositionLocalOf { SnackbarHostState() }

/** Kilid və əsas məzmun. Kilidlənəndə yarımçıq formanın məzmunu yadda qalır. */
@Composable
fun AppRoot(vm: MainViewModel, settings: Settings) {
    val locked by vm.locked.collectAsStateWithLifecycle()
    val holder = rememberSaveableStateHolder()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        if (locked) LockScreen(vm, settings)
        else holder.SaveableStateProvider("main") { MainContent(vm, settings) }
    }
}

@Composable
private fun MainContent(vm: MainViewModel, settings: Settings) {
    var editor by rememberSaveable { mutableIntStateOf(NO_EDITOR) }
    var editId by rememberSaveable { mutableLongStateOf(0L) }
    val holder = rememberSaveableStateHolder()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    fun close() { editor = NO_EDITOR }

    LaunchedEffect(Unit) {
        vm.messages.collect { msg ->
            val res = context.resources
            val text = if (msg.arg == null) res.getString(msg.text) else res.getString(
                msg.text,
                "${formatAmount(msg.arg, res.configuration.locales[0])} ${vm.settings.value.currency}",
            )
            val result = snackbar.showSnackbar(
                text,
                actionLabel = if (msg.action != null) res.getString(msg.actionLabel) else null,
                duration = if (msg.action != null) SnackbarDuration.Long else SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) msg.action?.invoke()
        }
    }
    LaunchedEffect(Unit) { vm.openTxn.collect { editId = it; editor = EDIT_TXN } }
    LaunchedEffect(Unit) { vm.openNote.collect { editId = it; editor = EDIT_NOTE } }

    CompositionLocalProvider(LocalSnackbar provides snackbar) {
        AnimatedContent(
            editor,
            transitionSpec = {
                if (targetState != NO_EDITOR) (slideInVertically { it / 6 } + fadeIn()) togetherWith fadeOut()
                else fadeIn() togetherWith (slideOutVertically { it / 6 } + fadeOut())
            },
            label = "editor",
        ) { current ->
            when (current) {
                EDIT_REMINDER -> ReminderEditor(vm, editId.toInt(), ::close)
                EDIT_TXN -> TxnEditor(vm, editId, ::close)
                EDIT_NOTE -> NoteEditor(vm, editId, ::close)
                // Siyahının yeri və filtrlər redaktədən qayıdanda itməsin
                else -> holder.SaveableStateProvider("tabs") {
                    Tabs(
                        vm, settings,
                        onReminder = { editId = it.toLong(); editor = EDIT_REMINDER },
                        onTxn = { editId = it; editor = EDIT_TXN },
                        onNote = { editId = it; editor = EDIT_NOTE },
                    )
                }
            }
        }
    }
    UpdateDialog(vm)
}

/** Dörd əsas ekran: barmaqla sağa-sola sürüşdürülür. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Tabs(
    vm: MainViewModel,
    settings: Settings,
    onReminder: (Int) -> Unit,
    onTxn: (Long) -> Unit,
    onNote: (Long) -> Unit,
) {
    val pager = rememberPagerState { Tab.entries.size }
    val tab = Tab.entries[pager.currentPage]
    val scope = rememberCoroutineScope()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val scanner = rememberPhotoSource(vm, vm::scanReceipt)
    fun open(target: Tab) { scope.launch { pager.animateScrollToPage(target.ordinal) } }

    BackHandler(tab != Tab.DASHBOARD) { open(Tab.DASHBOARD) }
    Scaffold(
        topBar = {
            Column {
                TopAppBar(title = {
                    Text(
                        stringResource(if (tab == Tab.DASHBOARD) R.string.app_title else tab.title),
                        fontWeight = FontWeight.SemiBold,
                    )
                })
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        },
        bottomBar = { SlidingNavBar(pager) },
        floatingActionButton = {
            AnimatedVisibility(tab != Tab.SETTINGS, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                AddButton(tab, { onReminder(0) }, { onTxn(0) }, { onNote(0) }, scanner.camera)
            }
        },
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { padding ->
        HorizontalPager(pager, Modifier.padding(padding).consumeWindowInsets(padding).fillMaxSize()) { page ->
            when (Tab.entries[page]) {
                Tab.DASHBOARD -> DashboardScreen(vm, settings, onReminder, onTxn, onNote, ::open)
                Tab.REMINDERS -> RemindersScreen(vm, onReminder)
                Tab.FINANCE -> FinanceScreen(vm, settings, scanner, onTxn)
                Tab.NOTES -> NotesScreen(vm, onNote)
                Tab.SETTINGS -> SettingsScreen(vm, settings)
            }
        }
    }
}

@Composable
private fun UpdateDialog(vm: MainViewModel) {
    val state by vm.update.collectAsStateWithLifecycle()
    when (val s = state) {
        is UpdateState.Available -> AlertDialog(
            onDismissRequest = vm::dismissUpdate,
            title = { Text(stringResource(R.string.update_title, s.release.version)) },
            text = {
                Text(
                    s.release.notes.ifBlank { stringResource(R.string.update_text) },
                    Modifier.heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                TextButton({ vm.downloadUpdate(s.release) }) { Text(stringResource(R.string.update_install)) }
            },
            dismissButton = { TextButton(vm::dismissUpdate) { Text(stringResource(R.string.later)) } },
        )
        is UpdateState.Downloading -> AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.update_downloading)) },
            text = { LinearProgressIndicator({ s.progress }, Modifier.fillMaxWidth()) },
            confirmButton = {},
        )
        else -> Unit
    }
}
