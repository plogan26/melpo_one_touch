package com.melponetouch.data

import android.content.Context
import com.melponetouch.protocol.Fastcon
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Persists settings in SharedPreferences and exposes them as live StateFlows. */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences("onetouch", Context.MODE_PRIVATE)

    private val _key = MutableStateFlow(prefs.getString("key", null)?.let { Fastcon.parseKey(it) })
    val key: StateFlow<IntArray?> = _key

    fun setKey(key: IntArray) {
        _key.value = key
        prefs.edit().putString("key", Fastcon.keyToString(key)).apply()
    }

    private val _lights = MutableStateFlow(loadLights())
    val lights: StateFlow<List<Light>> = _lights

    fun setLights(list: List<Light>) {
        val sorted = list.distinctBy { it.id }.sortedBy { it.id }
        _lights.value = sorted
        val arr = JSONArray()
        sorted.forEach { arr.put(JSONObject().put("id", it.id).put("name", it.name)) }
        prefs.edit().putString("lights", arr.toString()).apply()
    }

    private fun loadLights(): List<Light> = runCatching {
        val arr = JSONArray(prefs.getString("lights", "[]"))
        (0 until arr.length()).map { arr.getJSONObject(it).let { o -> Light(o.getInt("id"), o.getString("name")) } }
    }.getOrDefault(emptyList())

    private val _tx = MutableStateFlow(
        TxSettings(prefs.getInt("holdMs", TxSettings().holdMs), prefs.getInt("parallel", TxSettings().parallel))
    )
    val tx: StateFlow<TxSettings> = _tx

    fun setTx(t: TxSettings) {
        _tx.value = t
        prefs.edit().putInt("holdMs", t.holdMs).putInt("parallel", t.parallel).apply()
    }

    private val _savedColors = MutableStateFlow(
        runCatching { colorsFromJson(JSONArray(prefs.getString("savedColors", "[]"))) }.getOrDefault(emptyList())
    )
    /** Custom colours the user saved from the colour wheel. */
    val savedColors: StateFlow<List<LightColor>> = _savedColors

    /** Saves an RGB colour (ignored if already saved). Returns the saved entry. */
    fun saveColor(c: LightColor): LightColor {
        _savedColors.value.firstOrNull { it.r == c.r && it.g == c.g && it.b == c.b }?.let { return it }
        var n = _savedColors.value.size + 1
        while (_savedColors.value.any { it.label == "Saved $n" }) n++
        val entry = c.copy(label = "Saved $n")
        setSavedColors(_savedColors.value + entry)
        return entry
    }

    fun setSavedColors(list: List<LightColor>) {
        _savedColors.value = list
        prefs.edit().putString("savedColors", colorsToJson(list).toString()).apply()
    }

    private val _scenes = MutableStateFlow(loadScenes())
    val scenes: StateFlow<List<Scene>> = _scenes

    fun setScenes(list: List<Scene>) {
        _scenes.value = list
        prefs.edit().putString("scenes", JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()).apply()
    }

    private fun loadScenes(): List<Scene> = runCatching {
        val a = JSONArray(prefs.getString("scenes", "[]"))
        (0 until a.length()).mapNotNull { sceneFromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())
}
