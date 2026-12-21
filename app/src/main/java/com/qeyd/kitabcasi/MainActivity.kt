package com.qeyd.kitabcasi

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val am = getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!am.canScheduleExactAlarms()) {
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                        data = Uri.parse("package:$packageName")
                    })
                } catch (_: Exception) {}
            }
        }
        setContent {
            AppRoot()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot() {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("qeyd_store", Context.MODE_PRIVATE)
    var darkMode by remember { mutableStateOf(prefs.getBoolean("dark_mode", false)) }
    var pin by remember { mutableStateOf(prefs.getString("pin", "") ?: "") }
    val scope = rememberCoroutineScope()
    var updateInfo by remember { mutableStateOf<Pair<String, String>?>(null) }
    var updateStatus by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val res = fetchLatestRelease()
        if (res != null && res.first.trimStart('v') != APP_VERSION) {
            updateInfo = res
        }
    }
    var unlocked by remember { mutableStateOf(pin.isBlank()) }
    var showPinSet by remember { mutableStateOf(false) }
    MaterialTheme(colorScheme = if (darkMode) darkColorScheme() else lightColorScheme()) {
    Surface(modifier = Modifier.fillMaxSize()) {
    var screen by remember { mutableStateOf(0) } // 0 notifications, 1 finance
    var notifRefresh by remember { mutableStateOf(0) }
    var finRefresh by remember { mutableStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val notifs = Store.loadNotifs(context)
        val fins = Store.loadFin(context)
        val nArr = JSONArray(); notifs.forEach { nArr.put(it) }
        val fArr = JSONArray(); fins.forEach { fArr.put(it) }
        val json = JSONObject().apply {
            put("notifications", nArr)
            put("finance", fArr)
        }
        try {
            context.contentResolver.openOutputStream(uri)?.use { it.write(json.toString(2).toByteArray()) }
        } catch (_: Exception) {}
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        try {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: return@rememberLauncherForActivityResult
            val json = JSONObject(text)
            val nArr = json.optJSONArray("notifications")
            val nList = mutableListOf<JSONObject>()
            if (nArr != null) for (i in 0 until nArr.length()) nList.add(nArr.getJSONObject(i))
            Store.saveNotifs(context, nList)
            val fArr = json.optJSONArray("finance")
            val fList = mutableListOf<JSONObject>()
            if (fArr != null) for (i in 0 until fArr.length()) fList.add(fArr.getJSONObject(i))
            Store.saveFin(context, fList)
            notifRefresh++
            finRefresh++
        } catch (_: Exception) {}
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("QeydKitabcasi") },
                actions = {
                    IconButton(onClick = { menuOpen = true }) { Text("⋮") }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Ehtiyat nüsxəsi (ixrac)") }, onClick = {
                            menuOpen = false
                            exportLauncher.launch("qeyd_backup.json")
                        })
                        DropdownMenuItem(text = { Text("Bərpa (idxal)") }, onClick = {
                            menuOpen = false
                            importLauncher.launch(arrayOf("application/json", "text/plain"))
                        })
                        DropdownMenuItem(text = { Text(if (darkMode) "Açıq rejim" else "Qaranlıq rejim") }, onClick = {
                            menuOpen = false
                            darkMode = !darkMode
                            prefs.edit().putBoolean("dark_mode", darkMode).apply()
                        })
                        DropdownMenuItem(text = { Text("Yeniləmə yoxla") }, onClick = {
                            menuOpen = false
                            scope.launch {
                                updateStatus = "Yoxlanılır..."
                                val res = fetchLatestRelease()
                                updateStatus = ""
                                if (res == null) {
                                    updateStatus = "Yeniləmə tapılmadı və ya repo ayarlanmayıb"
                                } else if (res.first.trimStart('v') != APP_VERSION) {
                                    updateInfo = res
                                } else {
                                    updateStatus = "Tətbiq aktualdır"
                                }
                            }
                        })
                        DropdownMenuItem(text = { Text(if (pin.isBlank()) "PIN təyin et" else "PIN-i dəyiş/sil") }, onClick = {
                            menuOpen = false
                            showPinSet = true
                        })
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = screen == 0,
                    onClick = { screen = 0 },
                    icon = { Icon(Icons.Filled.Notifications, contentDescription = null) },
                    label = { Text("Xəbərdarlıq") }
                )
                NavigationBarItem(
                    selected = screen == 1,
                    onClick = { screen = 1 },
                    icon = { Icon(Icons.Filled.AttachMoney, contentDescription = null) },
                    label = { Text("Ödənişlər") }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (screen) {
                0 -> NotificationsScreen(context, notifRefresh) { notifRefresh++ }
                1 -> FinanceScreen(context, finRefresh) { finRefresh++ }
            }
        }
    }
    // Update dialog
    if (updateInfo != null) {
        val (tag, url) = updateInfo!!
        AlertDialog(
            onDismissRequest = { updateInfo = null },
            title = { Text("Yeni versiya: $tag") },
            text = { Text("Yeniləmə mövcuddur. Yükləmək istəyirsiniz?\n$url") },
            confirmButton = {
                TextButton(onClick = {
                    try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}
                    updateInfo = null
                }) { Text("Yüklə") }
            },
            dismissButton = { TextButton(onClick = { updateInfo = null }) { Text("Sonra") } }
        )
    }
    // PIN gate
    if (!unlocked) {
        var entered by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = {},
            title = { Text("PIN daxil edin") },
            text = { OutlinedTextField(value = entered, onValueChange = { entered = it }, label = { Text("PIN") }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.NumberPassword)) },
            confirmButton = {
                TextButton(onClick = {
                    if (entered == pin) unlocked = true
                }) { Text("OK") }
            }
        )
    }
    if (showPinSet) {
        var newPin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinSet = false },
            title = { Text("PIN təyin et (boş = sil)") },
            text = { OutlinedTextField(value = newPin, onValueChange = { newPin = it }, label = { Text("PIN") }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.NumberPassword)) },
            confirmButton = {
                TextButton(onClick = {
                    pin = newPin
                    prefs.edit().putString("pin", newPin).apply()
                    unlocked = newPin.isBlank()
                    showPinSet = false
                }) { Text("Saxla") }
            },
            dismissButton = { TextButton(onClick = { showPinSet = false }) { Text("Ləğv et") } }
        )
    }
    }
    }
}

