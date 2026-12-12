@file:OptIn(ExperimentalMaterial3Api::class)

package com.reminderyourfuture.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val format = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy  h:mm a")

class MainActivity : ComponentActivity() {
    private var refresh by mutableIntStateOf(0)
    private var adsReady by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        startAds(this) { adsReady = true }
        val store = Store(this)
        setContent {
            val colors = if (isSystemInDarkTheme()) darkColorScheme(primary = Color(0xFFA5B4FC))
            else lightColorScheme(primary = Color(0xFF4F46E5), background = Color(0xFFF5F5FF))
            MaterialTheme(colorScheme = colors) { App(store) }
        }
    }

    // Reminders may have fired while the app was in the background
    override fun onResume() {
        super.onResume()
        refresh++
        Store(this).all().forEach { setAlarm(this, it) }
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    @Composable
    private fun App(store: Store) {
        var editing by remember { mutableStateOf<Reminder?>(null) }
        var adding by remember { mutableStateOf(false) }
        var version by remember { mutableIntStateOf(0) }
        val items = remember(version, refresh) { store.all() }
        val open = adding || editing != null
        val close = { adding = false; editing = null }
        BackHandler(open) { close() }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(if (!open) "Reminder your future" else if (adding) "New reminder" else "Edit reminder") },
                    actions = {
                        if (!open && adsReady && privacyOptionsRequired(this@MainActivity)) {
                            TextButton({ showPrivacyOptions(this@MainActivity) }) { Text("Ad privacy") }
                        }
                    }
                )
            },
            // The banner sits below the content so it never covers a button
            bottomBar = { if (adsReady && !open) Banner(this@MainActivity, Modifier.navigationBarsPadding()) },
            floatingActionButton = { if (!open) ExtendedFloatingActionButton({ adding = true }) { Text("+ Add reminder") } }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()
                    .verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (open) {
                    Editor(editing) { r ->
                        val saved = r.copy(id = editing?.id ?: store.newId())
                        store.put(saved)
                        setAlarm(this@MainActivity, saved)
                        version++
                        close()
                    }
                } else {
                    if (!canBeExact(this@MainActivity)) {
                        key(refresh) {
                            OutlinedButton({
                                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
                            }, Modifier.fillMaxWidth()) { Text("Allow on-time alarms") }
                        }
                    }
                    if (items.isEmpty()) Empty()
                    val (done, upcoming) = items.partition { it.done }
                    upcoming.forEach { r ->
                        Item(r, { editing = r }, {
                            val next = r.next()
                            val updated = if (next == null) r.copy(done = true) else r.copy(due = next)
                            store.put(updated); setAlarm(this@MainActivity, updated); version++
                        }, { cancelAlarm(this@MainActivity, r.id); store.remove(r.id); version++ })
                    }
                    if (done.isNotEmpty()) Text("Done", style = MaterialTheme.typography.titleMedium)
                    done.forEach { r -> Item(r, { editing = r }, null, { store.remove(r.id); version++ }) }
                }
            }
        }
    }

    @Composable
    private fun Empty() {
        Column(Modifier.fillMaxWidth().padding(top = 80.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Bell(120.dp)
            Text("No reminders yet", style = MaterialTheme.typography.titleLarge)
            Text("Tap Add reminder to start.")
        }
    }

    @Composable
    private fun Item(r: Reminder, edit: () -> Unit, finish: (() -> Unit)?, delete: () -> Unit) {
        var confirm by remember { mutableStateOf(false) }
        ElevatedCard(onClick = edit, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Bell(44.dp)
                Column(Modifier.weight(1f)) {
                    Text(r.title, fontWeight = FontWeight.Bold)
                    if (r.note.isNotEmpty()) Text(r.note)
                    Text("${r.due.format(format)} - ${r.repeat.label}", style = MaterialTheme.typography.bodySmall)
                    Row {
                        if (finish != null) TextButton(finish) { Text("Done") }
                        TextButton({ confirm = true }) { Text("Delete") }
                    }
                }
            }
        }
        if (confirm) AlertDialog(
            onDismissRequest = { confirm = false }, title = { Text("Delete reminder?") }, text = { Text(r.title) },
            confirmButton = { TextButton({ confirm = false; delete() }) { Text("Delete") } },
            dismissButton = { TextButton({ confirm = false }) { Text("Cancel") } }
        )
    }

    @Composable
    private fun Editor(old: Reminder?, save: (Reminder) -> Unit) {
        val initial = remember { old?.due ?: LocalDateTime.now().plusHours(1).withSecond(0).withNano(0) }
        var title by remember { mutableStateOf(old?.title.orEmpty()) }
        var note by remember { mutableStateOf(old?.note.orEmpty()) }
        var date by remember { mutableStateOf(initial.toLocalDate()) }
        var time by remember { mutableStateOf(initial.toLocalTime()) }
        var repeat by remember { mutableStateOf(old?.repeat ?: Repeat.Never) }
        var pickDate by remember { mutableStateOf(false) }
        var pickTime by remember { mutableStateOf(false) }

        OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("What to remember") }, singleLine = true)
        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Note (optional)") })
        OutlinedButton({ pickDate = true }, Modifier.fillMaxWidth()) { Text(date.format(DateTimeFormatter.ofPattern("EEE, dd MMM yyyy"))) }
        OutlinedButton({ pickTime = true }, Modifier.fillMaxWidth()) { Text(time.format(DateTimeFormatter.ofPattern("h:mm a"))) }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Repeat.entries.forEach { FilterChip(repeat == it, { repeat = it }, { Text(it.label) }) }
        }
        Button({
            val at = LocalDateTime.of(date, time)
            when {
                title.isBlank() -> toast("Enter what to remember")
                !at.isAfter(LocalDateTime.now()) -> toast("Choose a time in the future")
                else -> {
                    // Keep the first date of a repeat unless the date or time was changed
                    val start = if (old != null && at == old.due && repeat == old.repeat) old.start else at
                    save(Reminder(0, title.trim(), note.trim(), start, repeat, at))
                }
            }
        }, Modifier.fillMaxWidth().height(50.dp)) { Text("Save") }

        if (pickDate) {
            val state = rememberDatePickerState(initialSelectedDateMillis = date.toEpochDay() * 86_400_000L)
            DatePickerDialog(
                onDismissRequest = { pickDate = false },
                confirmButton = {
                    TextButton({
                        state.selectedDateMillis?.let { date = LocalDate.ofEpochDay(it / 86_400_000L) }
                        pickDate = false
                    }) { Text("OK") }
                }
            ) { DatePicker(state) }
        }
        if (pickTime) {
            val state = rememberTimePickerState(time.hour, time.minute, false)
            AlertDialog(
                onDismissRequest = { pickTime = false }, text = { TimePicker(state) },
                confirmButton = { TextButton({ time = LocalTime.of(state.hour, state.minute); pickTime = false }) { Text("OK") } }
            )
        }
    }
}

/** Original 3D-style bell. */
@Composable
private fun Bell(size: Dp) {
    val bell = remember { PathParser().parsePathString("M24 10c-7 0-11 5-11 12v7l-4 6h30l-4-6v-7c0-7-4-12-11-12zM20 37h8c0 5-8 5-8 0z").toPath() }
    Canvas(Modifier.size(size)) {
        scale(this.size.width / 48f, pivot = Offset.Zero) {
            val tile = Size(44f, 41f)
            val corner = CornerRadius(13f)
            drawOval(Color.Black.copy(alpha = 0.16f), Offset(6f, 43f), Size(36f, 5f))
            drawRoundRect(Color(0xFF3730A3), Offset(2f, 5f), tile, corner)
            drawRoundRect(Brush.linearGradient(listOf(Color(0xFFA5B4FC), Color(0xFF4F46E5)), Offset(2f, 1f), Offset(46f, 42f)), Offset(2f, 1f), tile, corner)
            drawRoundRect(Color.White.copy(alpha = 0.25f), Offset(6f, 3f), Size(36f, 14f), CornerRadius(9f))
            drawPath(bell, Color.White)
        }
    }
}
