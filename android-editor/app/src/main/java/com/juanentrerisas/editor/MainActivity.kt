@file:OptIn(androidx.media3.common.util.UnstableApi::class)
package com.juanentrerisas.editor

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.consume
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.ProgressHolder
import androidx.media3.effect.*
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.ui.PlayerView
import com.juanentrerisas.editor.data.ProjectDb
import com.juanentrerisas.editor.data.ProjectEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Fondo = Color(0xFF050810)
private val Panel = Color(0xFF0B1730)
private val Amarillo = Color(0xFFFFD400)
private val Rojo = Color(0xFFE5262F)
private val Azul = Color(0xFF1E6BFF)
private val Texto = Color(0xFFEAF0FF)
private val Secundario = Color(0xFF9AA7C2)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Edge-to-edge correcto: el fondo cubre toda la pantalla y el contenido
        // respeta las zonas de estado y navegación mediante safeDrawing.
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.setLayout(
            android.view.WindowManager.LayoutParams.MATCH_PARENT,
            android.view.WindowManager.LayoutParams.MATCH_PARENT
        )
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = Amarillo, background = Fondo, surface = Panel)) { EditorApp() } }
    }
}

@Composable
private fun EditorApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { ProjectDb.get(context) }
    var tab by remember { mutableIntStateOf(3) }
    var videoUri by remember { mutableStateOf<Uri?>(null) }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var videoName by remember { mutableStateOf("") }
    var videoDuration by remember { mutableLongStateOf(0L) }
    var template by remember { mutableStateOf("Ninguna") }
    var format by remember { mutableStateOf("9:16") }
    var filter by remember { mutableStateOf("Ninguno") }
    var speed by remember { mutableFloatStateOf(1f) }
    var text by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf(false) }
    var startSec by remember { mutableFloatStateOf(0f) }
    var endSec by remember { mutableFloatStateOf(0f) }
    var error by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Listo para editar") }
    var exportProgress by remember { mutableIntStateOf(0) }
    var exporting by remember { mutableStateOf(false) }
    var projects by remember { mutableStateOf(emptyList<ProjectEntity>()) }
    var projectName by remember { mutableStateOf("") }
    var photoBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var photoText by remember { mutableStateOf("") }
    var photoFilter by remember { mutableStateOf("Ninguno") }
    var settingsOpen by remember { mutableStateOf(false) }
    var qualityHigh by remember { mutableStateOf(true) }
    var textX by remember { mutableFloatStateOf(0.5f) }; var textY by remember { mutableFloatStateOf(0.72f) }
    var brandX by remember { mutableFloatStateOf(0.78f) }; var brandY by remember { mutableFloatStateOf(0.84f) }
    val player = remember { ExoPlayer.Builder(context).build() }
    SideEffect { player.repeatMode = Player.REPEAT_MODE_ONE }
    DisposableEffect(Unit) { onDispose { player.release() } }

    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            videoUri = uri; player.setMediaItem(MediaItem.fromUri(uri)); player.prepare(); player.playWhenReady = false
            try {
                val r = MediaMetadataRetriever(); r.setDataSource(context, uri)
                videoDuration = (r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) / 1000
                r.release(); endSec = videoDuration.toFloat()
                videoName = context.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(0) else "Vídeo seleccionado" } ?: "Vídeo seleccionado"
                status = "Vídeo cargado"; error = ""
            } catch (e: Exception) { error = "No se pudo leer el vídeo: ${e.localizedMessage}" }
        }
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { photoUri = uri; scope.launch { photoBitmap = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }; status = "Fotografía cargada" } }
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION); status = "Audio seleccionado: ${uri.lastPathSegment ?: "archivo"}" }
    }

    fun saveProject(type: String) {
        scope.launch {
            val p = ProjectEntity(name = projectName.ifBlank { "Proyecto ${projects.size + 1}" }, date = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("es", "ES")).format(Date()), type = type, template = template, text = if (type == "Vídeo") text else photoText, format = format, filter = if (type == "Vídeo") filter else photoFilter, speed = speed, brand = brand)
            db.projects().insert(p); projects = db.projects().all(); status = "Proyecto guardado"; projectName = ""
        }
    }
    fun exportVideo() {
        val input = videoUri ?: run { error = "Primero selecciona un vídeo."; return }
        if (endSec <= startSec) { error = "El final debe ser posterior al inicio."; return }
        exporting = true; exportProgress = 0; error = ""; status = "Preparando exportación MP4…"
        val out = File(context.cacheDir, "jer_${System.currentTimeMillis()}.mp4")
        val clipping = MediaItem.ClippingConfiguration.Builder().setStartPositionMs((startSec * 1000).toLong()).setEndPositionMs((endSec * 1000).toLong()).build()
        val mediaItem = MediaItem.Builder().setUri(input).setClippingConfiguration(clipping).build()
        val effects = mutableListOf<androidx.media3.common.Effect>()
        val ratio = when (format) { "1:1" -> 1f; "16:9" -> 16f/9f; else -> 9f/16f }
        val outputSize = when (format) { "1:1" -> 1080 to 1080; "16:9" -> 1920 to 1080; else -> 1080 to 1920 }
        effects.add(Presentation.createForWidthAndHeight(outputSize.first, outputSize.second, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP))
        if (speed != 1f) effects.add(SpeedChangeEffect(speed))
        val overlays = mutableListOf<TextureOverlay>()
        if (text.isNotBlank()) {
            val s = SpannableString(text)
            s.setSpan(ForegroundColorSpan(android.graphics.Color.YELLOW), 0, s.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            val textSettings = StaticOverlaySettings.Builder().setBackgroundFrameAnchor(textX * 2f - 1f, 1f - textY * 2f).setOverlayFrameAnchor(0f, 0f).build()
            overlays.add(TextOverlay.createStaticTextOverlay(s, textSettings))
        }
        if (brand) {
            val logo = BitmapFactory.decodeResource(context.resources, R.drawable.logo_juan)
            val overlaySettings = StaticOverlaySettings.Builder().setAlphaScale(0.82f).setBackgroundFrameAnchor(brandX * 2f - 1f, 1f - brandY * 2f).setOverlayFrameAnchor(0f, 0f).build()
            overlays.add(BitmapOverlay.createStaticBitmapOverlay(logo, overlaySettings))
        }
        if (overlays.isNotEmpty()) effects.add(OverlayEffect(overlays))
        val edited = EditedMediaItem.Builder(mediaItem).setEffects(Effects(emptyList(), effects)).build()
        val transformer = Transformer.Builder(context).setVideoMimeType(MimeTypes.VIDEO_H264).setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: ExportResult) {
                    scope.launch {
                        try {
                            val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, "juanentrerisas1985_final.mp4"); put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4"); put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/JuanEntreRisas"); put(MediaStore.MediaColumns.IS_PENDING, 1) }
                            val dest = context.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: throw IllegalStateException("No se pudo crear el archivo de destino")
                            withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(dest)?.use { sink -> out.inputStream().use { it.copyTo(sink) } } ?: throw IllegalStateException("No se pudo escribir el MP4") }
                            values.clear(); values.put(MediaStore.MediaColumns.IS_PENDING, 0); context.contentResolver.update(dest, values, null, null)
                            out.delete(); exporting = false; exportProgress = 100; status = "Vídeo descargado. Revisa tu galería"; Toast.makeText(context, status, Toast.LENGTH_LONG).show()
                        } catch (e: Exception) { exporting = false; error = "Exportado, pero no se pudo guardar en galería: ${e.localizedMessage}" }
                    }
                }
                override fun onError(composition: androidx.media3.transformer.Composition, exportResult: ExportResult, exportException: ExportException) {
                    exporting = false; error = "Error al exportar: ${exportException.message ?: "error desconocido"}"
                }
            }).build()
        transformer.start(edited, out.absolutePath)
        scope.launch {
            val holder = ProgressHolder()
            while (exporting) { val state = transformer.getProgress(holder); if (state == Transformer.PROGRESS_STATE_AVAILABLE) exportProgress = holder.progress; kotlinx.coroutines.delay(500) }
        }
    }

    fun exportPhoto() {
        val source = photoBitmap ?: run { error = "Primero elige una fotografía."; return }
        scope.launch {
            try {
                val result = withContext(Dispatchers.Default) {
                    val w = 1080; val h = if (format == "1:1") 1080 else if (format == "16:9") 608 else 1920
                    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val c = Canvas(b)
                    val scale = maxOf(w.toFloat()/source.width, h.toFloat()/source.height)
                    val dw = source.width * scale; val dh = source.height * scale
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                    when (photoFilter) { "Blanco y negro" -> { val cm = android.graphics.ColorMatrix().apply { setSaturation(0f) }; paint.colorFilter = android.graphics.ColorMatrixColorFilter(cm) }; "Cálido" -> paint.colorFilter = android.graphics.ColorMatrixColorFilter(android.graphics.ColorMatrix(floatArrayOf(1.12f,0f,0f,0f,10f,0f,1f,0f,0f,0f,0f,0f,0.86f,0f,0f,0f,0f,0f,1f,0f))); "Vivo" -> { val cm = android.graphics.ColorMatrix().apply { setSaturation(1.45f) }; paint.colorFilter = android.graphics.ColorMatrixColorFilter(cm) } }
                    c.drawBitmap(source, null, RectF((w-dw)/2,(h-dh)/2,(w+dw)/2,(h+dh)/2), paint)
                    if (photoText.isNotBlank()) { val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.YELLOW; textSize = 68f; textAlign = Paint.Align.CENTER; typeface = android.graphics.Typeface.create("sans-serif-black", android.graphics.Typeface.BOLD); setShadowLayer(5f, 2f, 3f, android.graphics.Color.BLACK) }; c.drawText(photoText.take(38), w/2f, 150f, p) }
                    if (brand) { val logo = BitmapFactory.decodeResource(context.resources, R.drawable.logo_juan); val lw = 220f; val lh = lw * logo.height / logo.width; c.drawBitmap(logo, null, RectF(w-lw-25,h-lh-25,w-25f,h-25f), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { alpha = 210 }) }
                    b
                }
                val values = ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, "juanentrerisas1985_foto.png"); put(MediaStore.Images.Media.MIME_TYPE, "image/png"); put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/JuanEntreRisas") }
                val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: throw IllegalStateException("No se pudo crear el PNG")
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { result.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: throw IllegalStateException("No se pudo guardar la foto") }
                status = "Foto descargada. Revisa tu galería"; Toast.makeText(context, status, Toast.LENGTH_LONG).show()
            } catch (e: Exception) { error = "No se pudo guardar la foto: ${e.localizedMessage}" }
        }
    }

    LaunchedEffect(Unit) { projects = db.projects().all() }
    // El fondo llega a los cuatro bordes. El contenido se desplaza dentro del área
    // segura real para que reloj, notificaciones y navegación nunca tapen controles.
    Box(Modifier.fillMaxSize().background(Fondo)) {
      Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(BitmapFactory.decodeResource(context.resources, R.drawable.logo_juan).asImageBitmap(), null, Modifier.size(58.dp).clip(RoundedCornerShape(12.dp)))
            Spacer(Modifier.width(10.dp)); Column(Modifier.weight(1f)) { Text("JUAN ENTRE RISAS", color = Amarillo, fontWeight = FontWeight.Black, fontSize = 17.sp); Text("@juanentrerisas1985", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp); Text("Uso privado de Juan", color = Secundario, fontSize = 10.sp) }
            IconButton(onClick = { settingsOpen = true }) { Icon(Icons.Default.Settings, null, tint = Amarillo) }
        }
        if (error.isNotBlank()) Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp), colors = CardDefaults.cardColors(containerColor = Color(0xFF681F2A))) { Text("⚠ $error", Modifier.padding(12.dp), color = Color.White, fontSize = 12.sp) }
        Text(status, Modifier.padding(horizontal = 14.dp, vertical = 4.dp), color = Secundario, fontSize = 11.sp)
        Box(Modifier.fillMaxWidth().weight(1f)) {
          Column(Modifier.fillMaxSize()) {
            when (tab) {
            0 -> VideoScreen(videoName, videoUri != null, player, textX, textY, { textX = it }, { textY = it }, brandX, brandY, { brandX = it }, { brandY = it }, template, { template = it }, format, { format = it }, filter, { filter = it }, speed, { speed = it; player.setPlaybackSpeed(it) }, text, { text = it }, subtitle, { subtitle = it }, brand, { brand = it }, startSec, { startSec = it }, endSec, { endSec = it }, videoDuration, { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }, { exportVideo() }, exporting, exportProgress, { saveProject("Vídeo") }, { audioPicker.launch(arrayOf("audio/*")) }, { error = it })
            1 -> PhotoScreen(photoBitmap, { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, photoText, { photoText = it }, photoFilter, { photoFilter = it }, format, { format = it }, brand, { brand = it }, { exportPhoto() })
            3 -> HomeScreen({ tab = it; if (it == 2) scope.launch { projects = db.projects().all() } }, { settingsOpen = true })
            4 -> TikTokScreen { format = "9:16"; tab = 0 }
            else -> ProjectsScreen(projects, projectName, { projectName = it }, { saveProject("Vídeo") }, { p -> template=p.template; text=p.text; format=p.format; filter=p.filter; speed=p.speed; brand=p.brand; tab=if(p.type=="Foto")1 else 0; status="Proyecto restaurado" }, { p -> scope.launch { db.projects().insert(p.copy(id=0, name=p.name+" (copia)")); projects=db.projects().all() } }, { p -> scope.launch { db.projects().delete(p); projects=db.projects().all() } }, { p -> scope.launch { db.projects().update(p.copy(published=true)); projects=db.projects().all() } })
            }
          }
        }
        NavigationBar(modifier = Modifier.fillMaxWidth().border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)), containerColor = Color(0xCC0B1730)) {
            NavigationBarItem(selected = tab==3, onClick = { tab=3 }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Inicio", fontSize=10.sp) }, colors = navColors())
            NavigationBarItem(selected = tab==0, onClick = { tab=0 }, icon = { Icon(Icons.Default.Movie, null) }, label = { Text("Vídeo", fontSize=10.sp) }, colors = navColors())
            NavigationBarItem(selected = tab==1, onClick = { tab=1 }, icon = { Icon(Icons.Default.Image, null) }, label = { Text("Foto", fontSize=10.sp) }, colors = navColors())
            NavigationBarItem(selected = tab==2, onClick = { tab=2; scope.launch { projects=db.projects().all() } }, icon = { Icon(Icons.Default.Folder, null) }, label = { Text("Proyectos", fontSize=10.sp) }, colors = navColors())
            NavigationBarItem(selected = tab==4, onClick = { tab=4 }, icon = { Icon(Icons.Default.PlayArrow, null) }, label = { Text("TikTok", fontSize=10.sp) }, colors = navColors())
        }
      }
    }
    if (settingsOpen) AlertDialog(onDismissRequest = { settingsOpen=false }, containerColor = Panel, title = { Text("Ajustes", color=Amarillo) }, text = { Column { Text("Calidad de exportación", color=Texto); Row(verticalAlignment=Alignment.CenterVertically) { RadioButton(qualityHigh,{qualityHigh=true}); Text("Alta",color=Texto); Spacer(Modifier.width(12.dp)); RadioButton(!qualityHigh,{qualityHigh=false}); Text("Normal",color=Texto) }; Text("Formato predeterminado: 9:16",color=Secundario); Text("La marca personal está desactivada inicialmente.",color=Secundario); Text("Usa solo vídeos tuyos o con permiso / libres de uso.",color=Rojo) } }, confirmButton = { TextButton(onClick={settingsOpen=false}) { Text("Cerrar",color=Amarillo) } })
}

