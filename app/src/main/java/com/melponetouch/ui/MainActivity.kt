package com.melponetouch.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.melponetouch.OneTouchApp
import com.melponetouch.ble.Target
import com.melponetouch.data.Light
import com.melponetouch.data.LightColor
import com.melponetouch.protocol.Fastcon
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** The app icon opens this: manage scenes, and the one-time setup. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as OneTouchApp
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize()) { Root(app) }
            }
        }
    }
}

private val neededPermissions: Array<String> =
    if (Build.VERSION.SDK_INT >= 31) arrayOf(Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
    else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

@Composable
private fun Root(app: OneTouchApp) {
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    LaunchedEffect(Unit) { permLauncher.launch(neededPermissions) }
    val needsSetup = app.store.key.value == null || app.store.lights.value.isEmpty()
    var tab by rememberSaveable { mutableIntStateOf(if (needsSetup) 1 else 0) }
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        TabRow(selectedTabIndex = tab) {
            listOf("Scenes", "Setup").forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) }
        }
        StatusBanner(app)
        Box(Modifier.weight(1f)) {
            if (tab == 0) ScenesTab(app) else SetupTab(app)
        }
    }
}

@Composable
private fun StatusBanner(app: OneTouchApp) {
    val ctx = LocalContext.current
    val error by app.transmitter.error.collectAsStateWithLifecycle()
    val key by app.store.key.collectAsStateWithLifecycle()
    val btOn = remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            btOn.value = ctx.getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true
            delay(1500)
        }
    }
    val msg = when {
        !btOn.value -> "Bluetooth is off."
        key == null -> "No mesh key yet. Set it on the Setup tab."
        else -> error
    } ?: return
    Card(Modifier.fillMaxWidth().padding(8.dp), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.errorContainer)) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(msg, Modifier.weight(1f))
            if (!btOn.value) {
                TextButton(onClick = { runCatching { ctx.startActivity(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) } }) { Text("Turn on") }
            } else if (key != null) {
                TextButton(onClick = { app.transmitter.reset() }) { Text("Retry") }
            }
        }
    }
}

// ------------------------------------------------------------------ Setup tab