// ---------- Storage helpers ----------
object Store {
    private const val PREF = "qeyd_store"
    private const val KEY_NOTIF = "notifications"
    private const val KEY_FIN = "finance"

    fun loadNotifs(ctx: Context): MutableList<JSONObject> {
        val s = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_NOTIF, "[]") ?: "[]"
        val arr = JSONArray(s)
        val list = mutableListOf<JSONObject>()
        for (i in 0 until arr.length()) list.add(arr.getJSONObject(i))
        return list
    }

    fun saveNotifs(ctx: Context, list: List<JSONObject>) {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_NOTIF, arr.toString()).apply()
    }

    fun loadFin(ctx: Context): MutableList<JSONObject> {
        val s = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString(KEY_FIN, "[]") ?: "[]"
        val arr = JSONArray(s)
        val list = mutableListOf<JSONObject>()
        for (i in 0 until arr.length()) list.add(arr.getJSONObject(i))
        return list
    }

    fun saveFin(ctx: Context, list: List<JSONObject>) {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_FIN, arr.toString()).apply()
    }
}

// ---------- Notifications ----------
@Composable
fun NotificationsScreen(context: Context, refresh: Int, onChange: () -> Unit) {
    val items = remember(refresh) { Store.loadNotifs(context) }
    var showAdd by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Filled.Add, contentDescription = null) }
        }
    ) { padding ->
        if (items.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text("Heç bir xəbərdarlıq yoxdur")
            }
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                items(items) { o ->
                    Card(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(o.optString("title", "Xəbərdarlıq"), style = MaterialTheme.typography.titleMedium)
                            Text("Vaxt: " + formatTime(o.optLong("time", 0L)))
                            Text("Təkrar: " + o.optString("repeat", "bir dəfə"))
                            Row {
                                TextButton(onClick = {
                                    cancelAlarm(context, o.optInt("id"))
                                    val l = Store.loadNotifs(context).filter { it.optInt("id") != o.optInt("id") }
                                    Store.saveNotifs(context, l)
                                    onChange()
                                }) { Text("Sil") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddNotificationDialog(context, onDismiss = { showAdd = false }, onSaved = {
            showAdd = false
            onChange()
        })
    }
}

@Composable
fun AddNotificationDialog(context: Context, onDismiss: () -> Unit, onSaved: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var hour by remember { mutableStateOf("8") }
    var minute by remember { mutableStateOf("0") }
    var repeat by remember { mutableStateOf("bir dəfə") }
    var soundUri by remember { mutableStateOf<Uri?>(null) }
    val soundPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            try { context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            soundUri = it
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yeni xəbərdarlıq") },
        text = {
            Column {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Başlıq") })
                Spacer(Modifier.height(8.dp))
                Row {
                    OutlinedTextField(value = hour, onValueChange = { hour = it }, label = { Text("Saat") }, modifier = Modifier.weight(1f), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number))
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(value = minute, onValueChange = { minute = it }, label = { Text("Dəqiqə") }, modifier = Modifier.weight(1f), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                Spacer(Modifier.height(8.dp))
                Text("Təkrar:")
                Row {
                    listOf("bir dəfə", "gündəlik", "həftəlik").forEach { r ->
                        FilterChip(selected = repeat == r, onClick = { repeat = r }, label = { Text(r) }, modifier = Modifier.padding(end = 4.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = { soundPicker.launch(arrayOf("audio/*")) }) { Text(if (soundUri == null) "Səs seç" else "Səs seçildi") }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val h = hour.toIntOrNull() ?: 8
                val m = minute.toIntOrNull() ?: 0
                val cal = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, h)
                    set(Calendar.MINUTE, m)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
                }
                val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
                val jo = JSONObject().apply {
                    put("id", id)
                    put("title", title.ifBlank { "Xəbərdarlıq" })
                    put("time", cal.timeInMillis)
                    put("repeat", repeat)
                    put("sound", soundUri?.toString() ?: "")
                }
                val list = Store.loadNotifs(context)
                list.add(jo)
                Store.saveNotifs(context, list)
                scheduleAlarm(context, id, cal.timeInMillis, jo.optString("title"), soundUri, repeat)
                onSaved()
            }) { Text("Saxla") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Ləğv et") } }
    )
}

fun scheduleAlarm(context: Context, id: Int, time: Long, title: String, sound: Uri?, repeat: String) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, AlarmReceiver::class.java).apply {
        putExtra("id", id)
        putExtra("title", title)
        putExtra("sound", sound?.toString())
    }
    val pi = PendingIntent.getBroadcast(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    val interval = when (repeat) {
        "gündəlik" -> AlarmManager.INTERVAL_DAY
        "həftəlik" -> AlarmManager.INTERVAL_DAY * 7
        else -> 0L
    }
    if (interval > 0) {
        am.setRepeating(AlarmManager.RTC_WAKEUP, time, interval, pi)
    } else {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
            // fall back to inexact alarm when permission missing
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, pi)
        } else {
            am.setExact(AlarmManager.RTC_WAKEUP, time, pi)
        }
    }
}

fun cancelAlarm(context: Context, id: Int) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, AlarmReceiver::class.java)
    val pi = PendingIntent.getBroadcast(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    am.cancel(pi)
}

fun formatTime(ms: Long): String {
    val sdf = SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault())
    return sdf.format(Date(ms))
}

// ---------- Finance ----------
@Composable
fun FinanceScreen(context: Context, refresh: Int, onChange: () -> Unit) {
    val items = remember(refresh) { Store.loadFin(context) }
    val prefs = context.getSharedPreferences("qeyd_store", Context.MODE_PRIVATE)
    var showAdd by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("hamısı") }
    var catFilter by remember { mutableStateOf("hamısı") }
    var query by remember { mutableStateOf("") }
    var budget by remember { mutableStateOf(prefs.getString("budget", "0") ?: "0") }
    var showBudget by remember { mutableStateOf(false) }

    val categories = listOf("hamısı", "Ümumi", "Qida", "Nəqliyyat", "Kommunal", "Əyləncə", "Sağlamlıq", "Digər")
    val filtered = remember(items, filter, catFilter, query) {
        items.filter { o ->
            (filter == "hamısı" || o.optString("period") == filter) &&
            (catFilter == "hamısı" || o.optString("category", "Ümumi") == catFilter) &&
            (query.isBlank() || o.optString("note").contains(query, ignoreCase = true) ||
                o.optString("category").contains(query, ignoreCase = true) ||
                o.optDouble("amount", 0.0).toString().contains(query))
        }
    }
    val income = filtered.filter { it.optString("type") == "gəlir" }.sumOf { it.optDouble("amount", 0.0) }
    val expense = filtered.filter { it.optString("type") == "xərc" }.sumOf { it.optDouble("amount", 0.0) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAdd = true }) { Icon(Icons.Filled.Add, contentDescription = null) }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            OutlinedTextField(value = query, onValueChange = { query = it }, label = { Text("Axtar") }, modifier = Modifier.fillMaxWidth().padding(8.dp))
            Row(modifier = Modifier.padding(8.dp)) {
                listOf("hamısı", "gündəlik", "həftəlik", "aylıq", "illik").forEach { p ->
                    FilterChip(selected = filter == p, onClick = { filter = p }, label = { Text(p) }, modifier = Modifier.padding(end = 4.dp))
                }
            }
            Row(modifier = Modifier.padding(8.dp)) {
                categories.forEach { c ->
                    FilterChip(selected = catFilter == c, onClick = { catFilter = c }, label = { Text(c) }, modifier = Modifier.padding(end = 4.dp))
                }
            }
            Row(modifier = Modifier.padding(8.dp)) {
                Text("Gəlir: ${"%.2f".format(income)}", modifier = Modifier.padding(end = 16.dp))
                Text("Xərc: ${"%.2f".format(expense)}")
            }
            Text("Balans: ${"%.2f".format(income - expense)}", modifier = Modifier.padding(8.dp))
            Row(modifier = Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Büdcə: ${budget}")
                TextButton(onClick = { showBudget = true }) { Text("Dəyiş") }
                if ((budget.toDoubleOrNull() ?: 0.0) > 0 && expense > (budget.toDoubleOrNull() ?: 0.0)) {
                    Text("  (Aşılıb!)", color = MaterialTheme.colorScheme.error)
                }
            }
            Text("Xərclər (kateqoriya):", modifier = Modifier.padding(8.dp))
            val byCat = filtered.filter { it.optString("type") == "xərc" }.groupBy { it.optString("category", "Ümumi") }.mapValues { e -> e.value.sumOf { it.optDouble("amount", 0.0) } }
            val maxCat = byCat.values.maxOrNull() ?: 1.0
            byCat.forEach { (c, v) ->
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(c, modifier = Modifier.width(100.dp))
                    Box(modifier = Modifier.weight(1f).height(16.dp)) {
                        Box(modifier = Modifier.fillMaxHeight().fillMaxWidth((v / maxCat).toFloat().coerceIn(0f, 1f)).background(MaterialTheme.colorScheme.error))
                    }
                    Text(" ${"%.2f".format(v)}", modifier = Modifier.padding(start = 4.dp))
                }
            }
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(filtered) { o ->
                    Card(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${o.optString("type")} - ${"%.2f".format(o.optDouble("amount", 0.0))}", style = MaterialTheme.typography.titleMedium)
                            Text("Dövr: ${o.optString("period")} | Kateqoriya: ${o.optString("category", "Ümumi")}")
                            if (o.optString("note").isNotBlank()) Text("Qeyd: ${o.optString("note")}")
                            if (o.optString("receipt").isNotBlank()) Text("Qəbz: əlavə edilib")
                            TextButton(onClick = {
                                val l = Store.loadFin(context).filter { it.optInt("id") != o.optInt("id") }
                                Store.saveFin(context, l)
                                onChange()
                            }) { Text("Sil") }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AddFinanceDialog(context, onDismiss = { showAdd = false }, onSaved = {
            showAdd = false
            onChange()
        })
    }
    if (showBudget) {
        var b by remember { mutableStateOf(budget) }
        AlertDialog(
            onDismissRequest = { showBudget = false },
            title = { Text("Büdcə təyin et") },
            text = { OutlinedTextField(value = b, onValueChange = { b = it }, label = { Text("Məbləğ") }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number)) },
            confirmButton = {
                TextButton(onClick = {
                    budget = b
                    prefs.edit().putString("budget", b).apply()
                    showBudget = false
                }) { Text("Saxla") }
            },
            dismissButton = { TextButton(onClick = { showBudget = false }) { Text("Ləğv et") } }
        )
    }
}

