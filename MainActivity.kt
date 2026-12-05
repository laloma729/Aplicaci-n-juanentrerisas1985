package com.juanentrerisas.editor

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.juanentrerisas.editor.data.ProjectDb
import com.juanentrerisas.editor.data.ProjectEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val bar = SystemBarStyle.dark(android.graphics.Color.rgb(5, 8, 16))
        enableEdgeToEdge(statusBarStyle = bar, navigationBarStyle = bar)
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = Amarillo, background = Fondo, surface = PanelColor)) { EditorApp() } }
    }
}

private data class Tab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

@Composable
private fun EditorApp() {
    val context = LocalContext.current
    val app = context.applicationContext
    val scope = rememberCoroutineScope()
    val db = remember { ProjectDb.get(context) }
    val prefs = remember { context.getSharedPreferences("ajustes", 0) }
    var tab by remember { mutableIntStateOf(0) }
    var video by remember { mutableStateOf(VideoEdit()) }
    var photo by remember { mutableStateOf(PhotoEdit()) }
    var comic by remember { mutableStateOf(ComicEdit()) }
    var quality by remember { mutableIntStateOf(prefs.getInt("calidad", 1080)) }
    var message by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }
    var projects by remember { mutableStateOf(emptyList<ProjectEntity>()) }
    var settingsOpen by remember { mutableStateOf(false) }
    var photoResult by remember { mutableStateOf<Exported?>(null) }
    var comicResult by remember { mutableStateOf<Exported?>(null) }
    val export = remember { ExportState() }
    val holder = rememberSaveableStateHolder()

    fun report(text: String, error: Boolean) { message = text; isError = error }
    fun setQuality(q: Int) { quality = q; prefs.edit().putInt("calidad", q).apply() }

    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) pending?.invoke() else report("Sin permiso de almacenamiento no se puede guardar.", true)
        pending = null
    }
    /** Android 8 y 9 necesitan permiso para escribir en la galería. */
    fun withStorage(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= 29 || ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED) action()
        else { pending = action; permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) }
    }

    fun exportVideo() = withStorage {
        if (video.clips.isEmpty()) { report("Primero añade un vídeo.", true); return@withStorage }
        val out = File(app.cacheDir, "jer_${System.currentTimeMillis()}.mp4")
        export.running = true; export.progress = 0; export.result = null; report("Exportando… no cierres la app", false)
        try {
            export.transformer = VideoExporter.start(app, video, quality, out, onDone = {
                scope.launch {
                    try {
                        val uri = withContext(Dispatchers.IO) { Media.saveVideo(app, out) }
                        export.result = Exported(uri, "video/mp4"); report("Vídeo guardado en Movies/JuanEntreRisas", false)
                    } catch (e: Exception) { report("No se pudo guardar en la galería: ${e.localizedMessage}", true) }
                    out.delete(); export.running = false
                }
            }, onFail = { out.delete(); export.running = false; report("Error al exportar. $it", true) })
            scope.launch { watchProgress(export) }
        } catch (e: Exception) { export.running = false; report("No se pudo iniciar la exportación: ${e.localizedMessage}", true) }
    }
    fun cancelExport() { export.transformer?.cancel(); export.running = false; report("Exportación cancelada", false) }

    fun saveImage(jpgQuality: Int, make: () -> android.graphics.Bitmap, done: (Exported) -> Unit) = withStorage {
        scope.launch {
            try {
                val uri = withContext(Dispatchers.Default) { Media.saveJpg(app, make(), jpgQuality) }
                done(Exported(uri, "image/jpeg")); report("JPG guardado en Pictures/JuanEntreRisas", false)
                Toast.makeText(app, "Guardado en tu galería", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) { report("No se pudo guardar: ${e.localizedMessage}", true) }
            catch (e: OutOfMemoryError) { report("La imagen es demasiado grande para este móvil. Prueba a 720p.", true) }
        }
    }
    fun exportPhoto() {
        val e = photo; val q = quality
        saveImage(e.jpgQuality, { Render.photo(Media.bitmap(e.path, 2400) ?: throw IllegalStateException("Falta la foto"), e, q, Render.logo(app)) }) { photoResult = it }
    }
    fun exportComic() {
        val e = comic; val q = quality
        saveImage(95, { Render.comic(e.panels.mapNotNull { p -> Media.bitmap(p.path, 1400)?.let { p.path to it } }.toMap(), e, q, Render.logo(app)) }) { comicResult = it }
    }

    fun refresh() = scope.launch { projects = db.projects().all() }
    fun save(type: String) {
        scope.launch {
            val count = db.projects().all().size
            val base = ProjectEntity(
                name = "$type ${count + 1}", date = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "ES")).format(Date()), type = type,
                template = if (type == "Vídeo") video.template else if (type == "Cómic") comic.layout else "Ninguna",
                text = if (type == "Vídeo") video.title else if (type == "Foto") photo.text else "",
                format = if (type == "Foto") photo.format else video.format,
                filter = if (type == "Foto") photo.filter else video.filter, speed = video.speed,
                brand = when (type) { "Vídeo" -> video.watermark.enabled; "Foto" -> photo.watermark.enabled; else -> comic.watermark.enabled },
                params = when (type) { "Vídeo" -> video.toJson(); "Foto" -> photo.toJson(); else -> comic.toJson() }
            )
            db.projects().insert(base); refresh(); report("Proyecto guardado: ${base.name}", false)
        }
    }
    fun open(p: ProjectEntity) {
        try {
            when (p.type) {
                "Foto" -> { photo = if (p.params.isBlank()) PhotoEdit(text = p.text, format = p.format, filter = p.filter, watermark = Watermark(p.brand)) else photoFrom(p.params); photoResult = null; tab = 2 }
                "Cómic" -> { comic = comicFrom(p.params); comicResult = null; tab = 3 }
                else -> {
                    if (export.running) { report("Espera a que termine la exportación.", true); return }
                    video = if (p.params.isBlank()) VideoEdit(template = p.template, title = p.text, format = p.format, filter = p.filter, speed = p.speed, watermark = Watermark(p.brand)) else videoFrom(p.params)
                    export.result = null; tab = 1
                }
            }
            val paths = when (p.type) { "Foto" -> listOf(photo.path); "Cómic" -> comic.panels.map { it.path }; else -> video.clips.map { it.path } + video.musicPath }
            if (paths.any { it.isNotBlank() && !File(it).exists() }) report("Proyecto abierto, pero falta algún archivo.", true)
            else if (p.params.isBlank()) report("Proyecto antiguo: vuelve a elegir el archivo.", false)
            else report("Proyecto restaurado: ${p.name}", false)
        } catch (e: Exception) { report("No se pudo abrir el proyecto: ${e.localizedMessage}", true) }
    }

    LaunchedEffect(tab) { if (tab == 4) refresh() }
    BackHandler(enabled = tab != 0) { tab = 0 }

    val tabs = listOf(Tab("Inicio", Icons.Default.Home), Tab("Vídeo", Icons.Default.Movie), Tab("Foto", Icons.Default.Image), Tab("Cómic", Icons.Default.AutoStories), Tab("Proyectos", Icons.Default.Folder), Tab("TikTok", Icons.Default.PlayArrow))
    Scaffold(
        containerColor = Fondo,
        topBar = {
            Column(Modifier.fillMaxWidth().background(Fondo).statusBarsPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    val logo = remember { Render.logo(context).asImageBitmap() }
                    Image(logo, null, Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text("JUAN ENTRE RISAS", color = Amarillo, fontWeight = FontWeight.Black, fontSize = 18.sp)
                        Text("@juanentrerisas1985", color = Color.White, fontSize = 12.sp)
                    }
                    IconButton(onClick = { settingsOpen = true }) { Icon(Icons.Default.Settings, "Ajustes", tint = Amarillo) }
                }
                if (message.isNotBlank()) Text(
                    (if (isError) "⚠ " else "") + message,
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).background(if (isError) Color(0xFF681F2A) else PanelColor, RoundedCornerShape(10.dp)).padding(10.dp),
                    color = Texto, fontSize = 12.sp
                )
            }
        },
        bottomBar = {
            NavigationBar(containerColor = PanelColor) {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i; if (!export.running) message = "" },
                        icon = { Icon(t.icon, t.label) }, label = { Text(t.label, fontSize = 10.sp, maxLines = 1) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = Amarillo, selectedTextColor = Amarillo, indicatorColor = Color(0xFF26334B), unselectedIconColor = Secundario, unselectedTextColor = Secundario)
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            holder.SaveableStateProvider(tab) {
                when (tab) {
                    1 -> VideoScreen(video, { f -> video = f(video) }, quality, { setQuality(it) }, export, { exportVideo() }, { cancelExport() }, { save("Vídeo") }, ::report)
                    2 -> PhotoScreen(photo, { f -> photo = f(photo) }, quality, { setQuality(it) }, photoResult, { exportPhoto() }, { save("Foto") }, ::report)
                    3 -> ComicScreen(comic, { f -> comic = f(comic) }, comicResult, { exportComic() }, { save("Cómic") }, ::report)
                    4 -> ProjectsScreen(projects, { open(it) },
                        { p -> scope.launch { db.projects().insert(p.copy(id = 0, name = p.name + " (copia)")); refresh() } },
                        { p -> scope.launch { db.projects().delete(p); refresh() } },
                        { p -> scope.launch { db.projects().update(p.copy(published = !p.published)); refresh() } })
                    5 -> TikTokScreen { video = video.copy(format = "9:16"); tab = 1 }
                    else -> HomeScreen({ tab = it }, { settingsOpen = true })
                }
            }
        }
    }
    if (settingsOpen) AlertDialog(
        onDismissRequest = { settingsOpen = false }, containerColor = PanelColor,
        title = { Text("Ajustes", color = Amarillo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Calidad de exportación", color = Texto)
                Chips(listOf("720p", "1080p"), "${quality}p") { setQuality(it.removeSuffix("p").toInt()) }
                Text("Usa solo vídeos tuyos o con permiso / libres de uso.", color = Secundario, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = { settingsOpen = false }) { Text("Cerrar", color = Amarillo) } }
    )
}

