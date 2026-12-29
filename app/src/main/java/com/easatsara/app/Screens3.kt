@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.easatsara.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val PALETTE = listOf(
    Color(0xFF5B9BD5), Color(0xFFED7D31), Color(0xFFA5A5A5), Color(0xFFFFC000), Color(0xFF4472C4),
    Color(0xFF70AD47), Color(0xFF264478), Color(0xFF9E480E), Color(0xFF636363), Color(0xFF997300)
)

@Composable
fun RecapBapScreen(vm: AppVM) {
    val ctx = LocalContext.current
    val all = vm.baptisesAll
    val years = all.map { bapYear(it) }.distinct().sortedDescending()
    var sel by rememberSaveable { mutableStateOf<Int?>(null) }
    val r = bapRecap(all, sel)
    val cs = MaterialTheme.colorScheme
    val triColors = listOf(Color(0xFF3B5BA9), Color(0xFF2E9E57), Color(0xFFE0A526), Color(0xFFD33A3A))
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("💧 Récap baptêmes", fontSize = 18.sp) },
            navigationIcon = { IconButton(onClick = { vm.pop() }) { Icon(Icons.Filled.ArrowBack, "Retour") } },
            actions = {
                IconButton(onClick = {
                    try {
                        Exporter.share(ctx, Exporter.recapBap(ctx, all, sel, vm.profile), "application/pdf")
                    } catch (e: Throwable) {
                        vm.toast("Export impossible : ${e.message}")
                    }
                }) { Icon(Icons.Filled.Share, "Exporter en PDF") }
            },
            colors = topColors
        )
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = sel == null, onClick = { sel = null }, label = { Text("Toutes les années") })
                    years.forEach { y -> FilterChip(selected = sel == y, onClick = { sel = y }, label = { Text("$y") }) }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (row in 0 until 2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (col in 0 until 2) {
                                val i = row * 2 + col
                                Card(
                                    Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = cs.surface),
                                    elevation = CardDefaults.cardElevation(3.dp), shape = RoundedCornerShape(16.dp)
                                ) {
                                    Row {
                                        Box(Modifier.width(6.dp).height(78.dp).background(triColors[i]))
                                        Column(Modifier.padding(12.dp)) {
                                            Text("${i + 1}${if (i == 0) "er" else "ème"} Trimestre", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant)
                                            Text("${r.tri[i]}", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = triColors[i])
                                            Text(pctText(r.tri[i].toDouble(), r.total.toDouble()), fontSize = 12.sp, color = cs.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Card(
                        Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Navy),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("TOTAL DE BAPTÊME", Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold)
                            Text("${r.total}", color = Gold, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = cs.surface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Baptêmes par église", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(10.dp))
                        if (r.total == 0) {
                            Text("Aucun baptême enregistré pour cette période.", color = cs.onSurfaceVariant)
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Canvas(Modifier.size(130.dp)) {
                                    val sw = 26.dp.toPx()
                                    val arc = Size(this.size.width - sw, this.size.height - sw)
                                    var start = -90f
                                    r.churches.forEachIndexed { i, p ->
                                        val sweep = 360f * p.second / r.total
                                        drawArc(PALETTE[i % PALETTE.size], start, sweep, false, Offset(sw / 2f, sw / 2f), arc, style = Stroke(sw))
                                        start += sweep
                                    }
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    r.churches.forEachIndexed { i, p ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(10.dp).clip(CircleShape).background(PALETTE[i % PALETTE.size]))
                                            Spacer(Modifier.width(6.dp))
                                            Text(p.first, Modifier.weight(1f, fill = false), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Spacer(Modifier.width(8.dp))
                                            Text("${p.second}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = cs.surface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Diagramme par trimestre", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(10.dp))
                        val mx = Math.max(1, r.tri.maxOrNull() ?: 1)
                        Row(Modifier.fillMaxWidth().height(170.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                            for (i in 0 until 4) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                                    Text("${r.tri[i]}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Box(
                                        Modifier.width(44.dp).height((120f * r.tri[i] / mx).dp.coerceAtLeast(3.dp))
                                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)).background(triColors[i])
                                    )
                                    Text("T${i + 1}", fontSize = 12.sp, color = cs.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = cs.surface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Row {
                            Text("ÉGLISE", Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant)
                            Text("NBR BAPTÊME", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant)
                        }
                        r.churches.forEach { p ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Text(p.first, Modifier.weight(1f))
                                Text("${p.second}", fontWeight = FontWeight.Bold)
                            }
                            Box(Modifier.fillMaxWidth().height(0.5.dp).background(cs.outline.copy(alpha = 0.3f)))
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Text("Total de baptême", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            Text("${r.total}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RecapTourScreen(vm: AppVM) {
    val ctx = LocalContext.current
    val all = vm.tourAll
    val years = all.map { tourYear(it) }.distinct().sortedDescending()
    var sel by rememberSaveable { mutableStateOf<Int?>(null) }
    val r = tourRecap(all, sel)
    val cs = MaterialTheme.colorScheme
    val triColors = listOf(Color(0xFF3B5BA9), Color(0xFF2E9E57), Color(0xFFE0A526), Color(0xFFD33A3A))
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("🗓️ Récap tournées", fontSize = 18.sp) },
            navigationIcon = { IconButton(onClick = { vm.pop() }) { Icon(Icons.Filled.ArrowBack, "Retour") } },
            actions = {
                IconButton(onClick = {
                    try {
                        Exporter.share(ctx, Exporter.recapTour(ctx, all, sel, vm.profile), "application/pdf")
                    } catch (e: Throwable) {
                        vm.toast("Export impossible : ${e.message}")
                    }
                }) { Icon(Icons.Filled.Share, "Exporter en PDF") }
            },
            colors = topColors
        )
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = sel == null, onClick = { sel = null }, label = { Text("Toutes les années") })
                    years.forEach { y -> FilterChip(selected = sel == y, onClick = { sel = y }, label = { Text("$y") }) }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (row in 0 until 2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (col in 0 until 2) {
                                val i = row * 2 + col
                                Card(
                                    Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = cs.surface),
                                    elevation = CardDefaults.cardElevation(3.dp), shape = RoundedCornerShape(16.dp)
                                ) {
                                    Row {
                                        Box(Modifier.width(6.dp).height(78.dp).background(triColors[i]))
                                        Column(Modifier.padding(12.dp)) {
                                            Text("${i + 1}${if (i == 0) "er" else "ème"} Trimestre", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant)
                                            Text("${r.tri[i]}", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = triColors[i])
                                            Text(pctText(r.tri[i].toDouble(), r.total.toDouble()), fontSize = 12.sp, color = cs.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Card(
                        Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Navy),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("TOTAL DE TOURNÉES", Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold)
                            Text("${r.total}", color = Gold, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = cs.surface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Nombre de tournées par église", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(10.dp))
                        if (r.total == 0) {
                            Text("Aucune tournée enregistrée pour cette période.", color = cs.onSurfaceVariant)
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Canvas(Modifier.size(130.dp)) {
                                    val sw = 26.dp.toPx()
                                    val arc = Size(this.size.width - sw, this.size.height - sw)
                                    var start = -90f
                                    r.churches.forEachIndexed { i, p ->
                                        val sweep = 360f * p.second / r.total
                                        drawArc(PALETTE[i % PALETTE.size], start, sweep, false, Offset(sw / 2f, sw / 2f), arc, style = Stroke(sw))
                                        start += sweep
                                    }
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    r.churches.forEachIndexed { i, p ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(Modifier.size(10.dp).clip(CircleShape).background(PALETTE[i % PALETTE.size]))
                                            Spacer(Modifier.width(6.dp))
                                            Text(p.first, Modifier.weight(1f, fill = false), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Spacer(Modifier.width(8.dp))
                                            Text("${p.second}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = cs.surface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Diagramme par trimestre", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Spacer(Modifier.height(10.dp))
                        val mx = Math.max(1, r.tri.maxOrNull() ?: 1)
                        Row(Modifier.fillMaxWidth().height(170.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
                            for (i in 0 until 4) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                                    Text("${r.tri[i]}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Box(
                                        Modifier.width(44.dp).height((120f * r.tri[i] / mx).dp.coerceAtLeast(3.dp))
                                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)).background(triColors[i])
                                    )
                                    Text("T${i + 1}", fontSize = 12.sp, color = cs.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = cs.surface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Row {
                            Text("ÉGLISE", Modifier.weight(1f), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant)
                            Text("NBR DE TOURNÉES", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = cs.onSurfaceVariant)
                        }
                        r.churches.forEach { p ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Text(p.first, Modifier.weight(1f))
                                Text("${p.second}", fontWeight = FontWeight.Bold)
                            }
                            Box(Modifier.fillMaxWidth().height(0.5.dp).background(cs.outline.copy(alpha = 0.3f)))
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Text("Total de tournées", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                            Text("${r.total}", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}


@Composable
fun RecapEdsScreen(vm: AppVM) {
    val ctx = LocalContext.current
    val rows = edsRecapAuto(vm.year, vm.telovolana, vm.komandy, vm.records)
    val cs = MaterialTheme.colorScheme
    val tc = listOf(Color(0xFF92D050), Color(0xFFFFE699), Color(0xFFB4C6E7), Color(0xFFF4B183))
    val tn = listOf("1ère trimestre", "2ème trimestre", "3ème trimestre", "4ème trimestre")
    val cc = listOf(Color(0xFF3B5BA9), Color(0xFF2E9E57), Color(0xFF9A7B12), Color(0xFFD33A3A))
    val totN = DoubleArray(4) { t -> rows.sumOf { it.naf[t] } }
    val totM = DoubleArray(4) { t -> rows.sumOf { it.mam[t] } }
    val labelW = 150.dp
    val cellW = 62.dp
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("📊 RECAP EDS · ${vm.year}", fontSize = 18.sp) },
            navigationIcon = { IconButton(onClick = { vm.pop() }) { Icon(Icons.Filled.ArrowBack, "Retour") } },
            actions = {
                IconButton(onClick = {
                    try {
                        Exporter.share(ctx, Exporter.recapEds(ctx, rows, vm.year, vm.profile), "application/pdf")
                    } catch (e: Throwable) {
                        vm.toast("Export impossible : ${e.message}")
                    }
                }) { Icon(Icons.Filled.Share, "Exporter en PDF") }
            },
            colors = topColors
        )
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Rempli automatiquement : Nafarana = kômandy « Lesona Malagasy » (Komandy Sekoly Sabata) ; Mambra = « Classe SS TAMI ». Année ${vm.year}.",
                fontSize = 12.sp, color = cs.onSurfaceVariant
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { vm.push(Screen.Kom("home")) }, label = { Text("🛒 Komandy") })
                AssistChip(onClick = { vm.openList("classe_ss") }, label = { Text("🏫 Classe SS TAMI") })
            }
            Card(colors = CardDefaults.cardColors(containerColor = cs.surface), shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(3.dp)) {
                Column(Modifier.horizontalScroll(rememberScrollState())) {
                    Row {
                        Box(Modifier.width(labelW).height(30.dp))
                        for (t in 0 until 4) {
                            Box(Modifier.width(cellW * 3).height(30.dp).background(tc[t]), contentAlignment = Alignment.Center) {
                                Text(tn[t].uppercase(), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF111111))
                            }
                        }
                    }
                    Row(Modifier.background(Navy)) {
                        Text("KILASY", Modifier.width(labelW).padding(8.dp), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        for (t in 0 until 4) {
                            listOf("Nafarana", "Mambra", "%").forEach { h ->
                                Text(h, Modifier.width(cellW).padding(vertical = 8.dp), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            }
                        }
                    }
                    rows.forEachIndexed { i, r ->
                        Row(Modifier.background(if (i % 2 == 0) cs.surface else cs.surfaceVariant.copy(alpha = 0.45f)), verticalAlignment = Alignment.CenterVertically) {
                            Text(r.label, Modifier.width(labelW).padding(8.dp), fontSize = 12.sp)
                            for (t in 0 until 4) {
                                val vals = listOf(if (r.naf[t] == 0.0) "-" else fmt(r.naf[t]), if (r.mam[t] == 0.0) "-" else fmt(r.mam[t]), pctText(r.naf[t], r.mam[t]))
                                vals.forEach { v -> Text(v, Modifier.width(cellW).padding(vertical = 8.dp), fontSize = 12.sp, textAlign = TextAlign.Center) }
                            }
                        }
                    }
                    Row(Modifier.background(cs.primaryContainer), verticalAlignment = Alignment.CenterVertically) {
                        Text("Totaliny :", Modifier.width(labelW).padding(8.dp), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        for (t in 0 until 4) {
                            listOf(fmt(totN[t]), fmt(totM[t]), pctText(totN[t], totM[t])).forEach { v ->
                                Text(v, Modifier.width(cellW).padding(vertical = 10.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
            Text("POURCENTAGE ET NOMBRE DE COMMANDE EDS", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (row in 0 until 2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        for (col in 0 until 2) {
                            val t = row * 2 + col
                            Card(Modifier.weight(1f), colors = CardDefaults.cardColors(containerColor = cs.surface), shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(3.dp)) {
                                Row {
                                    Box(Modifier.width(6.dp).height(76.dp).background(cc[t]))
                                    Column(Modifier.padding(12.dp)) {
                                        Text("Trimestre ${listOf("I", "II", "III", "IV")[t]}", fontWeight = FontWeight.Bold, color = cc[t], fontSize = 13.sp)
                                        Text(pctText(totN[t], totM[t]), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = cc[t])
                                        Text(fmt(totN[t]), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun EvalEdsScreen(vm: AppVM) {
    val cs = MaterialTheme.colorScheme
    var tr by rememberSaveable { mutableStateOf(0) }
    val tels = vm.telovolana.filter { it.taona == vm.year && (tr == 0 || it.trimestre == tr) }.map { it.id }.toSet()
    val nameOf = vm.fiangonana.associate { it.id to it.anarana }
    class EvRow(var kom: Int = 0, var qty: Int = 0, var livre: Int = 0, var total: Long = 0, var paid: Long = 0)
    val rows = LinkedHashMap<String, EvRow>()
    vm.komandy.filter { it.telovolanaId in tels }.forEach { k ->
        val n = nameOf[k.fiangonanaId] ?: "—"
        val r = rows.getOrPut(n) { EvRow() }
        val q = k.lines.sumOf { it.isany }
        r.kom++; r.qty += q; if (k.livre) r.livre += q; r.total += k.totaly; r.paid += k.efaVoaloa
    }
    val list = rows.entries.sortedBy { it.key.lowercase() }
    val tq = list.sumOf { it.value.qty }
    val tl = list.sumOf { it.value.livre }
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("📈 Tableau d'évaluation · ${vm.year}", fontSize = 18.sp) },
            navigationIcon = { IconButton(onClick = { vm.pop() }) { Icon(Icons.Filled.ArrowBack, "Retour") } },
            colors = topColors
        )
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Text("Rempli automatiquement à partir des kômandy : isany nafarana, voaray (livrés), % et paiements par fiangonana.", fontSize = 12.sp, color = cs.onSurfaceVariant)
            }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tr == 0, onClick = { tr = 0 }, label = { Text("Toute l'année") })
                    (1..4).forEach { t -> FilterChip(selected = tr == t, onClick = { tr = t }, label = { Text("Trimestre $t") }) }
                }
            }
            item {
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Navy), shape = RoundedCornerShape(16.dp)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("LIVRÉ / COMMANDÉ", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            Text("$tl / $tq", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(pctText(tl.toDouble(), tq.toDouble()), color = Gold, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (list.isEmpty()) item { Text("Aucune kômandy pour cette période.", color = cs.onSurfaceVariant) }
            items(list.size) { i ->
                val e = list[i]
                val r = e.value
                val frac = if (r.qty > 0) r.livre.toFloat() / r.qty else 0f
                Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = cs.surface), shape = RoundedCornerShape(16.dp), elevation = CardDefaults.cardElevation(2.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(e.key, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(pctText(r.livre.toDouble(), r.qty.toDouble()), fontWeight = FontWeight.Bold, color = cs.primary)
                        }
                        Spacer(Modifier.height(6.dp))
                        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(cs.surfaceVariant)) {
                            Box(Modifier.fillMaxWidth(frac.coerceIn(0.01f, 1f)).fillMaxHeight().clip(RoundedCornerShape(5.dp)).background(Color(0xFF2E9E57)))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Kômandy ${r.kom} · Nafarana ${r.qty} · Voaray ${r.livre}", fontSize = 13.sp)
                        Text("Totaliny ${r.total.ar()} · Voaloa ${r.paid.ar()} · Mbola ${(r.total - r.paid).ar()}", fontSize = 12.sp, color = cs.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
