package com.juanentrerisas.editor

import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

private data class Entrada(val titulo: String, val icono: androidx.compose.ui.graphics.vector.ImageVector, val estado: Int, val destino: Int, val nota: String)

@Composable fun HomeScreen(onGo: (Int) -> Unit, onSettings: () -> Unit) {
    val context = LocalContext.current
    val entradas = listOf(
        Entrada("Editar vídeo", Icons.Default.Movie, 0, 1, "Clips, cortes y música"),
        Entrada("Editar foto", Icons.Default.Image, 0, 2, "Recorte, ajustes, JPG"),
        Entrada("Editor de cómic", Icons.Default.AutoStories, 0, 3, "Viñetas y bocadillos"),
        Entrada("Mis proyectos", Icons.Default.Folder, 0, 4, "Reabrir y seguir"),
        Entrada("Mi TikTok", Icons.Default.PlayArrow, 0, 5, "Perfil y compartir"),
        Entrada("Ajustes", Icons.Default.Settings, 0, -1, "Calidad de exportación")
    )
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(PanelColor).border(2.dp, Amarillo, RoundedCornerShape(16.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(BitmapFactory.decodeResource(context.resources, R.drawable.logo_juan).asImageBitmap(), null, Modifier.size(110.dp).clip(RoundedCornerShape(12.dp)))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("MI EDITOR PRIVADO", color = Amarillo, fontWeight = FontWeight.Black, fontSize = 20.sp)
                    Text("CREA · EDITA · DIBUJA · DISEÑA · COMPARTE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    Text("@juanentrerisas1985", color = Rojo, fontWeight = FontWeight.Black, fontSize = 13.sp)
                }
            }
        }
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
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(PanelColor).border(2.dp, borde, RoundedCornerShape(14.dp)).clickable(enabled = activo) { onClick() }.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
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

@Composable fun TikTokScreen(onVertical: () -> Unit) {
    val context = LocalContext.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Section("MI TIKTOK") { Text("@juanentrerisas1985", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp); Text(TIKTOK_URL, color = Secundario, fontSize = 12.sp) } }
        item { BigButton("ABRIR MI TIKTOK", Rojo, Color.White) { abrirTikTok(context) } }
        item {
            BigButton("COPIAR ENLACE", Azul, Color.White) {
                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("TikTok", TIKTOK_URL))
                Toast.makeText(context, "Enlace copiado", Toast.LENGTH_SHORT).show()
            }
        }
        item {
            BigButton("COMPARTIR PERFIL", Azul, Color.White) {
                val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, TIKTOK_URL) }
                context.startActivity(android.content.Intent.createChooser(send, "Compartir perfil"))
            }
        }
        item { BigButton("PREPARAR VÍDEO VERTICAL 9:16", Amarillo, Color.Black) { onVertical() } }
        item { Text("La app no publica sola en TikTok: exporta tu vídeo y súbelo desde TikTok.", color = Secundario, fontSize = 11.sp) }
    }
}