@Composable private fun navColors() = NavigationBarItemDefaults.colors(selectedIconColor=Amarillo, selectedTextColor=Amarillo, indicatorColor=Color(0xFF26334B), unselectedIconColor=Secundario, unselectedTextColor=Secundario)

@Composable private fun ColumnScope.VideoScreen(name:String, loaded:Boolean, player:ExoPlayer, textX:Float, textY:Float, setTextX:(Float)->Unit, setTextY:(Float)->Unit, brandX:Float, brandY:Float, setBrandX:(Float)->Unit, setBrandY:(Float)->Unit, template:String, setTemplate:(String)->Unit, format:String, setFormat:(String)->Unit, filter:String, setFilter:(String)->Unit, speed:Float, setSpeed:(Float)->Unit, text:String, setText:(String)->Unit, subtitle:String, setSubtitle:(String)->Unit, brand:Boolean, setBrand:(Boolean)->Unit, start:Float, setStart:(Float)->Unit, end:Float, setEnd:(Float)->Unit, duration:Long, pick:()->Unit, export:()->Unit, exporting:Boolean, progress:Int, save:()->Unit, audioPicker:()->Unit, setError:(String)->Unit) {
    var expanded by remember { mutableStateOf("Plantillas") }
    LazyColumn(Modifier.fillMaxSize(), contentPadding=PaddingValues(12.dp), verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item { BigButton("＋  ELIGE TU VÍDEO", Amarillo, Color.Black, pick) }
        item {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).padding(10.dp)) {
                val previewRatio = when (format) { "1:1" -> 1f; "16:9" -> 16f / 9f; else -> 9f / 16f }
                BoxWithConstraints(Modifier.fillMaxWidth().aspectRatio(previewRatio).clip(RoundedCornerShape(12.dp)).background(Color.Black)) {
                    if (loaded) AndroidView(factory = { ctx -> PlayerView(ctx).apply { this.player=player; useController=true } }, modifier=Modifier.fillMaxSize())
                    else Box(Modifier.fillMaxSize().background(Color(0xFF182A43)), contentAlignment=Alignment.Center) { Column(horizontalAlignment=Alignment.CenterHorizontally) { Text("🎬",fontSize=46.sp); Text("TU VÍDEO AQUÍ",color=Amarillo,fontWeight=FontWeight.Black) } }
                    if (text.isNotBlank()) Text(text, color=Amarillo, fontWeight=FontWeight.Black, fontSize=22.sp, modifier=Modifier.align(Alignment.TopStart).offset { IntOffset((textX * constraints.maxWidth).roundToInt(), (textY * constraints.maxHeight).roundToInt()) }.background(Color.Black.copy(alpha=0.45f), RoundedCornerShape(6.dp)).padding(6.dp).pointerInput(textX, textY) { detectDragGestures { change, drag -> change.consume(); setTextX((textX + drag.x / size.width).coerceIn(0f, 0.88f)); setTextY((textY + drag.y / size.height).coerceIn(0f, 0.92f)) } })
                    if (brand) {
                        val logoPreview = remember { BitmapFactory.decodeResource(context.resources, R.drawable.logo_juan) }
                        Image(logoPreview.asImageBitmap(), contentDescription="Marca personal arrastrable", modifier=Modifier.align(Alignment.TopStart).offset { IntOffset((brandX * constraints.maxWidth).roundToInt(), (brandY * constraints.maxHeight).roundToInt()) }.size(64.dp).pointerInput(brandX, brandY) { detectDragGestures { change, drag -> change.consume(); setBrandX((brandX + drag.x / size.width).coerceIn(0f, 0.88f)); setBrandY((brandY + drag.y / size.height).coerceIn(0f, 0.92f)) } })
                    }
                }
                Text(if(loaded) name else "Ningún vídeo seleccionado", color=Texto, fontWeight=FontWeight.Bold, modifier=Modifier.padding(top=8.dp)); Text(if(loaded) "Vídeo cargado · ${duration}s · Reproducción en bucle" else "Selecciona un vídeo para comenzar", color=Secundario, fontSize=12.sp)
                Text("Arrastra el texto o el logo directamente sobre la previsualización para colocarlos.", color=Secundario, fontSize=10.sp)
            }
        }
        item { Section("PLANTILLAS") { FlowChips(listOf("Ninguna","Limpia","Reacción a un lado","Texto grande arriba","Salseo limpio","Expediente","Escenario"),template,setTemplate); TextButton(onClick={setTemplate("Ninguna")}) { Text("Quitar plantilla",color=Rojo) } } }
        item { Section("RECORTAR VÍDEO") { Text("Inicio: ${start.toInt()} s",color=Secundario); Slider(value=start, onValueChange=setStart, valueRange=0f..maxOf(1f,duration.toFloat()-1f)); Text("Final: ${end.toInt()} s",color=Secundario); Slider(value=end.coerceIn(1f,maxOf(1f,duration.toFloat())), onValueChange=setEnd, valueRange=1f..maxOf(1f,duration.toFloat())); FlowChips(listOf("9:16","1:1","16:9"),format,setFormat) } }
        item { Section("VELOCIDAD") { FlowChips(listOf("0.5x","1x","1.5x","2x"),"${speed}x",{ setSpeed(it.removeSuffix("x").toFloat()) }) } }
        item { Section("FILTROS") { FlowChips(listOf("Ninguno","Vivo","Cálido","Frío","Blanco y negro","Cómic"),filter,setFilter); Text("El filtro elegido se prepara para la siguiente versión del motor de efectos.",color=Secundario,fontSize=10.sp) } }
        item { Section("TEXTO Y SUBTÍTULOS") { OutlinedTextField(text,setText,label={Text("Texto principal")},modifier=Modifier.fillMaxWidth(),colors=fieldColors()); OutlinedTextField(subtitle,setSubtitle,label={Text("Subtítulos editables")},modifier=Modifier.fillMaxWidth(),colors=fieldColors()); FlowChips(listOf("¿A quién le ha pasado?","FINAL INESPERADO","¡SALSEO LIMPIO!"),"",setText) } }
        item { Section("AUDIO") { Text("Audio original del vídeo: se conserva en la exportación.",color=Texto,fontSize=12.sp); OutlinedButton(onClick=audioPicker, modifier=Modifier.fillMaxWidth()) { Icon(Icons.Default.AudioFile,null); Text("Seleccionar audio del móvil") }; Text("La mezcla de música externa y voz en off se incorporará en una siguiente iteración.",color=Secundario,fontSize=10.sp) } }
        item { Section("MARCA PERSONAL") { Row(verticalAlignment=Alignment.CenterVertically) { Text("Poner mi marca",color=Texto,modifier=Modifier.weight(1f)); Switch(brand,setBrand) }; Text("@juanentrerisas1985 · Desactivada por defecto",color=Secundario,fontSize=11.sp) } }
        item { Text("⚠ Usa solo vídeos tuyos o con permiso / libres de uso.",color=Amarillo,fontSize=12.sp) }
        item { BigButton("💾 GUARDAR PROYECTO", Azul, Color.White, save) }
        item { BigButton(if(exporting) "EXPORTANDO… $progress%" else "⬇ EXPORTAR VÍDEO MP4", Amarillo, Color.Black, export, enabled=loaded && !exporting) }
        item { Text("Se guarda en Movies/JuanEntreRisas",color=Secundario,fontSize=11.sp) }
    }
}

