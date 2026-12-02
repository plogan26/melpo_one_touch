package com.melponetouch.data

import org.json.JSONArray
import org.json.JSONObject

/** JSON conversion for everything the app saves. */

fun colorsToJson(list: List<LightColor>) = JSONArray().apply { list.forEach { put(it.toJson()) } }

fun colorsFromJson(a: JSONArray?): List<LightColor> =
    if (a == null) emptyList()
    else (0 until a.length()).mapNotNull { i -> LightColor.fromJson(a.optJSONObject(i), LightColor.KEEP).takeIf { !it.keep } }

fun Scene.toJson(): JSONObject = JSONObject().put("id", id).put("name", name).put("lights", JSONArray().apply {
    lights.toSortedMap().forEach { (lightId, s) ->
        put(JSONObject().put("id", lightId).put("mode", s.mode.name).put("color", s.color.toJson())
            .put("brightness", s.brightness.toDouble()))
    }
})

fun sceneFromJson(o: JSONObject): Scene? = runCatching {
    val arr = o.getJSONArray("lights")
    Scene(o.getString("id"), o.getString("name"), (0 until arr.length()).associate { i ->
        val l = arr.getJSONObject(i)
        l.getInt("id") to SceneLight(
            mode = runCatching { SceneMode.valueOf(l.getString("mode")) }.getOrDefault(SceneMode.SKIP),
            color = LightColor.fromJson(l.optJSONObject("color"), LightColor.WHITE),
            brightness = l.optDouble("brightness", 1.0).toFloat(),
        )
    })
}.getOrNull()
