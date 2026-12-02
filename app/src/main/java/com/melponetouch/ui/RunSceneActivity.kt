package com.melponetouch.ui

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.melponetouch.OneTouchApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Opened by a scene's home-screen icon. Shows a small card while the scene is sent, then closes.
 * Has no screen of its own; it floats over whatever was showing.
 */
class RunSceneActivity : ComponentActivity() {
    private var status by mutableStateOf("")
    private var problem by mutableStateOf(false)
    private var showOpenApp by mutableStateOf(false)

    private val enableBt = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (btOn()) run() else fail("Bluetooth is off.")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                // Tapping outside the card closes it; sending carries on in the background.
                Box(Modifier.fillMaxSize().clickable(MutableInteractionSource(), null) { finish() }, contentAlignment = Alignment.Center) {
                    Card(Modifier.padding(32.dp).widthIn(max = 360.dp)) {
                        Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(status, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                                color = if (problem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
                            if (showOpenApp) {
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = { startActivity(Intent(this@RunSceneActivity, MainActivity::class.java)); finish() }) { Text("Open Melpo One Touch") }
                            }
                        }
                    }
                }
            }
        }
        if (savedInstanceState == null) start()
    }

    private fun start() {
        val app = application as OneTouchApp
        val scene = app.store.scenes.value.firstOrNull { it.id == intent.getStringExtra(EXTRA_SCENE) }
        when {
            scene == null -> fail("This scene no longer exists.", openApp = true)
            app.store.key.value == null -> fail("Set up the mesh key first.", openApp = true)
            !hasPermission() -> fail("Melpo One Touch needs Bluetooth permission.", openApp = true)
            !btOn() -> { status = "Turning on Bluetooth…"; runCatching { enableBt.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }.onFailure { fail("Bluetooth is off.") } }
            else -> run()
        }
    }

    private fun run() {
        val app = application as OneTouchApp
        val scene = app.store.scenes.value.firstOrNull { it.id == intent.getStringExtra(EXTRA_SCENE) } ?: return fail("This scene no longer exists.")
        status = "Setting ${scene.name}…"
        lifecycleScope.launch {
            val ok = app.runner.run(scene, app.store.lights.value.map { it.id })
            if (ok) {
                status = "✓ ${scene.name}"
                delay(700)
                finish()
            } else {
                fail(app.transmitter.error.value ?: "Couldn't send to the lights. Check Bluetooth and try again.")
            }
        }
    }

    private fun fail(msg: String, openApp: Boolean = false) {
        status = msg; problem = true; showOpenApp = openApp
        if (!openApp) lifecycleScope.launch { delay(4000); finish() }
    }

    private fun btOn() = getSystemService(BluetoothManager::class.java)?.adapter?.isEnabled == true

    private fun hasPermission() = Build.VERSION.SDK_INT < 31 ||
        ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_ADVERTISE) == PackageManager.PERMISSION_GRANTED

    companion object {
        private const val EXTRA_SCENE = "scene"
        fun intent(ctx: Context, sceneId: String): Intent =
            Intent(ctx, RunSceneActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra(EXTRA_SCENE, sceneId)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