@Composable private fun ColumnScope.PhotoScreen(bitmap:Bitmap?, pick:()->Unit, text:String, setText:(String)->Unit, filter:String, setFilter:(String)->Unit, format:String, setFormat:(String)->Unit, brand:Boolean, setBrand:(Boolean)->Unit, export:()->Unit) {
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item { BigButton("＋  ELIGE TU FOTO",Amarillo,Color.Black,pick) }
        item { if(bitmap!=null) Image(bitmap.asImageBitmap(),null,Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(14.dp)).background(Panel)) else Box(Modifier.fillMaxWidth().height(220.dp).background(Panel,RoundedCornerShape(14.dp)),contentAlignment=Alignment.Center) { Text("📸  TU PORTADA",color=Amarillo,fontWeight=FontWeight.Black) } }
        item { Section("FORMATO") { FlowChips(listOf("9:16","1:1","16:9","Libre"),format,setFormat) } }
        item { Section("FILTROS") { FlowChips(listOf("Ninguno","Vivo","Cálido","Frío","Blanco y negro","Cómic"),filter,setFilter) } }
        item { Section("TEXTO") { OutlinedTextField(text,setText,label={Text("Texto de portada")},modifier=Modifier.fillMaxWidth(),colors=fieldColors()) } }
        item { Section("MARCA PERSONAL") { Row(verticalAlignment=Alignment.CenterVertically) { Text("Poner @juanentrerisas1985",color=Texto,modifier=Modifier.weight(1f)); Switch(brand,setBrand) } } }
        item { BigButton("⬇ DESCARGAR FOTO FINAL PNG",Amarillo,Color.Black,export,enabled=bitmap!=null) }
    }
}

