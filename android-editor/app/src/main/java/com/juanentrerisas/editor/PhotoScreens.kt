package com.juanentrerisas.editor

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
private fun imagePicker(onPath: (String) -> Unit, report: (String, Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            try { onPath(withContext(Dispatchers.IO) { Media.import(context, uri).first }) }
            catch (e: Exception) { report("No se pudo cargar la foto: ${e.localizedMessage}", true) }
        }
    }
    return { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

@Composable
fun PhotoScreen(edit: PhotoEdit, change: ((PhotoEdit) -> PhotoEdit) -> Unit, quality: Int, setQuality: (Int) -> Unit, result: Exported?, export: () -> Unit, save: () -> Unit, report: (String, Boolean) -> Unit) {
    val context = LocalContext.current
    val pick = imagePicker({ p -> change { it.copy(path = p, zoom = 1f, panX = 0f, panY = 0f) } }, report)
    var tool by remember { mutableStateOf("Recorte") }
    var source by remember { mutableStateOf<Bitmap?>(null) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(edit.path) { preview = null; source = withContext(Dispatchers.IO) { Media.bitmap(edit.path, 1200) } }
    LaunchedEffect(source, edit) {
        val s = source
        if (s == null) preview = null
        else { delay(60); preview = withContext(Dispatchers.Default) { Render.photo(s, edit, 480, Render.logo(context)) } }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { BigButton("＋  ELIGE TU FOTO", Amarillo, Color.Black) { pick() } }
        item {
            Box(Modifier.fillMaxWidth().height(340.dp).background(PanelColor, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                val p = preview
                if (p != null) Image(p.asImageBitmap(), "Vista previa", Modifier.fillMaxSize().padding(6.dp))
                else Text("📸  TU PORTADA", color = Amarillo, fontWeight = FontWeight.Black, fontSize = 18.sp)
            }
        }
        item { Chips(listOf("Recorte", "Ajustes", "Filtros", "Texto", "Marca"), tool) { tool = it } }
        item {
            when (tool) {
                "Recorte" -> Section("RECORTE") {
                    Chips(listOf("9:16", "1:1", "16:9", "Original"), edit.format) { v -> change { it.copy(format = v) } }
                    LabeledSlider("Zoom", edit.zoom, 1f..4f) { v -> change { it.copy(zoom = v) } }
                    LabeledSlider("Mover en horizontal", edit.panX, -1f..1f) { v -> change { it.copy(panX = v) } }
                    LabeledSlider("Mover en vertical", edit.panY, -1f..1f) { v -> change { it.copy(panY = v) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BigButton("GIRAR 90°", Azul, Color.White, modifier = Modifier.weight(1f)) { change { it.copy(rotation = (it.rotation + 90) % 360) } }
                        BigButton("ESPEJO", Azul, Color.White, modifier = Modifier.weight(1f)) { change { it.copy(mirror = !it.mirror) } }
                    }
                }
                "Ajustes" -> Section("AJUSTES") {
                    LabeledSlider("Brillo", edit.brightness, -0.4f..0.4f) { v -> change { it.copy(brightness = v) } }
                    LabeledSlider("Contraste", edit.contrast, 0.5f..1.8f) { v -> change { it.copy(contrast = v) } }
                    LabeledSlider("Saturación", edit.saturation, 0f..2f) { v -> change { it.copy(saturation = v) } }
                    TextButton(onClick = { change { it.copy(brightness = 0f, contrast = 1f, saturation = 1f) } }) { Text("Restablecer", color = Rojo) }
                }
                "Filtros" -> Section("FILTROS") { Chips(listOf("Ninguno", "Vivo", "Cálido", "Frío", "Blanco y negro", "Cómic"), edit.filter) { v -> change { it.copy(filter = v) } } }
                "Texto" -> Section("TEXTO") {
                    Field(edit.text, "Texto de portada") { v -> change { it.copy(text = v) } }
                    LabeledSlider("Altura del texto", edit.textY, 0.02f..0.85f) { v -> change { it.copy(textY = v) } }
                }
                else -> WatermarkControls(edit.watermark) { v -> change { it.copy(watermark = v) } }
            }
        }
        item {
            Section("GUARDAR JPG") {
                Chips(listOf("720p", "1080p"), "${quality}p") { setQuality(it.removeSuffix("p").toInt()) }
                LabeledSlider("Calidad JPG: ${edit.jpgQuality} %", edit.jpgQuality.toFloat(), 60f..100f) { v -> change { it.copy(jpgQuality = v.toInt()) } }
                BigButton("⬇ DESCARGAR FOTO JPG", Amarillo, Color.Black, enabled = source != null) { export() }
            }
        }
        result?.let { r -> item { ResultCard(r) } }
        item { BigButton("💾 GUARDAR PROYECTO", Azul, Color.White) { save() } }
    }
}

@Composable
fun ComicScreen(edit: ComicEdit, change: ((ComicEdit) -> ComicEdit) -> Unit, result: Exported?, export: () -> Unit, save: () -> Unit, report: (String, Boolean) -> Unit) {
    val context = LocalContext.current
    var panel by remember { mutableIntStateOf(0) }
    var bubble by remember { mutableIntStateOf(0) }
    val count = Render.panelRects(edit.layout, 900f, 1200f).size
    val pi = panel.coerceIn(0, count - 1)
    val bi = bubble.coerceIn(0, maxOf(0, edit.bubbles.size - 1))
    val pick = imagePicker({ path -> change { e -> e.copy(panels = e.panels.mapIndexed { i, p -> if (i == pi) Panel(path) else p }) } }, report)
    var photos by remember { mutableStateOf(emptyMap<String, Bitmap>()) }
    var preview by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(edit.panels.map { it.path }) {
        photos = withContext(Dispatchers.IO) { edit.panels.map { it.path }.filter { it.isNotBlank() }.distinct().mapNotNull { p -> Media.bitmap(p, 1000)?.let { p to it } }.toMap() }
    }
    LaunchedEffect(photos, edit) { delay(40); preview = withContext(Dispatchers.Default) { Render.comic(photos, edit, 540, Render.logo(context)) } }
    fun setBubble(f: (Bubble) -> Bubble) = change { e -> e.copy(bubbles = e.bubbles.mapIndexed { i, b -> if (i == bi) f(b) else b }) }
    fun setPanel(f: (Panel) -> Panel) = change { e -> e.copy(panels = e.panels.mapIndexed { i, p -> if (i == pi) f(p) else p }) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth(0.88f).aspectRatio(0.75f).background(PanelColor).pointerInput(bi, edit.bubbles.size) {
                    // Arrastrar sobre la página mueve el bocadillo seleccionado.
                    detectDragGestures { input, drag ->
                        input.consume()
                        setBubble { it.copy(x = (it.x + drag.x / size.width).coerceIn(0f, 1f), y = (it.y + drag.y / size.height).coerceIn(0f, 1f)) }
                    }
                }) { preview?.let { Image(it.asImageBitmap(), "Página de cómic", Modifier.fillMaxSize()) } }
            }
        }
        item {
            Section("VIÑETAS") {
                Chips(listOf("1 viñeta", "2 viñetas", "3 viñetas", "4 viñetas"), edit.layout) { v -> change { it.copy(layout = v) } }
                Chips((1..count).map { "Viñeta $it" }, "Viñeta ${pi + 1}") { panel = it.substringAfter(' ').toInt() - 1 }
                BigButton("＋ FOTO PARA LA VIÑETA ${pi + 1}", Amarillo, Color.Black) { pick() }
                val p = edit.panels[pi]
                if (p.path.isNotBlank()) {
                    LabeledSlider("Zoom", p.zoom, 1f..4f) { v -> setPanel { it.copy(zoom = v) } }
                    LabeledSlider("Mover en horizontal", p.panX, -1f..1f) { v -> setPanel { it.copy(panX = v) } }
                    LabeledSlider("Mover en vertical", p.panY, -1f..1f) { v -> setPanel { it.copy(panY = v) } }
                }
                SwitchRow("Efecto dibujo cómic", edit.comicFilter) { v -> change { it.copy(comicFilter = v) } }
            }
        }
        item {
            Section("BOCADILLOS") {
                BigButton("＋ AÑADIR BOCADILLO", Azul, Color.White) { bubble = edit.bubbles.size; change { it.copy(bubbles = it.bubbles + Bubble()) } }
                if (edit.bubbles.isNotEmpty()) {
                    Chips(edit.bubbles.indices.map { "Nº ${it + 1}" }, "Nº ${bi + 1}") { bubble = it.substringAfter(' ').toInt() - 1 }
                    val b = edit.bubbles[bi]
                    Field(b.text, "Texto del bocadillo") { v -> setBubble { it.copy(text = v) } }
                    Chips(listOf("Habla", "Pensamiento", "Grito", "Narrador"), b.type) { v -> setBubble { it.copy(type = v) } }
                    Chips(listOf("Abajo izq.", "Abajo dcha.", "Arriba izq.", "Arriba dcha."), b.tail) { v -> setBubble { it.copy(tail = v) } }
                    LabeledSlider("Ancho", b.width, 0.2f..0.8f) { v -> setBubble { it.copy(width = v) } }
                    Text("Arrastra el dedo sobre la página para colocarlo.", color = Secundario, fontSize = 12.sp)
                    TextButton(onClick = { change { e -> e.copy(bubbles = e.bubbles.filterIndexed { i, _ -> i != bi }) } }) { Text("Borrar bocadillo", color = Rojo) }
                }
            }
        }
        item { WatermarkControls(edit.watermark) { v -> change { it.copy(watermark = v) } } }
        item { BigButton("⬇ DESCARGAR CÓMIC JPG", Amarillo, Color.Black) { export() } }
        result?.let { r -> item { ResultCard(r) } }
        item { BigButton("💾 GUARDAR PROYECTO", Azul, Color.White) { save() } }
    }
}
