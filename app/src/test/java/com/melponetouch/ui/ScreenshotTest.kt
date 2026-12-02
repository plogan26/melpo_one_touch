package com.melponetouch.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.melponetouch.OneTouchApp
import com.melponetouch.data.*
import com.melponetouch.scene.Shortcuts
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Renders screens to PNGs in build/screenshots so they can be looked at without a device. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w600dp-h1200dp-xhdpi")
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val app get() = ApplicationProvider.getApplicationContext<OneTouchApp>()
    private val dir = File("build/screenshots").apply { mkdirs() }

    private fun seed() {
        app.store.setLights(listOf(Light(1, "Porch"), Light(2, "Garage"), Light(3, "Tree"), Light(4, "Fence")))
        val orange = LightColor.presets.first { it.label == "Orange" }
        val purple = LightColor.presets.first { it.label == "Purple" }
        app.store.setScenes(listOf(
            Scene("a", "Halloween", mapOf(1 to SceneLight(SceneMode.ON, orange, 0.8f), 2 to SceneLight(SceneMode.ON, purple, 1f), 3 to SceneLight(SceneMode.OFF))),
            Scene("b", "Porch warm", mapOf(1 to SceneLight(SceneMode.ON, LightColor.WHITE, 0.6f))),
            Scene("c", "All off", (1..4).associateWith { SceneLight(SceneMode.OFF) }),
        ))
    }

    private fun shot(name: String, content: @Composable () -> Unit, before: () -> Unit = {}) {
        rule.setContent { MaterialTheme(colorScheme = darkColorScheme()) { Surface(Modifier.fillMaxSize()) { content() } } }
        before()
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bmp))
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun sceneList() { seed(); shot("scenes", { ScenesTab(app) }) }

    @Test fun sceneEditor() {
        seed()
        shot("scene_editor", { ScenesTab(app) }) { rule.onAllNodesWithText("Edit")[0].performClick() }
    }

    @Test fun shortcutIcon() {
        seed()
        File(dir, "icon_halloween.png").outputStream().use { Shortcuts.icon(app.store.scenes.value[0]).compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