@Composable private fun ColumnScope.ProjectsScreen(projects:List<ProjectEntity>, name:String, setName:(String)->Unit, save:()->Unit, open:(ProjectEntity)->Unit, duplicate:(ProjectEntity)->Unit, delete:(ProjectEntity)->Unit, publish:(ProjectEntity)->Unit) {
    val context = LocalContext.current
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
        item { Section("MIS PROYECTOS / BORRADORES") { OutlinedTextField(name,setName,label={Text("Nombre del proyecto")},modifier=Modifier.fillMaxWidth(),colors=fieldColors()); BigButton("＋ GUARDAR EDICIÓN",Amarillo,Color.Black,save) } }
        if(projects.isEmpty()) item { Text("Todavía no hay proyectos guardados.",color=Secundario) }
        items(projects,key={it.id}) { p -> Card(colors=CardDefaults.cardColors(containerColor=Color(0xCC0B1730)), border=androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))) { Column(Modifier.padding(12.dp)) { Text(p.name,color=Amarillo,fontWeight=FontWeight.Bold); Text("${p.type} · ${p.date} · ${p.template}",color=Secundario,fontSize=11.sp); Text(p.text,color=Texto); Row(horizontalArrangement=Arrangement.spacedBy(4.dp)) { TextButton(onClick={open(p)}) { Text("Abrir") }; TextButton(onClick={duplicate(p)}) { Text("Duplicar") }; TextButton(onClick={delete(p)}) { Text("Borrar",color=Rojo) }; TextButton(onClick={publish(p)}) { Text(if(p.published) "Publicado ✓" else "Publicado") } } } } }
        item { Section("CALENDARIO") { Text("LUNES · MIÉRCOLES · VIERNES",color=Amarillo,fontWeight=FontWeight.Bold); Text("Hoy toca subir tu vídeo a @juanentrerisas1985",color=Texto); Text("Los recordatorios programados estarán disponibles en la siguiente actualización.",color=Secundario,fontSize=10.sp) } }
        item { Section("CONSEJO TIKTOK") { listOf("Publica 3 vídeos por semana","Gancho en los primeros 3 segundos","Prueba vídeos de 15 a 40 segundos","Responde a los comentarios","Revisa el audio con cascos").forEach { Text("• $it",color=Texto,fontSize=13.sp) }; BigButton("ABRIR MI TIKTOK",Rojo,Color.White,{ val i=android.content.Intent(android.content.Intent.ACTION_VIEW,Uri.parse("https://www.tiktok.com/@juanentrerisas1985")); context.startActivity(i) }) } }
    }
}

