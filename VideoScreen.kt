@file:OptIn(androidx.media3.common.util.UnstableApi::class)
package com.juanentrerisas.editor

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private fun secs(v: Float) = String.format(Locale("es", "ES"), "%.1f s", v)

private fun <T> List<T>.replace(i: Int, v: T) = mapIndexed { j, old -> if (i == j) v else old }

/** Estado de exportación: vive en la app para no perderse al cambiar de pestaña. */
class ExportState {
    var running by mutableStateOf(false)
    var progress by mutableIntStateOf(0)
    var result by mutableStateOf<Exported?>(null)
    var transformer: Transformer? = null
}

@Composable
fun VideoScreen(edit: VideoEdit, change: ((VideoEdit) -> VideoEdit) -> Unit, quality: Int, setQuality: (Int) -> Unit, export: ExportState, runExport: () -> Unit, cancelExport: () -> Unit, save: () -> Unit, report: (String, Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selected by remember { mutableIntStateOf(0) }
    var tool by remember { mutableStateOf("Clips") }
    var previewSec by remember { mutableFloatStateOf(0f) }
    var importing by remember { mutableStateOf(false) }
    val index = selected.coerceIn(0, maxOf(0, edit.clips.size - 1))
    val clip = edit.clips.getOrNull(index)

    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(Unit) { onDispose { player.release() } }
    LaunchedEffect(clip?.path, clip?.startMs, clip?.endMs) {
        if (clip == null) player.clearMediaItems()
        else {
            player.setMediaItem(MediaItem.Builder().setUri(android.net.Uri.fromFile(File(clip.path)))
                .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(clip.startMs).setEndPositionMs(clip.endMs).build()).build())
            player.prepare()
        }
    }
    LaunchedEffect(edit.speed, edit.originalVolume) { player.setPlaybackSpeed(edit.speed); player.volume = edit.originalVolume }

    // Segundo de la vista previa dentro del montaje final -> clip y posición.
    val total = edit.outputSeconds
    val shown = previewSec.coerceIn(0f, maxOf(0f, total - 0.05f))
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    var layer by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(edit.clips, edit.speed, shown) {
        delay(150)
        var rest = (shown * edit.speed * 1000).toLong()
        val target = edit.clips.firstOrNull { c -> val len = c.endMs - c.startMs; if (rest < len) true else { rest -= len; false } }
        preview = if (target == null) null else withContext(Dispatchers.IO) { Media.frame(target.path, target.startMs + rest) }
    }
    LaunchedEffect(edit, shown) {
        val (w, h) = Render.size(edit.format, 360)
        val text = edit.subtitles.filter { shown >= it.startSec && shown < it.endSec }.joinToString("\n") { it.text }
        layer = withContext(Dispatchers.Default) { Render.overlay(w, h, edit, text, Render.logo(context)) }
    }

    fun load(uris: List<android.net.Uri>) {
        if (uris.isEmpty()) return
        importing = true
        scope.launch {
            try {
                val added = withContext(Dispatchers.IO) {
                    uris.map { val (path, name) = Media.import(context, it); val d = Media.durationMs(path); require(d > 0) { "Vídeo no válido: $name" }; Clip(path, name, d) }
                }
                change { it.copy(clips = it.clips + added) }
                report("${added.size} clip(s) añadido(s)", false)
            } catch (e: Exception) { report("No se pudo cargar el vídeo: ${e.localizedMessage}", true) }
            importing = false
        }
    }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { load(it) }
    val musicPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            try { val (path, name) = withContext(Dispatchers.IO) { Media.import(context, uri) }; change { it.copy(musicPath = path, musicName = name) } }
            catch (e: Exception) { report("No se pudo cargar el audio: ${e.localizedMessage}", true) }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BigButton(if (importing) "CARGANDO…" else "＋  AÑADIR VÍDEOS", Amarillo, Color.Black, enabled = !importing) { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) } }
        if (clip == null) item {
            Box(Modifier.fillMaxWidth().height(220.dp).background(PanelColor, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                Text("🎬  TU VÍDEO AQUÍ", color = Amarillo, fontWeight = FontWeight.Black, fontSize = 18.sp)
            }
        } else {
            item { AndroidView(factory = { PlayerView(it).apply { this.player = player } }, modifier = Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(16.dp))) }
            item { Chips(listOf("Clips", "Plantillas", "Filtros", "Subtítulos", "Audio", "Marca", "Exportar"), tool) { tool = it; player.pause() } }
            if (tool != "Clips" && tool != "Audio") item {
                Section("ASÍ QUEDARÁ") {
                    val (w, h) = Render.size(edit.format, 360)
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Box(Modifier.height(340.dp).aspectRatio(w.toFloat() / h).background(Color.Black)) {
                            preview?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, colorFilter = ColorFilter.colorMatrix(ColorMatrix(Render.colorMatrix(edit.filter).array.copyOf()))) }
                            layer?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize()) }
                        }
                    }
                    LabeledSlider("Momento: ${secs(shown)} de ${secs(total)}", shown, 0f..maxOf(0.1f, total)) { previewSec = it }
                }
            }
            when (tool) {
                "Clips" -> {
                    item {
                        Section("LÍNEA DE TIEMPO · ${secs(total)}") {
                            edit.clips.forEachIndexed { i, c ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    TextButton(onClick = { selected = i }, modifier = Modifier.weight(1f)) { Text("${if (i == index) "▶ " else ""}${i + 1}. ${c.name.take(18)} · ${secs((c.endMs - c.startMs) / 1000f)}", color = if (i == index) Amarillo else Texto, fontSize = 12.sp) }
                                    TextButton(enabled = i > 0, onClick = { change { e -> e.copy(clips = e.clips.toMutableList().apply { add(i - 1, removeAt(i)) }) }; selected = i - 1 }) { Text("▲") }
                                    TextButton(enabled = i < edit.clips.size - 1, onClick = { change { e -> e.copy(clips = e.clips.toMutableList().apply { add(i + 1, removeAt(i)) }) }; selected = i + 1 }) { Text("▼") }
                                    TextButton(onClick = { change { e -> e.copy(clips = e.clips.filterIndexed { j, _ -> j != i }) } }) { Text("✕", color = Rojo) }
                                }
                            }
                            Text("Los clips se unen en este orden al exportar.", color = Secundario, fontSize = 11.sp)
                        }
                    }
                    item {
                        Section("RECORTAR Y DIVIDIR CLIP ${index + 1}") {
                            val max = clip.durationMs / 1000f
                            LabeledSlider("Inicio: ${secs(clip.startMs / 1000f)}", clip.startMs / 1000f, 0f..max) { v -> change { e -> e.copy(clips = e.clips.replace(index, clip.copy(startMs = (v * 1000).toLong().coerceIn(0L, maxOf(0L, clip.endMs - 200L))))) } }
                            LabeledSlider("Final: ${secs(clip.endMs / 1000f)}", clip.endMs / 1000f, 0f..max) { v -> change { e -> e.copy(clips = e.clips.replace(index, clip.copy(endMs = (v * 1000).toLong().coerceIn(minOf(clip.durationMs, clip.startMs + 200), clip.durationMs)))) } }
                            BigButton("✂ DIVIDIR EN LA POSICIÓN DEL REPRODUCTOR", Azul, Color.White) {
                                val cut = clip.startMs + player.currentPosition
                                if (cut - clip.startMs < 200 || clip.endMs - cut < 200) report("Mueve el reproductor al punto donde quieres cortar.", true)
                                else { change { e -> e.copy(clips = e.clips.toMutableList().apply { set(index, clip.copy(endMs = cut)); add(index + 1, clip.copy(startMs = cut)) }) }; report("Clip dividido", false) }
                            }
                        }
                    }
                    item {
                        Section("FORMATO Y VELOCIDAD") {
                            Chips(listOf("9:16", "1:1", "16:9"), edit.format) { v -> change { it.copy(format = v) } }
                            Chips(listOf("0.5x", "1.0x", "1.5x", "2.0x"), "${edit.speed}x") { v -> change { it.copy(speed = v.removeSuffix("x").toFloat()) } }
                        }
                    }
                }
                "Plantillas" -> item {
                    Section("PLANTILLAS") {
                        Chips(listOf("Ninguna", "Limpia", "Reacción a un lado", "Texto grande arriba", "Salseo limpio", "Expediente", "Escenario"), edit.template) { v -> change { it.copy(template = v) } }
                        Field(edit.title, "Texto principal") { v -> change { it.copy(title = v) } }
                        Chips(listOf("¿A quién le ha pasado?", "FINAL INESPERADO", "¡SALSEO LIMPIO!"), edit.title) { v -> change { it.copy(title = v) } }
                    }
                }
                "Filtros" -> item {
                    Section("FILTROS") { Chips(listOf("Ninguno", "Vivo", "Cálido", "Frío", "Blanco y negro", "Cómic"), edit.filter) { v -> change { it.copy(filter = v) } } }
                }
                "Subtítulos" -> item {
                    Section("SUBTÍTULOS") {
                        edit.subtitles.forEachIndexed { i, s ->
                            Field(s.text, "Subtítulo ${i + 1}") { v -> change { e -> e.copy(subtitles = e.subtitles.replace(i, s.copy(text = v))) } }
                            val end = maxOf(1f, total)
                            LabeledSlider("Aparece: ${secs(s.startSec)}", s.startSec, 0f..end) { v -> change { e -> e.copy(subtitles = e.subtitles.replace(i, s.copy(startSec = v, endSec = maxOf(s.endSec, v + 0.5f)))) } }
                            LabeledSlider("Desaparece: ${secs(s.endSec)}", s.endSec, 0f..maxOf(end, s.endSec)) { v -> change { e -> e.copy(subtitles = e.subtitles.replace(i, s.copy(endSec = maxOf(v, s.startSec + 0.5f)))) } }
                            TextButton(onClick = { change { e -> e.copy(subtitles = e.subtitles.filterIndexed { j, _ -> j != i }) } }) { Text("Borrar subtítulo ${i + 1}", color = Rojo) }
                        }
                        BigButton("＋ SUBTÍTULO EN ${secs(shown)}", Azul, Color.White) { change { it.copy(subtitles = it.subtitles + Subtitle(shown, shown + 2f, "Escribe aquí")) } }
                    }
                }
                "Audio" -> item {
                    Section("AUDIO") {
                        LabeledSlider("Volumen original: ${(edit.originalVolume * 100).toInt()} %", edit.originalVolume, 0f..1f) { v -> change { it.copy(originalVolume = v) } }
                        BigButton("🎵 ELEGIR MÚSICA O VOZ DEL MÓVIL", Azul, Color.White) { musicPicker.launch(arrayOf("audio/*")) }
                        if (edit.musicPath.isNotBlank()) {
                            Text(edit.musicName, color = Texto, fontSize = 13.sp)
                            LabeledSlider("Volumen de la música: ${(edit.musicVolume * 100).toInt()} %", edit.musicVolume, 0f..1f) { v -> change { it.copy(musicVolume = v) } }
                            TextButton(onClick = { change { it.copy(musicPath = "", musicName = "") } }) { Text("Quitar música", color = Rojo) }
                            Text("La música se repite hasta el final. La mezcla se oye en el vídeo exportado.", color = Secundario, fontSize = 11.sp)
                        }
                    }
                }
                "Marca" -> item { WatermarkControls(edit.watermark) { v -> change { it.copy(watermark = v) } } }
                else -> item {
                    Section("CALIDAD") {
                        Chips(listOf("720p", "1080p"), "${quality}p") { setQuality(it.removeSuffix("p").toInt()) }
                        if (export.running) {
                            LinearProgressIndicator(progress = { export.progress / 100f }, modifier = Modifier.fillMaxWidth())
                            BigButton("CANCELAR (${export.progress} %)", Rojo, Color.White) { cancelExport() }
                        } else BigButton("⬇ EXPORTAR VÍDEO MP4", Amarillo, Color.Black) { player.pause(); runExport() }
                        Text("Usa solo vídeos tuyos o con permiso / libres de uso.", color = Secundario, fontSize = 11.sp)
                    }
                }
            }
        }
        if (export.running && tool != "Exportar") item { Text("Exportando… ${export.progress} %", color = Amarillo) }
        export.result?.let { r -> item { ResultCard(r) } }
        if (clip != null) item { BigButton("💾 GUARDAR PROYECTO", Azul, Color.White) { save() } }
    }
}

/** Sigue el progreso de la exportación en curso. */
suspend fun watchProgress(state: ExportState) {
    val holder = ProgressHolder()
    while (state.running) {
        val t = state.transformer
        if (t != null && t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) state.progress = holder.progress
        delay(400)
    }
}
