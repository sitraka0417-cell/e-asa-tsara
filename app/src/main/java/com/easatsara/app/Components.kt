package com.easatsara.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val LocalOpenDrawer = compositionLocalOf<() -> Unit> { {} }

@Composable
fun EmojiBadge(emoji: String, color: Color, dia: Dp = 44.dp) {
    Box(
        Modifier.size(dia).clip(CircleShape).background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) { Text(emoji, fontSize = (dia.value * 0.5f).sp) }
}

@Composable
fun PageHeader(title: String, subtitle: String? = null, trailing: @Composable () -> Unit = {}) {
    val open = LocalOpenDrawer.current
    Box(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF0A2A66), Color(0xFF1D5FD0))))
    ) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(start = 8.dp, end = 16.dp, top = 10.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = open) { Icon(Icons.Filled.Menu, "Menu", tint = Color.White) }
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                if (subtitle != null) Text(subtitle, color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
            }
            trailing()
        }
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(4.dp).background(Gold))
    }
}

@Composable
fun SectionPill(text: String) {
    Surface(shape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp, topStart = 4.dp, bottomStart = 4.dp), color = Navy) {
        Text(text, Modifier.padding(horizontal = 14.dp, vertical = 6.dp), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
fun PickerField(label: String, value: String, trailing: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    var wasFocused by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = value, onValueChange = {}, readOnly = true, singleLine = true,
            label = { Text(label) },
            trailingIcon = { Text(trailing, Modifier.padding(end = 12.dp), fontSize = 18.sp) },
            modifier = Modifier.fillMaxWidth().onFocusChanged {
                if (it.isFocused && !wasFocused) onClick()
                wasFocused = it.isFocused
            }
        )
        Box(Modifier.matchParentSize().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick))
    }
}

@Composable
fun Ring(progress: Float, dia: Dp, color: Color, track: Color, label: String) {
    Box(Modifier.size(dia), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 14.dp.toPx()
            val inset = sw / 2f
            val arc = Size(this.size.width - sw, this.size.height - sw)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(sw, cap = StrokeCap.Round))
            drawArc(color, -90f, 360f * progress, false, Offset(inset, inset), arc, style = Stroke(sw, cap = StrokeCap.Round))
        }
        Text(label, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
}

@Composable
fun StatCard(emoji: String, label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Card(
        modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(4.dp), shape = RoundedCornerShape(20.dp)
    ) {
        Column {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(50.dp).border(2.dp, Gold, CircleShape).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(color.copy(alpha = 0.95f), Navy))),
                    contentAlignment = Alignment.Center
                ) { Text(emoji, fontSize = 24.sp) }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                }
            }
            Box(Modifier.fillMaxWidth().height(6.dp).background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.25f), color))))
        }
    }
}

@Composable
fun Confirm(title: String, text: String, yes: String = "Supprimer", onYes: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) }, text = { Text(text) },
        confirmButton = { TextButton(onClick = onYes) { Text(yes, color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
fun ThemeToggle(mode: Int, onChange: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(4.dp)
    ) {
        listOf(1 to "☀️ Clair", 2 to "🌙 Sombre", 3 to "🌫️ Gris", 0 to "⚙️ Auto").forEach { (v, label) ->
            val sel = mode == v
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                    .background(if (sel) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .clickable { onChange(v) }.padding(vertical = 9.dp),
                contentAlignment = Alignment.Center
            ) { Text(label, fontSize = 11.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, maxLines = 1) }
        }
    }
}