@Composable private fun Section(title:String, content:@Composable ColumnScope.()->Unit) { Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xCC0B1730)).border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp)).padding(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) { Text(title,color=Amarillo,fontWeight=FontWeight.Black,fontSize=14.sp); content() } }
@Composable private fun BigButton(label:String,bg:Color,fg:Color,onClick:()->Unit,enabled:Boolean=true) { Button(onClick=onClick,enabled=enabled,modifier=Modifier.fillMaxWidth().heightIn(min=50.dp).border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp)),colors=ButtonDefaults.buttonColors(containerColor=bg.copy(alpha = 0.86f),contentColor=fg,disabledContainerColor=Color.DarkGray.copy(alpha = 0.72f)),shape=RoundedCornerShape(14.dp)) { Text(label,fontWeight=FontWeight.Black,fontSize=14.sp) } }
@Composable private fun FlowChips(options:List<String>,selected:String,onSelect:(String)->Unit) { Column(verticalArrangement=Arrangement.spacedBy(5.dp)) { options.chunked(3).forEach { row -> Row(horizontalArrangement=Arrangement.spacedBy(5.dp),modifier=Modifier.fillMaxWidth()) { row.forEach { option -> val active = option==selected; FilterChip(selected=active,onClick={onSelect(option)},label={Text(option,fontSize=10.sp)},modifier=Modifier.weight(1f),colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Amarillo,selectedLabelColor=Color.Black,labelColor=Texto)) } } } } }
@Composable private fun fieldColors() = OutlinedTextFieldDefaults.colors(focusedBorderColor=Amarillo,unfocusedBorderColor=Secundario,focusedLabelColor=Amarillo,unfocusedLabelColor=Secundario,focusedTextColor=Texto,unfocusedTextColor=Texto)


