@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.easatsara.app

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

private fun donYear(r: Rec): Int {
    val t = parseDate(r.data["date"]) ?: return r.year
    return Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.YEAR)
}

private fun donMonth(r: Rec): Int {
    val t = parseDate(r.data["date"]) ?: return -1
    return Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.MONTH)
}

@Composable
fun FinanceDashScreen(vm: AppVM) {
    val cs = MaterialTheme.colorScheme
    val y = vm.year
    val cur = vm.donAll.filter { donYear(it) == y }
    val prev = vm.donAll.filter { donYear(it) == y - 1 }
    fun monthly(l: List<Rec>, key: String) = DoubleArray(12).also { a -> l.forEach { r -> val m = donMonth(r); if (m in 0..11) a[m] += num(r.data[key]) } }
    val verCur = monthly(cur, "versement")
    val verPrev = monthly(prev, "versement")
    val totVer = verCur.sum()
    val dimes = cur.sumOf { num(it.data["dimes"]) }
    val offs = cur.sumOf { num(it.data["off_fed"]) + num(it.data["off_fed_plan"]) }
    val objDime = vm.objective("obj_dime", y)
    val objOff = vm.objective("obj_off", y)
    var dlg by remember { mutableStateOf(false) }
    val mx = Math.max(1.0, Math.max(verCur.maxOrNull() ?: 0.0, verPrev.maxOrNull() ?: 0.0))
    val byChurch = cur.groupBy { it.data["eglise"].orEmpty().ifBlank { "—" } }.map { (n, l) ->
        Triple(n, l.sumOf { num(it.data["dimes"]) }, l.sumOf { num(it.data["off_fed"]) + num(it.data["off_fed_plan"]) })
    }.sortedByDescending { it.second + it.third }
    Scaffold(topBar = { KomTopBar("📈 Suivi des versements", "Année $y · calculé automatiquement", { vm.pop() }) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryChip("DÎMES", fmtN(dimes) + " Ar", Color(0xFF2E9E57))
                    SummaryChip("OFFRANDES FÉD.", fmtN(offs) + " Ar", Color(0xFFE0A526))
                    SummaryChip("VERSEMENT TOTAL", fmtN(totVer) + " Ar", Color(0xFF3B5BA9))
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = cs.surface), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🎯 Objectifs $y", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            TextButton(onClick = { dlg = true }) { Text("Modifier") }
                        }
                        listOf(Triple("Dîme", objDime.toDouble(), dimes), Triple("Offrandes", objOff.toDouble(), offs)).forEach { (n, obj, got) ->
                            val frac = if (obj > 0) (got / obj).toFloat().coerceIn(0f, 1f) else 0f
                            Text("$n : ${fmtN(got)} / ${fmtN(obj)} Ar  (${pctText(got, obj)})", fontWeight = FontWeight.SemiBold)
                            LinearProgressIndicator(progress = { frac }, Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)))
                            Text("Rattrapage : ${fmtN(Math.max(0.0, obj - got))} Ar (${pctText(Math.max(0.0, obj - got), obj)})", fontSize = 12.sp, color = cs.onSurfaceVariant)
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = cs.surface), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Versement par trimestre", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        for (t in 0 until 4) {
                            val s = verCur[t * 3] + verCur[t * 3 + 1] + verCur[t * 3 + 2]
                            Row {
                                Text("Trimestre ${t + 1}", Modifier.weight(1f))
                                Text("${fmtN(s)} Ar", fontWeight = FontWeight.Bold)
                                Text("  ${pctText(s, totVer)}", color = cs.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = cs.surface), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Comparaison ${y - 1} → $y", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        for (i in 0 until 12) {
                            val diff = verCur[i] - verPrev[i]
                            Column {
                                Row {
                                    Text(MONTHS[i], Modifier.weight(1f), fontSize = 13.sp)
                                    Text((if (diff >= 0) "▲ " else "▼ ") + fmtN(Math.abs(diff)), fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                        color = if (diff >= 0) Color(0xFF2E9E57) else Color(0xFFD33A3A))
                                }
                                Box(Modifier.fillMaxWidth(((verPrev[i] / mx).toFloat()).coerceIn(0.01f, 1f)).height(5.dp).background(cs.outline))
                                Spacer(Modifier.height(2.dp))
                                Box(Modifier.fillMaxWidth(((verCur[i] / mx).toFloat()).coerceIn(0.01f, 1f)).height(7.dp).background(Color(0xFF3B5BA9)))
                            }
                        }
                        Text("Gris : ${y - 1} · Bleu : $y", fontSize = 11.sp, color = cs.onSurfaceVariant)
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = cs.surface), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Par église", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        if (byChurch.isEmpty()) Text("Aucun don enregistré.", color = cs.onSurfaceVariant)
                        byChurch.forEach { (n, d, o) ->
                            Row {
                                Text(n, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${fmtN(d)} + ${fmtN(o)}", fontSize = 12.sp, color = cs.onSurfaceVariant)
                                Text("  ${fmtN(d + o)}", fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                            }
                        }
                    }
                }
            }
        }
    }
    if (dlg) {
        var a by remember { mutableStateOf(if (objDime > 0) objDime.toString() else "") }
        var b by remember { mutableStateOf(if (objOff > 0) objOff.toString() else "") }
        AlertDialog(
            onDismissRequest = { dlg = false }, title = { Text("Objectifs $y (Ar)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(a, { a = it.filter { c -> c.isDigit() } }, label = { Text("Objectif dîme annuel") }, singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(b, { b = it.filter { c -> c.isDigit() } }, label = { Text("Objectif offrandes annuel") }, singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.setObjective("obj_dime", y, a.toLongOrNull() ?: 0L)
                    vm.setObjective("obj_off", y, b.toLongOrNull() ?: 0L)
                    dlg = false
                }) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { dlg = false }) { Text("Annuler") } }
        )
    }
}