@Composable
private fun SetupTab(app: OneTouchApp) {
    val key by app.store.key.collectAsStateWithLifecycle()
    val lights by app.store.lights.collectAsStateWithLifecycle()
    val tx by app.store.tx.collectAsStateWithLifecycle()
    val saved by app.store.savedColors.collectAsStateWithLifecycle()
    val sniffRunning by app.sniffer.running.collectAsStateWithLifecycle()
    val sniffed by app.sniffer.result.collectAsStateWithLifecycle()
    var keyText by remember(key) { mutableStateOf(key?.let { Fastcon.keyToString(it) } ?: "") }
    var sniffError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    DisposableEffect(Unit) { onDispose { app.sniffer.stop() } }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Section("1. Mesh key")
        Text("Your BRMesh app created an 8-character key that every one of your lights listens for. This app needs the same key.", style = MaterialTheme.typography.bodySmall)
        Text("Easiest: tap Start listening, then switch a light on and off with the BRMesh app on another phone or tablet.", style = MaterialTheme.typography.bodySmall)
        Button(onClick = { if (sniffRunning) app.sniffer.stop() else sniffError = app.sniffer.start() }) {
            Text(if (sniffRunning) "Stop listening" else "Start listening")
        }
        sniffError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (sniffRunning && sniffed == null) Text("Listening… nothing heard yet.")
        sniffed?.let { s ->
            Card {
                Column(Modifier.padding(12.dp)) {
                    Text("Heard key ${s.key} (${s.packets} packets)", fontFamily = FontFamily.Monospace)
                    if (s.lightIds.isNotEmpty()) Text("Light ids seen: ${s.lightIds.sorted().joinToString()}")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { Fastcon.parseKey(s.key)?.let { app.store.setKey(it) } }) { Text("Use this key") }
                        if (s.lightIds.isNotEmpty()) OutlinedButton(onClick = {
                            val have = app.store.lights.value
                            app.store.setLights(have + s.lightIds.filter { id -> have.none { it.id == id } }.map { Light(it, "Light $it") })
                        }) { Text("Add these lights") }
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(keyText, { keyText = it.trim() }, Modifier.weight(1f), label = { Text("Or type the key (8 hex digits)") },
                singleLine = true, isError = keyText.isNotEmpty() && Fastcon.parseKey(keyText) == null,
                textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace))
            Spacer(Modifier.width(8.dp))
            Button(onClick = { Fastcon.parseKey(keyText)?.let { app.store.setKey(it) } }, enabled = Fastcon.parseKey(keyText) != null) { Text("Save") }
        }
        if (key != null) Text("Saved key: ${Fastcon.keyToString(key!!)}", fontFamily = FontFamily.Monospace)
        SelectionContainer {
            Text("Other way: enable USB debugging on the phone with BRMesh, run  adb logcat | grep -i jyq_helper  on a computer, toggle a light, and copy the 8 characters after \"key:\".",
                style = MaterialTheme.typography.bodySmall)
        }

        Section("2. Lights")
        Text("Lights are numbered 1, 2, 3… in the order you added them in BRMesh. Use Identify to see which is which, then name them.", style = MaterialTheme.typography.bodySmall)
        lights.forEach { l ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                var name by remember(l) { mutableStateOf(l.name) }
                Text("id ${l.id}", Modifier.width(48.dp))
                OutlinedTextField(name, { name = it }, Modifier.weight(1f), singleLine = true)
                TextButton(onClick = { app.store.setLights(lights.map { if (it.id == l.id) it.copy(name = name.trim().ifEmpty { l.name }) else it }) }, enabled = name != l.name) { Text("Rename") }
                TextButton(onClick = {
                    scope.launch {
                        val t = Target.Light(l.id)
                        repeat(3) { app.transmitter.send(t, Fastcon.lightOff()); delay(400); app.transmitter.send(t, LightColor.ARC.at(1f)); delay(400) }
                    }
                }) { Text("Identify") }
                TextButton(onClick = { app.store.setLights(lights.filter { it.id != l.id }) }) { Text("Remove") }
            }
        }
        var newId by remember { mutableStateOf("") }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(newId, { newId = it.filter(Char::isDigit).take(3) }, Modifier.width(120.dp), label = { Text("Light id") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Spacer(Modifier.width(8.dp))
            val id = newId.toIntOrNull()
            Button(onClick = { app.store.setLights(lights + Light(id!!, "Light $id")); newId = "" },
                enabled = id != null && id in 1..255 && lights.none { it.id == id }) { Text("Add") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(onClick = {
                val have = lights.map { it.id }.toSet()
                app.store.setLights(lights + (1..4).filter { it !in have }.map { Light(it, "Light $it") })
            }) { Text("Add 1–4") }
        }
        DangerButton("Remove all lights", "Remove all ${lights.size} lights from this app? (They stay paired in BRMesh.)", enabled = lights.isNotEmpty()) {
            app.store.setLights(emptyList())
        }

        Section("Saved colours")
        Text(if (saved.isEmpty()) "No saved colours. Use Save in the colour wheel to add some." else "${saved.size} saved: " + saved.joinToString { it.label },
            style = MaterialTheme.typography.bodySmall)
        DangerButton("Remove all saved colours", "Delete all ${saved.size} saved custom colours?", enabled = saved.isNotEmpty()) {
            app.store.setSavedColors(emptyList())
        }

        Section("Sending")
        LabeledSlider("Send time per command", tx.holdMs.toFloat(), 60f..2000f, { "${it.roundToInt()} ms" }) { v ->
            app.store.setTx(tx.copy(holdMs = v.roundToInt()))
        }
        Text("Raise it if lights sometimes miss a scene.", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(24.dp))
    }
}

// ------------------------------------------------------------------ shared widgets

@Composable
internal fun Section(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
}

@Composable
internal fun LabeledSlider(
    label: String, value: Float, range: ClosedFloatingPointRange<Float>, format: (Float) -> String,
    steps: Int = 0, onChange: (Float) -> Unit,
) {
    Column {
        Row { Text(label, Modifier.weight(1f)); Text(format(value)) }
        Slider(value.coerceIn(range), onChange, valueRange = range, steps = steps)
    }
}

/** A red outlined button that asks for confirmation before doing something destructive. */
@Composable
internal fun DangerButton(label: String, question: String, enabled: Boolean = true, action: () -> Unit) {
    var ask by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { ask = true }, enabled = enabled,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(label) }
    if (ask) AlertDialog(
        onDismissRequest = { ask = false },
        text = { Text(question) },
        confirmButton = { TextButton(onClick = { action(); ask = false }) { Text("Remove", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { ask = false }) { Text("Cancel") } },
    )
}