@Composable
fun AddFinanceDialog(context: Context, onDismiss: () -> Unit, onSaved: () -> Unit) {
    var amount by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("gəlir") }
    var period by remember { mutableStateOf("gündəlik") }
    var category by remember { mutableStateOf("Ümumi") }
    var note by remember { mutableStateOf("") }
    var receiptUri by remember { mutableStateOf<Uri?>(null) }
    var recurring by remember { mutableStateOf(false) }
    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            try { context.contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            receiptUri = it
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yeni əməliyyat") },
        text = {
            Column {
                OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Məbləğ") }, keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number))
                Spacer(Modifier.height(8.dp))
                Text("Növ:")
                Row {
                    listOf("gəlir", "xərc").forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t) }, modifier = Modifier.padding(end = 4.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Dövr:")
                Row {
                    listOf("gündəlik", "həftəlik", "aylıq", "illik").forEach { p ->
                        FilterChip(selected = period == p, onClick = { period = p }, label = { Text(p) }, modifier = Modifier.padding(end = 4.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Kateqoriya:")
                Row {
                    listOf("Ümumi", "Qida", "Nəqliyyat", "Kommunal", "Əyləncə", "Sağlamlıq", "Digər").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) }, modifier = Modifier.padding(end = 4.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Qeyd") })
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = recurring, onCheckedChange = { recurring = it })
                    Text("Təkrarlanan")
                }
                Spacer(Modifier.height(8.dp))
                Button(onClick = { receiptPicker.launch(arrayOf("image/*")) }) { Text(if (receiptUri == null) "Qəbz şəkli seç" else "Qəbz seçildi") }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val amt = amount.toDoubleOrNull() ?: 0.0
                val id = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
                val jo = JSONObject().apply {
                    put("id", id)
                    put("amount", amt)
                    put("type", type)
                    put("period", period)
                    put("category", category)
                    put("note", note)
                    put("receipt", receiptUri?.toString() ?: "")
                    put("recurring", recurring)
                    put("time", System.currentTimeMillis())
                }
                val list = Store.loadFin(context)
                list.add(jo)
                Store.saveFin(context, list)
                onSaved()
            }) { Text("Saxla") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Ləğv et") } }
    )
}

private const val APP_VERSION = "1.3"
private const val GITHUB_REPO = "vuqarnamazov/QeydKitabcasi"

suspend fun fetchLatestRelease(): Pair<String, String>? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    try {
        val url = java.net.URL("https://api.github.com/repos/$GITHUB_REPO/releases/latest")
        val conn = url.openConnection() as java.net.HttpURLConnection
        conn.requestMethod = "GET"
        conn.setRequestProperty("Accept", "application/vnd.github+json")
        conn.connectTimeout = 10000
        conn.readTimeout = 10000
        val text = conn.inputStream.bufferedReader().readText()
        val json = org.json.JSONObject(text)
        val tag = json.optString("tag_name")
        val assets = json.optJSONArray("assets")
        var downloadUrl = json.optString("html_url")
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                if (a.optString("name").endsWith(".apk")) {
                    downloadUrl = a.optString("browser_download_url")
                    break
                }
            }
        }
        if (tag.isBlank()) null else Pair(tag, downloadUrl)
    } catch (_: Exception) {
        null
    }
}