@Composable
private fun ProjectsScreen(projects: List<ProjectEntity>, open: (ProjectEntity) -> Unit, duplicate: (ProjectEntity) -> Unit, delete: (ProjectEntity) -> Unit, publish: (ProjectEntity) -> Unit) {
    var confirm by remember { mutableStateOf<ProjectEntity?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Text("MIS PROYECTOS", color = Amarillo, fontWeight = FontWeight.Black, fontSize = 18.sp) }
        if (projects.isEmpty()) item { Text("Todavía no hay proyectos guardados. Guarda uno desde Vídeo, Foto o Cómic.", color = Secundario) }
        items(projects, key = { it.id }) { p ->
            Section(p.name) {
                Text("${p.type} · ${p.date}", color = Secundario, fontSize = 12.sp)
                if (p.text.isNotBlank()) Text(p.text, color = Texto)
                BigButton("ABRIR", Amarillo, Color.Black) { open(p) }
                Row {
                    TextButton(onClick = { duplicate(p) }) { Text("Duplicar") }
                    TextButton(onClick = { publish(p) }) { Text(if (p.published) "Publicado ✓" else "Marcar publicado") }
                    TextButton(onClick = { confirm = p }) { Text("Borrar", color = Rojo) }
                }
            }
        }
    }
    confirm?.let { p ->
        AlertDialog(
            onDismissRequest = { confirm = null }, title = { Text("¿Borrar ${p.name}?") },
            confirmButton = { TextButton(onClick = { delete(p); confirm = null }) { Text("Borrar", color = Rojo) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancelar") } }
        )
    }
}
