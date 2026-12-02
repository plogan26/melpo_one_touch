package com.melponetouch.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.melponetouch.OneTouchApp
import com.melponetouch.data.Light
import com.melponetouch.data.Scene
import com.melponetouch.data.SceneLight
import com.melponetouch.data.SceneMode
import com.melponetouch.scene.Shortcuts
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun ScenesTab(app: OneTouchApp) {
    val ctx = LocalContext.current
    val scenes by app.store.scenes.collectAsStateWithLifecycle()
    // Keep home-screen icons and the long-press menu up to date.
    LaunchedEffect(scenes) { Shortcuts.sync(ctx, scenes) }
    var editing by remember { mutableStateOf<Scene?>(null) }
    val draft = editing
    if (draft != null) SceneEditor(app, draft) { editing = null }
    else SceneList(app, onEdit = { editing = it }, onNew = { editing = Scene(UUID.randomUUID().toString(), "", emptyMap()) })
}

@Composable
private fun SceneList(app: OneTouchApp, onEdit: (Scene) -> Unit, onNew: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val scenes by app.store.scenes.collectAsStateWithLifecycle()
    val lights by app.store.lights.collectAsStateWithLifecycle()
    var notes by remember { mutableStateOf(mapOf<String, String>()) }
    fun note(id: String, msg: String) { notes = notes + (id to msg) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Each scene can have its own icon on your home screen: tap it and the lights are set, with no app to open. " +
            "Long-pressing the Melpo One Touch icon also lists your first scenes.", style = MaterialTheme.typography.bodySmall)
        if (lights.isEmpty()) Text("Add your lights on the Setup tab first.", color = MaterialTheme.colorScheme.error)
        scenes.forEach { s ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(Shortcuts.icon(s, 144).asImageBitmap(), null, Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(summary(s, lights), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            note(s.id, "Sending…")
                            scope.launch { note(s.id, if (app.runner.run(s, lights.map { it.id })) "✓ Sent" else "Couldn't send. Check Bluetooth.") }
                        }) { Text("Run") }
                        OutlinedButton(onClick = {
                            note(s.id, when {
                                !Shortcuts.canPin(ctx) -> "Your home screen doesn't let apps add icons. Long-press the Melpo One Touch icon to find this scene instead."
                                Shortcuts.pin(ctx, s) -> "Confirm on the pop-up to add the icon."
                                else -> "Couldn't add the icon."
                            })
                        }) { Text("Add to home screen") }
                        TextButton(onClick = { onEdit(s) }) { Text("Edit") }
                    }
                    notes[s.id]?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        Button(onClick = onNew, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("+ New scene") }
    }
}

private fun summary(s: Scene, lights: List<Light>): String {
    val names = lights.associate { it.id to it.name }
    val parts = s.lights.filter { it.key in names && it.value.mode != SceneMode.SKIP }.toSortedMap().map { (id, l) ->
        val what = when {
            l.mode == SceneMode.OFF -> "off"
            l.color.isCustom -> "custom ${(l.brightness * 100).roundToInt()}%"
            else -> "${l.color.label.lowercase()} ${(l.brightness * 100).roundToInt()}%"
        }
        "${names[id]}: $what"
    }
    return parts.joinToString(" · ").ifEmpty { "No lights set" }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SceneEditor(app: OneTouchApp, initial: Scene, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val lights by app.store.lights.collectAsStateWithLifecycle()
    var s by remember { mutableStateOf(initial) }
    var testNote by remember { mutableStateOf<String?>(null) }
    val isNew = app.store.scenes.value.none { it.id == initial.id }
    val known = lights.map { it.id }
    val canSave = s.name.isNotBlank() && s.active(known).isNotEmpty()

    fun light(id: Int) = s.lights[id] ?: SceneLight()
    fun setLight(id: Int, f: (SceneLight) -> SceneLight) { s = s.copy(lights = s.lights + (id to f(light(id)))) }

    fun save() {
        val clean = s.copy(name = s.name.trim())
        val list = app.store.scenes.value
        app.store.setScenes(if (isNew) list + clean else list.map { if (it.id == clean.id) clean else it })
        onDone()
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (isNew) "New scene" else "Edit scene", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
            TextButton(onClick = onDone) { Text("Cancel") }
            Button(onClick = { save() }, enabled = canSave) { Text("Save") }
        }
        OutlinedTextField(s.name, { s = s.copy(name = it.take(25)) }, Modifier.fillMaxWidth(), label = { Text("Scene name (shown under the icon)") }, singleLine = true)

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("All lights:", style = MaterialTheme.typography.bodyMedium)
            SceneMode.entries.forEach { m ->
                AssistChip(onClick = { lights.forEach { l -> setLight(l.id) { it.copy(mode = m) } } }, label = { Text(m.label) })
            }
        }
        Text("Leave = the scene doesn't touch that light.", style = MaterialTheme.typography.bodySmall)
        if (lights.isEmpty()) Text("Add your lights on the Setup tab first.", color = MaterialTheme.colorScheme.error)

        lights.forEach { l ->
            val cur = light(l.id)
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(l.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        SceneMode.entries.forEach { m ->
                            FilterChip(selected = cur.mode == m, onClick = { setLight(l.id) { it.copy(mode = m) } }, label = { Text(m.label) },
                                modifier = Modifier.padding(start = 6.dp))
                        }
                    }
                    if (cur.mode == SceneMode.ON) {
                        ColorChips(cur.color) { c -> setLight(l.id) { it.copy(color = c) } }
                        LabeledSlider("Brightness", cur.brightness, 0.01f..1f, { "${(it * 100).roundToInt()}%" }) { v -> setLight(l.id) { it.copy(brightness = v) } }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = {
                testNote = "Sending…"
                scope.launch { testNote = if (app.runner.run(s, known, rounds = 1)) "✓ Sent. Check the lights." else "Couldn't send. Check Bluetooth." }
            }, enabled = s.active(known).isNotEmpty()) { Text("Test") }
            Button(onClick = { save() }, enabled = canSave) { Text("Save scene") }
            if (!isNew) DangerButton("Delete", "Delete the scene \"${s.name}\"? Its home-screen icon will stop working.") {
                app.store.setScenes(app.store.scenes.value.filter { it.id != s.id })
                Shortcuts.deleted(ctx, s.id)
                onDone()
            }
        }
        testNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        if (!canSave) Text("Give the scene a name and set at least one light to On or Off to save it.", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(24.dp))
    }
}