private data class Entrada(val titulo: String, val icono: androidx.compose.ui.graphics.vector.ImageVector, val estado: Int, val destino: Int, val nota: String)

@Composable private fun ColumnScope.HomeScreen(onGo: (Int) -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    val entradas = listOf(
        Entrada("Editar vídeo", Icons.Default.Movie, 0, 0, "Disponible"),
        Entrada("Editar foto", Icons.Default.Image, 0, 1, "Disponible"),
        Entrada("Editor de cómic", Icons.Default.AutoStories, 2, 0, "Próximamente"),
        Entrada("Plantillas", Icons.Default.Dashboard, 2, 0, "Próximamente"),
        Entrada("Textos y bocadillos", Icons.Default.TextFields, 1, 0, "Texto sí · bocadillos no"),
        Entrada("Efectos y stickers", Icons.Default.EmojiEmotions, 2, 0, "Próximamente"),
        Entrada("Audio y música", Icons.Default.MusicNote, 2, 0, "Próximamente"),
        Entrada("Filtros", Icons.Default.FilterVintage, 1, 1, "Solo en fotos"),
        Entrada("Asistente IA", Icons.Default.AutoAwesome, 2, 0, "Próximamente"),
        Entrada("Mis proyectos", Icons.Default.Folder, 0, 2, "Disponible"),
        Entrada("Exportar", Icons.Default.Share, 1, 0, "MP4 y PNG"),
        Entrada("Mi TikTok", Icons.Default.PlayArrow, 0, 4, "Disponible"),
        Entrada("Marca personal", Icons.Default.Face, 1, 0, "Logo activable"),
        Entrada("Ajustes", Icons.Default.Settings, 0, -1, "Disponible")
    )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xCC0B1730)).border(1.dp, Amarillo.copy(alpha = 0.78f), RoundedCornerShape(16.dp)).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(BitmapFactory.decodeResource(context.resources, R.drawable.logo_juan).asImageBitmap(), null, Modifier.size(110.dp).clip(RoundedCornerShape(12.dp)))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("MI EDITOR PRIVADO", color = Amarillo, fontWeight = FontWeight.Black, fontSize = 20.sp)
                    Text("CREA · EDITA · DIBUJA · DISEÑA · COMPARTE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text("@juanentrerisas1985", color = Rojo, fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
            }
        }
        item { Text("Verde: disponible · Azul: parcial · Gris: próximamente. Nada está simulado.", color = Secundario, fontSize = 11.sp) }
        items(entradas.chunked(2)) { fila ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                fila.forEach { e -> TarjetaInicio(e, Modifier.weight(1f)) { if (e.destino == -1) onSettings() else onGo(e.destino) } }
                if (fila.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable private fun TarjetaInicio(e: Entrada, modifier: Modifier, onClick: () -> Unit) {
    val activo = e.estado != 2
    val borde = when (e.estado) { 0 -> Color(0xFF2BD66B); 1 -> Azul; else -> Color(0xFF3A4660) }
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xCC0B1730)).border(1.dp, borde.copy(alpha = 0.82f), RoundedCornerShape(14.dp)).clickable(enabled = activo) { onClick() }.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(e.icono, null, tint = if (activo) Amarillo else Secundario, modifier = Modifier.size(30.dp))
        Text(e.titulo, color = if (activo) Color.White else Secundario, fontWeight = FontWeight.Bold, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text(e.nota, color = borde, fontSize = 10.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

private const val TIKTOK_URL = "https://www.tiktok.com/@juanentrerisas1985"

private fun abrirTikTok(context: android.content.Context) {
    val uri = Uri.parse(TIKTOK_URL)
    for (pkg in listOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill", null)) {
        try {
            val i = android.content.Intent(android.content.Intent.ACTION_VIEW, uri)
            if (pkg != null) i.setPackage(pkg)
            context.startActivity(i)
            return
        } catch (_: android.content.ActivityNotFoundException) { }
    }
    Toast.makeText(context, "No se pudo abrir TikTok ni el navegador.", Toast.LENGTH_LONG).show()
}

@Composable private fun ColumnScope.TikTokScreen(onVertical: () -> Unit) {
    val context = LocalContext.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Section("MI TIKTOK") { Text("@juanentrerisas1985", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp); Text(TIKTOK_URL, color = Secundario, fontSize = 12.sp) } }
        item { BigButton("ABRIR MI TIKTOK", Rojo, Color.White, { abrirTikTok(context) }) }
        item {
            BigButton("COPIAR ENLACE", Azul, Color.White, {
                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("TikTok", TIKTOK_URL))
                Toast.makeText(context, "Enlace copiado", Toast.LENGTH_SHORT).show()
            })
        }
        item {
            BigButton("COMPARTIR PERFIL", Azul, Color.White, {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, TIKTOK_URL) }
                context.startActivity(android.content.Intent.createChooser(send, "Compartir perfil"))
            })
        }
        item { BigButton("PREPARAR VÍDEO VERTICAL 9:16", Amarillo, Color.Black, onVertical) }
        item { Text("La app no publica sola en TikTok: exporta tu vídeo y súbelo desde TikTok.", color = Secundario, fontSize = 11.sp) }
    }
}
