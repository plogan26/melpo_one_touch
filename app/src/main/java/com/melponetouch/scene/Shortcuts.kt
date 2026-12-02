package com.melponetouch.scene

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.melponetouch.data.Scene
import com.melponetouch.data.SceneMode
import com.melponetouch.ui.RunSceneActivity

/** Home-screen icons for scenes. */
object Shortcuts {
    private fun id(sceneId: String) = "scene_$sceneId"

    private fun build(ctx: Context, scene: Scene) = ShortcutInfoCompat.Builder(ctx, id(scene.id))
        .setShortLabel(scene.name.ifBlank { "Scene" }.take(25))
        .setLongLabel(scene.name.ifBlank { "Scene" })
        .setIcon(IconCompat.createWithAdaptiveBitmap(icon(scene)))
        .setIntent(RunSceneActivity.intent(ctx, scene.id))
        .build()

    fun canPin(ctx: Context) = ShortcutManagerCompat.isRequestPinShortcutSupported(ctx)

    /** Asks the launcher to add an icon for [scene]; the launcher shows its own confirmation. */
    fun pin(ctx: Context, scene: Scene): Boolean = canPin(ctx) && ShortcutManagerCompat.requestPinShortcut(ctx, build(ctx, scene), null)

    /** Keeps home-screen icons and the long-press menu in step with the saved scenes. */
    fun sync(ctx: Context, scenes: List<Scene>) = runCatching {
        val all = scenes.map { build(ctx, it) }
        ShortcutManagerCompat.updateShortcuts(ctx, all) // renames/recolours icons already on the home screen
        ShortcutManagerCompat.setDynamicShortcuts(ctx, all.take(ShortcutManagerCompat.getMaxShortcutCountPerActivity(ctx).coerceAtMost(4)))
    }

    fun deleted(ctx: Context, sceneId: String) = runCatching {
        ShortcutManagerCompat.removeDynamicShortcuts(ctx, listOf(id(sceneId)))
        ShortcutManagerCompat.disableShortcuts(ctx, listOf(id(sceneId)), "This scene was deleted")
    }

    /** Icon: a pie of the scene's colours on a dark tile. Off lights show as a dark slice. */
    fun icon(scene: Scene, size: Int = 216): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(0xFF1E1B24.toInt())
        val colours = scene.lights.values.filter { it.mode != SceneMode.SKIP }.map { s ->
            when {
                s.mode == SceneMode.OFF -> 0xFF3A3640.toInt()
                s.color.keep -> 0xFFFFD27A.toInt()
                s.color.r == 0 && s.color.g == 0 && s.color.b == 0 -> 0xFFFFF4E0.toInt()
                else -> android.graphics.Color.rgb(s.color.r, s.color.g, s.color.b)
            }
        }.distinct().take(6).ifEmpty { listOf(0xFF555555.toInt()) }
        // Adaptive icons keep the middle 66 of 108 units visible, so stay inside that circle.
        val r = size * 0.28f
        val oval = RectF(size / 2f - r, size / 2f - r, size / 2f + r, size / 2f + r)
        val sweep = 360f / colours.size
        colours.forEachIndexed { i, col -> p.color = col; c.drawArc(oval, -90f + i * sweep, sweep, true, p) }
        p.style = Paint.Style.STROKE; p.strokeWidth = size * 0.02f; p.color = 0xFFFFFFFF.toInt()
        c.drawOval(oval, p)
        return bmp
    }
}
