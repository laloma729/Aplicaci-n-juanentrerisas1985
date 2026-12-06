package com.juanentrerisas.editor

import org.json.JSONArray
import org.json.JSONObject

data class Clip(val path: String, val name: String, val durationMs: Long, val startMs: Long = 0, val endMs: Long = durationMs)

data class Subtitle(val startSec: Float, val endSec: Float, val text: String)

data class Watermark(
    val enabled: Boolean = false,
    val useLogo: Boolean = true,
    val position: String = "Abajo dcha.",
    val size: Float = 0.22f,
    val alpha: Float = 0.82f
)

data class VideoEdit(
    val clips: List<Clip> = emptyList(),
    val template: String = "Ninguna",
    val filter: String = "Ninguno",
    val format: String = "9:16",
    val speed: Float = 1f,
    val title: String = "",
    val subtitles: List<Subtitle> = emptyList(),
    val musicPath: String = "",
    val musicName: String = "",
    val originalVolume: Float = 1f,
    val musicVolume: Float = 0.5f,
    val watermark: Watermark = Watermark()
) {
    /** Duración final en segundos, ya con la velocidad aplicada. */
    val outputSeconds: Float get() = clips.sumOf { it.endMs - it.startMs } / 1000f / speed
}

data class PhotoEdit(
    val path: String = "",
    val format: String = "9:16",
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val rotation: Int = 0,
    val mirror: Boolean = false,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val filter: String = "Ninguno",
    val text: String = "",
    val textY: Float = 0.1f,
    val jpgQuality: Int = 92,
    val watermark: Watermark = Watermark()
)

data class Panel(val path: String = "", val zoom: Float = 1f, val panX: Float = 0f, val panY: Float = 0f)

data class Bubble(
    val text: String = "¡Hola!",
    val type: String = "Habla",
    val x: Float = 0.5f,
    val y: Float = 0.2f,
    val width: Float = 0.45f,
    val tail: String = "Abajo izq."
)

data class ComicEdit(
    val layout: String = "2 viñetas",
    val panels: List<Panel> = List(4) { Panel() },
    val bubbles: List<Bubble> = emptyList(),
    val comicFilter: Boolean = true,
    val watermark: Watermark = Watermark()
)

private fun <T> List<T>.json(f: (T) -> JSONObject) = JSONArray().also { a -> forEach { a.put(f(it)) } }
private fun <T> JSONArray?.list(f: (JSONObject) -> T): List<T> = if (this == null) emptyList() else (0 until length()).map { f(getJSONObject(it)) }
private fun JSONObject.f(key: String, def: Float) = optDouble(key, def.toDouble()).toFloat()

private fun Watermark.toJson() = JSONObject().put("on", enabled).put("logo", useLogo).put("pos", position).put("size", size.toDouble()).put("alpha", alpha.toDouble())
private fun watermarkFrom(o: JSONObject?) = if (o == null) Watermark() else Watermark(o.optBoolean("on"), o.optBoolean("logo", true), o.optString("pos", "Abajo dcha."), o.f("size", 0.22f), o.f("alpha", 0.82f))

fun VideoEdit.toJson(): String = JSONObject()
    .put("clips", clips.json { JSONObject().put("path", it.path).put("name", it.name).put("dur", it.durationMs).put("start", it.startMs).put("end", it.endMs) })
    .put("template", template).put("filter", filter).put("format", format).put("speed", speed.toDouble()).put("title", title)
    .put("subs", subtitles.json { JSONObject().put("s", it.startSec.toDouble()).put("e", it.endSec.toDouble()).put("t", it.text) })
    .put("music", musicPath).put("musicName", musicName).put("volO", originalVolume.toDouble()).put("volM", musicVolume.toDouble())
    .put("wm", watermark.toJson()).toString()

fun videoFrom(s: String): VideoEdit {
    val o = JSONObject(s)
    return VideoEdit(
        o.optJSONArray("clips").list { Clip(it.getString("path"), it.optString("name"), it.getLong("dur"), it.getLong("start"), it.getLong("end")) },
        o.optString("template", "Ninguna"), o.optString("filter", "Ninguno"), o.optString("format", "9:16"), o.f("speed", 1f), o.optString("title"),
        o.optJSONArray("subs").list { Subtitle(it.f("s", 0f), it.f("e", 2f), it.optString("t")) },
        o.optString("music"), o.optString("musicName"), o.f("volO", 1f), o.f("volM", 0.5f), watermarkFrom(o.optJSONObject("wm"))
    )
}

fun PhotoEdit.toJson(): String = JSONObject().put("path", path).put("format", format).put("zoom", zoom.toDouble())
    .put("panX", panX.toDouble()).put("panY", panY.toDouble()).put("rot", rotation).put("mirror", mirror)
    .put("bri", brightness.toDouble()).put("con", contrast.toDouble()).put("sat", saturation.toDouble()).put("filter", filter)
    .put("text", text).put("textY", textY.toDouble()).put("q", jpgQuality).put("wm", watermark.toJson()).toString()

fun photoFrom(s: String): PhotoEdit {
    val o = JSONObject(s)
    return PhotoEdit(o.optString("path"), o.optString("format", "9:16"), o.f("zoom", 1f), o.f("panX", 0f), o.f("panY", 0f),
        o.optInt("rot"), o.optBoolean("mirror"), o.f("bri", 0f), o.f("con", 1f), o.f("sat", 1f), o.optString("filter", "Ninguno"),
        o.optString("text"), o.f("textY", 0.1f), o.optInt("q", 92), watermarkFrom(o.optJSONObject("wm")))
}

fun ComicEdit.toJson(): String = JSONObject().put("layout", layout)
    .put("panels", panels.json { JSONObject().put("path", it.path).put("zoom", it.zoom.toDouble()).put("panX", it.panX.toDouble()).put("panY", it.panY.toDouble()) })
    .put("bubbles", bubbles.json { JSONObject().put("t", it.text).put("type", it.type).put("x", it.x.toDouble()).put("y", it.y.toDouble()).put("w", it.width.toDouble()).put("tail", it.tail) })
    .put("filter", comicFilter).put("wm", watermark.toJson()).toString()

fun comicFrom(s: String): ComicEdit {
    val o = JSONObject(s)
    val panels = o.optJSONArray("panels").list { Panel(it.optString("path"), it.f("zoom", 1f), it.f("panX", 0f), it.f("panY", 0f)) }
    return ComicEdit(o.optString("layout", "2 viñetas"), List(4) { panels.getOrElse(it) { Panel() } },
        o.optJSONArray("bubbles").list { Bubble(it.optString("t"), it.optString("type", "Habla"), it.f("x", 0.5f), it.f("y", 0.2f), it.f("w", 0.45f), it.optString("tail", "Abajo izq.")) },
        o.optBoolean("filter", true), watermarkFrom(o.optJSONObject("wm")))
}
