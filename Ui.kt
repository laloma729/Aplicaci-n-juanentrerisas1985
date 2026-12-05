package com.juanentrerisas.editor

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Fondo = Color(0xFF050810)
val PanelColor = Color(0xFF0B1730)
val Amarillo = Color(0xFFFFD400)
val Rojo = Color(0xFFE5262F)
val Azul = Color(0xFF1E6BFF)
val Texto = Color(0xFFEAF0FF)
val Secundario = Color(0xFF9AA7C2)

@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(PanelColor).border(1.dp, Color(0xFF22345C), RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title, color = Amarillo, fontWeight = FontWeight.Black, fontSize = 15.sp)
        content()
    }
}

@Composable
fun BigButton(label: String, bg: Color, fg: Color, enabled: Boolean = true, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 52.dp), shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg, disabledContainerColor = Color(0xFF2A3248), disabledContentColor = Secundario)
    ) { Text(label, fontWeight = FontWeight.Black, fontSize = 14.sp) }
}

@Composable
fun Chips(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected, onClick = { onSelect(option) }, label = { Text(option, fontSize = 13.sp) },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Amarillo, selectedLabelColor = Color.Black, labelColor = Texto)
            )
        }
    }
}

@Composable
fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Text(label, color = Secundario, fontSize = 12.sp)
    Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
}

@Composable
fun Field(value: String, label: String, modifier: Modifier = Modifier.fillMaxWidth(), onChange: (String) -> Unit) {
    OutlinedTextField(
        value, onChange, label = { Text(label) }, modifier = modifier,
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Amarillo, unfocusedBorderColor = Secundario, focusedLabelColor = Amarillo, unfocusedLabelColor = Secundario, focusedTextColor = Texto, unfocusedTextColor = Texto)
    )
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Texto, modifier = Modifier.weight(1f))
        Switch(checked, onChange)
    }
}

@Composable
fun WatermarkControls(wm: Watermark, onChange: (Watermark) -> Unit) {
    Section("MARCA DE AGUA") {
        SwitchRow("Poner mi marca", wm.enabled) { onChange(wm.copy(enabled = it)) }
        if (wm.enabled) {
            Chips(listOf("Logotipo", "Texto"), if (wm.useLogo) "Logotipo" else "Texto") { onChange(wm.copy(useLogo = it == "Logotipo")) }
            Chips(listOf("Arriba izq.", "Arriba dcha.", "Centro", "Abajo izq.", "Abajo dcha."), wm.position) { onChange(wm.copy(position = it)) }
            LabeledSlider("Tamaño: ${(wm.size * 100).toInt()} %", wm.size, 0.1f..0.5f) { onChange(wm.copy(size = it)) }
            LabeledSlider("Opacidad: ${(wm.alpha * 100).toInt()} %", wm.alpha, 0.15f..1f) { onChange(wm.copy(alpha = it)) }
        }
    }
}

data class Exported(val uri: Uri, val mime: String)

@Composable
fun ResultCard(result: Exported) {
    val context = LocalContext.current
    Section("✓ GUARDADO EN TU GALERÍA") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BigButton("ABRIR", Amarillo, Color.Black, modifier = Modifier.weight(1f)) { Media.open(context, result.uri, result.mime) }
            BigButton("COMPARTIR", Azul, Color.White, modifier = Modifier.weight(1f)) { Media.share(context, result.uri, result.mime) }
        }
        BigButton("ENVIAR A CAPCUT", Rojo, Color.White) { Media.capCut(context, result.uri, result.mime) }
    }
}
