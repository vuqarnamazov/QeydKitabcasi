package com.qeyd.kitabcasi.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import com.qeyd.kitabcasi.ui.screens.DashboardScreen
import com.qeyd.kitabcasi.ui.screens.FinanceScreen
import com.qeyd.kitabcasi.ui.screens.LockScreen
import com.qeyd.kitabcasi.ui.screens.ReminderEditor
import com.qeyd.kitabcasi.ui.screens.RemindersScreen
import com.qeyd.kitabcasi.ui.screens.SettingsScreen
import com.qeyd.kitabcasi.ui.screens.TxnEditor

enum class Tab(val title: Int, val icon: ImageVector) {
    DASHBOARD(R.string.tab_dashboard, Icons.Outlined.Dashboard),
    REMINDERS(R.string.tab_reminders, Icons.Outlined.Notifications),
    FINANCE(R.string.tab_finance, Icons.Outlined.Payments),
    SETTINGS(R.string.tab_settings, Icons.Outlined.Settings),
}

/** Redaktə pəncərəsi: hansı növ və hansı id (0 = yeni). */
private const val NO_EDITOR = 0
private const val EDIT_REMINDER = 1
private const val EDIT_TXN = 2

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
            val result = snackbar.showSnackbar(
                context.getString(msg.text),
                actionLabel = if (msg.undo != null) context.getString(R.string.undo) else null,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) msg.undo?.invoke()
        }
    }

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
                // Siyahının yeri və filtrlər redaktədən qayıdanda itməsin
                else -> holder.SaveableStateProvider("tabs") {
                    Tabs(
                        vm, settings,
                        onReminder = { editId = it.toLong(); editor = EDIT_REMINDER },
                        onTxn = { editId = it; editor = EDIT_TXN },
                    )
                }
            }
        }
    }
    UpdateDialog(vm)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Tabs(vm: MainViewModel, settings: Settings, onReminder: (Int) -> Unit, onTxn: (Long) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(Tab.DASHBOARD) }
    val holder = rememberSaveableStateHolder()
    val busy by vm.busy.collectAsStateWithLifecycle()

    BackHandler(tab != Tab.DASHBOARD) { tab = Tab.DASHBOARD }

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
        bottomBar = {
            NavigationBar {
                Tab.entries.forEach {
                    NavigationBarItem(
                        selected = it == tab, onClick = { tab = it },
                        icon = { Icon(it.icon, null) },
                        label = { Text(stringResource(it.title), maxLines = 1) },
                    )
                }
            }
        },
        floatingActionButton = {
            AnimatedVisibility(tab != Tab.SETTINGS, enter = scaleIn() + fadeIn(), exit = scaleOut() + fadeOut()) {
                AddButton(tab, { onReminder(0) }, { onTxn(0) })
            }
        },
        snackbarHost = { SnackbarHost(LocalSnackbar.current) },
    ) { padding ->
        AnimatedContent(
            tab,
            Modifier.padding(padding).consumeWindowInsets(padding),
            transitionSpec = {
                val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                (slideInHorizontally { dir * it / 8 } + fadeIn()) togetherWith
                    (slideOutHorizontally { -dir * it / 8 } + fadeOut())
            },
            label = "tab",
        ) { current ->
            holder.SaveableStateProvider(current.name) {
                when (current) {
                    Tab.DASHBOARD -> DashboardScreen(vm, settings, onReminder, onTxn) { tab = it }
                    Tab.REMINDERS -> RemindersScreen(vm, onReminder)
                    Tab.FINANCE -> FinanceScreen(vm, settings, onTxn)
                    Tab.SETTINGS -> SettingsScreen(vm, settings)
                }
            }
        }
    }
}

/** "+" düyməsi. Xülasədə nə əlavə edəcəyini soruşur, digər ekranlarda birbaşa açır. */
@Composable
private fun AddButton(tab: Tab, onReminder: () -> Unit, onTxn: () -> Unit) = Box {
    var menu by remember { mutableStateOf(false) }
    FloatingActionButton(onClick = {
        when (tab) {
            Tab.REMINDERS -> onReminder()
            Tab.FINANCE -> onTxn()
            else -> menu = true
        }
    }) { Icon(Icons.Filled.Add, stringResource(R.string.add)) }
    DropdownMenu(menu, { menu = false }) {
        DropdownMenuItem(
            { Text(stringResource(R.string.new_txn)) }, { menu = false; onTxn() },
            leadingIcon = { Icon(Tab.FINANCE.icon, null) },
        )
        DropdownMenuItem(
            { Text(stringResource(R.string.new_reminder)) }, { menu = false; onReminder() },
            leadingIcon = { Icon(Tab.REMINDERS.icon, null) },
        )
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
