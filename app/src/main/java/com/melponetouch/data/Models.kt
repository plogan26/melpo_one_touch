package com.melponetouch.data

import com.melponetouch.protocol.Fastcon
import org.json.JSONObject

/**
 * A colour as the lights understand it: RGB channels (0-255) plus white LEDs.
 * On these lights only white = 7f/7f (both white channels at 127) has been seen to work.
 * [keep] sends brightness only, so the light keeps whatever colour it already has.
 */
data class LightColor(
    val label: String,
    val r: Int, val g: Int, val b: Int,
    val warm: Int = 0, val cold: Int = 0,
    val keep: Boolean = false,
) {
    fun at(brightness: Float): IntArray =
        if (keep) Fastcon.lightBrightness(brightness) else Fastcon.lightOn(brightness, r, g, b, warm, cold)

    val isCustom get() = label == CUSTOM

    fun toJson(): JSONObject = JSONObject().put("label", label).put("r", r).put("g", g).put("b", b)
        .put("warm", warm).put("cold", cold).put("keep", keep)

    companion object {
        const val CUSTOM = "Custom"
        val KEEP = LightColor("Keep current colour", 0, 0, 0, keep = true)
        val WHITE = LightColor("White", 0, 0, 0, 127, 127)
        val ARC = LightColor("Arc blue", 110, 150, 255)
        val presets = listOf(
            KEEP, WHITE, ARC,
            LightColor("Blue", 0, 0, 255),
            LightColor("Cyan", 0, 255, 255),
            LightColor("Purple", 150, 0, 255),
            LightColor("Red", 255, 0, 0),
            LightColor("Orange", 255, 70, 0),
            LightColor("Yellow", 255, 170, 0),
            LightColor("Green", 0, 255, 0),
        )

        fun custom(r: Int, g: Int, b: Int) = LightColor(CUSTOM, r, g, b)

        fun fromJson(o: JSONObject?, default: LightColor): LightColor = o?.let {
            runCatching {
                LightColor(it.getString("label"), it.getInt("r"), it.getInt("g"), it.getInt("b"),
                    it.optInt("warm"), it.optInt("cold"), it.optBoolean("keep"))
            }.getOrNull()
        } ?: default
    }
}

data class Light(val id: Int, val name: String)

data class TxSettings(
    /** How long each command is broadcast before the next one may use that advertiser (ms). */
    val holdMs: Int = 150,
    /** How many advertisers to run in parallel (phones support 1 to ~4). */
    val parallel: Int = 3,
)

/** What one light does when a scene runs. */
enum class SceneMode(val label: String) { SKIP("Leave"), ON("On"), OFF("Off") }

data class SceneLight(
    val mode: SceneMode = SceneMode.SKIP,
    val color: LightColor = LightColor.WHITE,
    val brightness: Float = 1f,
)

/** A saved one-touch setup: each light is left alone, turned off, or set to a colour and brightness. */
data class Scene(val id: String, val name: String, val lights: Map<Int, SceneLight>) {
    fun active(known: Collection<Int>) = lights.filter { it.key in known && it.value.mode != SceneMode.SKIP }
}
