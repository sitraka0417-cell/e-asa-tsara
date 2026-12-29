@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.easatsara.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

private val BURG = Color(0xFF8E2447)

@Composable
fun KomTopBar(title: String, subtitle: String?, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = {
            Column {
                Text(title, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle != null) Text(subtitle, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Color.White.copy(alpha = 0.8f))
            }
        },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Miverina") } },
        actions = actions, colors = topColors
    )
}

@Composable
fun InputDialog(
    title: String, label: String, initial: String = "", ok: String = "Eny", keyboard: KeyboardType = KeyboardType.Text,
    suggestions: List<String> = emptyList(), onOk: (String) -> Unit, onDismiss: () -> Unit
) {
    var v by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = v, onValueChange = { v = it }, label = { Text(label) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboard,
                        capitalization = if (keyboard == KeyboardType.Text) KeyboardCapitalization.Words else KeyboardCapitalization.None
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (suggestions.isNotEmpty()) {
                    Text("Atolotra:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestions.take(15).forEach { s -> AssistChip(onClick = { v = s }, label = { Text(s) }) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onOk(v.trim()) }) { Text(ok) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Foano") } }
    )
}

@Composable
fun KomRouter(vm: AppVM, s: Screen.Kom) {
    when (s.page) {
        "fi" -> KomFiangonanaScreen(vm, s.tid)
        "list" -> KomListScreen(vm, s.tid, s.fid)
        "edit" -> KomEditScreen(vm, s.tid, s.fid, s.kid)
        "recap" -> KomRecapScreen(vm, s.tid, s.fid)
        "eval" -> EvalEdsScreen(vm)
        else -> KomHomeScreen(vm)
    }
}

// ---------------- Telovolana ----------------
@Composable
fun KomHomeScreen(vm: AppVM) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var add by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<Telovolana?>(null) }
    var menu by remember { mutableStateOf(false) }
    val cat = Catalog.data
    Scaffold(
        topBar = {
            KomTopBar("Komandy Sekoly Sabata", "Katalaogy v${cat.version} · ${cat.products.size} entana", { vm.pop() }) {
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Hafa") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text("🔄 Havaozina ny vidiny") }, onClick = {
                            menu = false
                            scope.launch { vm.toast(Catalog.refresh(ctx)) }
                        })
                        DropdownMenuItem(text = { Text("📊 RECAP EDS") }, onClick = { menu = false; vm.push(Screen.Recap("eds")) })
                        DropdownMenuItem(text = { Text("📈 Tableau d'évaluation") }, onClick = { menu = false; vm.push(Screen.Kom("eval")) })
                    }
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { add = true }, containerColor = Gold, contentColor = Navy,
                icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Telovolana vaovao") }
            )
        }
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (vm.telovolana.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🛒", fontSize = 52.sp)
                    Text("Tsy mbola misy telovolana", fontWeight = FontWeight.Bold)
                    Text("Tsindrio « Telovolana vaovao » raha hanomboka.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(vm.telovolana, key = { it.id }) { t ->
                val ks = vm.komandy.filter { it.telovolanaId == t.id }
                val nf = vm.fiangonana.count { it.telovolanaId == t.id }
                Card(
                    Modifier.fillMaxWidth().clickable { vm.push(Screen.Kom("fi", t.id)) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(3.dp), shape = RoundedCornerShape(16.dp)
                ) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(46.dp).clip(CircleShape).background(BURG), contentAlignment = Alignment.Center) {
                            Text("T${t.trimestre}", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(telovolanaTitle(t), fontWeight = FontWeight.Bold)
                            Text("$nf fiangonana · ${ks.size} kômandy", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(ks.sumOf { it.totaly }.ar(), fontWeight = FontWeight.SemiBold, color = BURG)
                        }
                        IconButton(onClick = { del = t }) { Icon(Icons.Filled.Delete, "Hamafa", tint = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
    if (add) {
        val cur = Calendar.getInstance().get(Calendar.YEAR)
        var yy by remember { mutableStateOf(vm.year) }
        var tt by remember { mutableStateOf(1) }
        AlertDialog(
            onDismissRequest = { add = false }, title = { Text("Telovolana vaovao") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Taona", fontWeight = FontWeight.SemiBold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (cur - 1..cur + 3).forEach { y -> FilterChip(selected = yy == y, onClick = { yy = y }, label = { Text("$y") }) }
                    }
                    Text("Telovolana", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..4).forEach { q -> FilterChip(selected = tt == q, onClick = { tt = q }, label = { Text("T$q") }) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { vm.addTelovolana(yy, tt); add = false }) { Text("Ampio") }
            },
            dismissButton = { TextButton(onClick = { add = false }) { Text("Foano") } }
        )
    }
    del?.let { t ->
        Confirm("Fafana ve?", "${telovolanaTitle(t)} sy ny fiangonana sy kômandy rehetra ao aminy dia ho voafafa.", "Hamafa",
            onYes = { vm.deleteTelovolana(t); del = null }, onDismiss = { del = null })
    }
}

// ---------------- Fiangonana ----------------
@Composable
fun KomFiangonanaScreen(vm: AppVM, tid: String) {
    val t = vm.telovolana.firstOrNull { it.id == tid }
    var add by remember { mutableStateOf(false) }
    var ren by remember { mutableStateOf<Fiangonana?>(null) }
    var del by remember { mutableStateOf<Fiangonana?>(null) }
    var q by remember { mutableStateOf("") }
    val fis = vm.fiangonana.filter { it.telovolanaId == tid && (q.isBlank() || matchesQuery(q, it.anarana)) }.sortedBy { it.anarana.lowercase() }
    val previous = vm.fiangonana.map { it.anarana }.distinct().filter { n -> vm.fiangonana.none { it.telovolanaId == tid && it.anarana.equals(n, true) } }.sorted()
    Scaffold(
        topBar = {
            KomTopBar(t?.let { telovolanaTitle(it) } ?: "Fiangonana", "Fiangonana rehetra", { vm.pop() }) {
                TextButton(onClick = { vm.push(Screen.Kom("recap", tid, "")) }) { Text("📊 Recap", color = Color.White) }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { add = true }, containerColor = Gold, contentColor = Navy,
                icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Fiangonana vaovao") }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(value = q, onValueChange = { q = it }, singleLine = true, placeholder = { Text("Hikaroka fiangonana") }, modifier = Modifier.fillMaxWidth())
            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (fis.isEmpty()) item { Text("Tsy mbola misy fiangonana.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp)) }
                items(fis, key = { it.id }) { f ->
                    val ks = vm.komandy.filter { it.fiangonanaId == f.id }
                    Card(
                        Modifier.fillMaxWidth().clickable { vm.push(Screen.Kom("list", tid, f.id)) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.cardElevation(2.dp)
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(f.anarana, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Text("${ks.size} kômandy · efa voaloa ${ks.sumOf { it.efaVoaloa }.ar()}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(ks.sumOf { it.totaly }.ar(), fontWeight = FontWeight.SemiBold, color = BURG)
                            }
                            IconButton(onClick = { ren = f }) { Icon(Icons.Filled.Edit, "Hanova anarana") }
                            IconButton(onClick = { del = f }) { Icon(Icons.Filled.Delete, "Hamafa", tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
    }
    if (add) InputDialog("Fiangonana vaovao", "Anaran'ny fiangonana", suggestions = previous, ok = "Ampio",
        onOk = { if (it.isNotBlank()) vm.addFiangonana(tid, it); add = false }, onDismiss = { add = false })
    ren?.let { f ->
        InputDialog("Hanova anarana", "Anarana", initial = f.anarana, ok = "Tehirizo",
            onOk = { if (it.isNotBlank()) vm.renameFiangonana(f.id, it); ren = null }, onDismiss = { ren = null })
    }
    del?.let { f ->
        Confirm("Fafana ve?", "${f.anarana} sy ny kômandy rehetra ao aminy dia ho voafafa.", "Hamafa",
            onYes = { vm.deleteFiangonana(f); del = null }, onDismiss = { del = null })
    }
}

// ---------------- Lisitry ny kômandy ----------------
@Composable
fun KomListScreen(vm: AppVM, tid: String, fid: String) {
    val t = vm.telovolana.firstOrNull { it.id == tid }
    val f = vm.fiangonana.firstOrNull { it.id == fid }
    var q by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var del by remember { mutableStateOf<Komandy?>(null) }
    val all = vm.komandy.filter { it.fiangonanaId == fid }
    val shown = all.filter { k ->
        (q.isBlank() || matchesQuery(q, k.mpanjifa, k.telefona)) && when (filter) {
            "livre" -> k.livre
            "nolivre" -> !k.livre
            "voaloa" -> k.voaloa
            "nopaid" -> !k.voaloa
            else -> true
        }
    }.sortedBy { it.mpanjifa.lowercase() }
    Scaffold(
        topBar = {
            KomTopBar(f?.anarana ?: "Kômandy", t?.let { telovolanaTitle(it) }, { vm.pop() }) {
                TextButton(onClick = { vm.push(Screen.Kom("recap", tid, fid)) }) { Text("📊 Recap", color = Color.White) }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { vm.push(Screen.Kom("edit", tid, fid, "")) }, containerColor = Gold, contentColor = Navy,
                icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Kômandy vaovao") }
            )
        }
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryChip("KÔMANDY", "${all.size}", BURG)
                SummaryChip("TOTALINY", all.sumOf { it.totaly }.ar(), BURG)
                SummaryChip("EFA VOALOA", all.sumOf { it.efaVoaloa }.ar(), Color(0xFF2E9E57))
                SummaryChip("MBOLA", all.sumOf { it.mbola }.ar(), Color(0xFFD33A3A))
            }
            OutlinedTextField(value = q, onValueChange = { q = it }, singleLine = true, placeholder = { Text("Hikaroka anarana na finday") }, modifier = Modifier.fillMaxWidth())
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("all" to "Rehetra", "livre" to "Voaray", "nolivre" to "Tsy voaray", "voaloa" to "Voaloa", "nopaid" to "Mbola tsy voaloa").forEach { (k, l) ->
                    FilterChip(selected = filter == k, onClick = { filter = k }, label = { Text(l) })
                }
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (shown.isEmpty()) item { Text("Tsy misy kômandy.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp)) }
                items(shown, key = { it.id }) { k ->
                    Card(
                        Modifier.fillMaxWidth().clickable { vm.push(Screen.Kom("edit", tid, fid, k.id)) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp),
                        elevation = CardDefaults.cardElevation(2.dp)
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(k.mpanjifa.ifBlank { "(tsy misy anarana)" }, fontWeight = FontWeight.Bold)
                                Text(listOf(k.telefona, k.daty).filter { it.isNotBlank() }.joinToString(" · "), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("${k.lines.sumOf { it.isany }} entana · ${k.totaly.ar()}", fontWeight = FontWeight.SemiBold, color = BURG)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(if (k.livre) "✅ Voaray" else "⏳ Tsy voaray", fontSize = 12.sp)
                                    Text(if (k.voaloa) "💰 Voaloa" else if (k.efaVoaloa > 0) "💰 Mbola ${k.mbola.ar()}" else "❌ Tsy voaloa", fontSize = 12.sp)
                                    if (k.pending) Text("☁️ miandry", fontSize = 12.sp)
                                }
                            }
                            IconButton(onClick = { del = k }) { Icon(Icons.Filled.Delete, "Hamafa", tint = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }
    }
    del?.let { k ->
        Confirm("Fafana ve?", "Ho voafafa ny kômandy an'i ${k.mpanjifa}.", "Hamafa",
            onYes = { vm.deleteKomandy(k.id); del = null }, onDismiss = { del = null })
    }
}

// ---------------- Famoronana / fanovana kômandy ----------------
fun factureLinesOf(ks: List<Komandy>): List<Forms.FLine> {
    val out = ArrayList<Forms.FLine>()
    var n = 0
    for (k in ks.sortedBy { it.mpanjifa.lowercase() }) {
        n++
        val lines = k.lines.sortedWith(compareBy({ catIndex(it.sokajy) }, { prodIndex(it.articleId) }, { it.anarana }))
        val paid = Forms.allocate(lines.map { it.sousTotal }, k.efaVoaloa)
        lines.forEachIndexed { i, l ->
            out.add(Forms.FLine(if (i == 0) n.toString() else "", if (i == 0) k.daty else "", if (i == 0) k.mpanjifa else "", l.anarana, l.vidiny, l.isany, l.sousTotal, paid[i]))
        }
    }
    return out
}

fun shortDate(): String = longDate(todayStr()).substringAfter(' ')

@Composable
fun KomEditScreen(vm: AppVM, tid: String, fid: String, kid: String) {
    val ctx = LocalContext.current
    val existing = remember(kid) { vm.komandy.firstOrNull { it.id == kid } }
    val f = vm.fiangonana.firstOrNull { it.id == fid }
    var mpanjifa by remember(kid) { mutableStateOf(existing?.mpanjifa ?: "") }
    var telefona by remember(kid) { mutableStateOf(existing?.telefona ?: "") }
    var livre by remember(kid) { mutableStateOf(existing?.livre ?: false) }
    var vola by remember(kid) { mutableStateOf(existing?.vola ?: 0L) }
    val lines = remember(kid) { mutableStateMapOf<String, Line>().apply { existing?.lines?.forEach { put(it.articleId, it) } } }
    fun sig() = listOf(mpanjifa, telefona, livre, vola, lines.values.sortedBy { it.articleId }.map { "${it.articleId}:${it.isany}:${it.vidiny}" })
    val initSig = remember(kid) { sig() }
    val dirty = sig() != initSig
    val total = lines.values.sumOf { it.sousTotal }
    val paidNow = maxOf(0L, minOf(vola, total))
    var picking by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf(false) }
    var leave by remember { mutableStateOf(false) }
    var partial by remember { mutableStateOf(false) }
    var qtyEdit by remember { mutableStateOf<String?>(null) }
    var delAsk by remember { mutableStateOf(false) }
    BackHandler(enabled = dirty) { leave = true }

    fun doSave() {
        if (mpanjifa.isBlank()) { vm.toast("Soraty ny anaran'ny mpanjifa."); return }
        if (lines.isEmpty()) { vm.toast("Mbola tsy misy entana."); return }
        vm.saveKomandy(
            Komandy(existing?.id ?: UUID.randomUUID().toString(), tid, fid, mpanjifa.trim(), telefona.trim(), existing?.daty ?: todayStr(),
                lines.values.toList(), livre, paidNow)
        )
        vm.toast("Voatahiry ✓")
        vm.pop()
    }

    Scaffold(
        topBar = {
            KomTopBar(if (existing == null) "Kômandy vaovao" else "Hanova kômandy", f?.anarana, { if (dirty) leave = true else vm.pop() }) {
                if (existing != null) {
                    TextButton(onClick = {
                        val ks = listOf(existing)
                        runCatching {
                            Exporter.share(ctx, Forms.facture(ctx, vm.profile, vm.email, f?.anarana ?: "", shortDate(), factureLinesOf(ks), "Facture_${slug(existing.mpanjifa)}.pdf"), "application/pdf")
                        }.onFailure { vm.toast("Tsy nahomby: ${it.message}") }
                    }) { Text("🧾", fontSize = 20.sp) }
                    IconButton(onClick = { delAsk = true }) { Icon(Icons.Filled.Delete, "Hamafa") }
                }
            }
        },
        bottomBar = {
            Surface(shadowElevation = 8.dp) {
                Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Totaliny", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(total.ar(), fontWeight = FontWeight.Bold, fontSize = 18.sp, color = BURG)
                    }
                    Button(onClick = { doSave() }, modifier = Modifier.height(50.dp)) { Text("Tehirizo", fontWeight = FontWeight.Bold) }
                }
            }
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = mpanjifa, onValueChange = { mpanjifa = it }, label = { Text("Anaran'ny mpanjifa") }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = telefona, onValueChange = { telefona = it }, label = { Text("Finday") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth()
            )
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp)) {
                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("📦 Efa voaray ny entana", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Switch(checked = livre, onCheckedChange = { livre = it })
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("💰 Fandoavam-bola", fontWeight = FontWeight.Bold)
                    Text("Efa voaloa: ${paidNow.ar()}  ·  Mbola: ${(total - paidNow).ar()}", fontSize = 13.sp)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = total > 0 && paidNow >= total, onClick = { vola = total }, label = { Text("Voaloa tanteraka") })
                        FilterChip(selected = paidNow in 1 until maxOf(total, 1L), onClick = { partial = true }, label = { Text("Voaloa ampahany") })
                        FilterChip(selected = paidNow == 0L, onClick = { vola = 0L }, label = { Text("Tsy mbola voaloa") })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { picking = true }, modifier = Modifier.weight(1f)) { Text("➕ Fidio entana") }
                OutlinedButton(onClick = { custom = true }, modifier = Modifier.weight(1f)) { Text("✏️ Entana hafa") }
            }
            if (lines.isEmpty()) Text("Mbola tsy misy entana voafidy.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            lines.values.sortedWith(compareBy({ catIndex(it.sokajy) }, { prodIndex(it.articleId) }, { it.anarana })).forEach { l ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(l.anarana, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text("${l.vidiny.fmtL()} × ${l.isany} = ${l.sousTotal.ar()}", fontSize = 12.sp, color = BURG)
                        }
                        OutlinedButton(onClick = { if (l.isany <= 1) lines.remove(l.articleId) else lines[l.articleId] = l.copy(isany = l.isany - 1) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(34.dp)) { Text("−") }
                        Text(
                            "${l.isany}",
                            Modifier.clip(RoundedCornerShape(8.dp)).clickable { qtyEdit = l.articleId }.padding(horizontal = 12.dp, vertical = 6.dp),
                            fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary
                        )
                        OutlinedButton(onClick = { lines[l.articleId] = l.copy(isany = l.isany + 1) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(34.dp)) { Text("+") }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (picking) KomPicker(Catalog.data, lines.toMap(), onCancel = { picking = false }) { res ->
        lines.clear(); lines.putAll(res); picking = false
    }
    if (custom) CustomItemDialog(onDismiss = { custom = false }) { name, price, qty ->
        val id = CUSTOM_PREFIX + UUID.randomUUID().toString()
        lines[id] = Line(id, name, CUSTOM_LABEL, price, qty)
        custom = false
    }
    qtyEdit?.let { id ->
        val l = lines[id]
        if (l != null) InputDialog("Isany", l.anarana, initial = l.isany.toString(), keyboard = KeyboardType.Number,
            onOk = { v ->
                val n = v.filter { it.isDigit() }.toIntOrNull() ?: 0
                if (n <= 0) lines.remove(id) else lines[id] = l.copy(isany = n)
                qtyEdit = null
            }, onDismiss = { qtyEdit = null })
    }
    if (partial) InputDialog("Vola efa voaloa", "Vola (Ar)", initial = if (paidNow > 0) paidNow.toString() else "", keyboard = KeyboardType.Number,
        onOk = { s -> vola = (s.filter { it.isDigit() }.toLongOrNull() ?: 0L).coerceIn(0L, total); partial = false }, onDismiss = { partial = false })
    if (leave) AlertDialog(
        onDismissRequest = { leave = false }, title = { Text("Misy fanovana tsy voatahiry") },
        text = { Text("Hotehirizina ve ny fanovana alohan'ny hiala?") },
        confirmButton = { TextButton(onClick = { leave = false; doSave() }) { Text("Tehirizo") } },
        dismissButton = { Row { TextButton(onClick = { leave = false }) { Text("Hijanona") }; TextButton(onClick = { leave = false; vm.pop() }) { Text("Aza tehirizina", color = MaterialTheme.colorScheme.error) } } }
    )
    if (delAsk && existing != null) Confirm("Fafana ve?", "Ho voafafa ny kômandy an'i ${existing.mpanjifa}.", "Hamafa",
        onYes = { vm.deleteKomandy(existing.id); delAsk = false; vm.pop() }, onDismiss = { delAsk = false })
}

@Composable
fun CustomItemDialog(onDismiss: () -> Unit, onOk: (String, Long, Int) -> Unit) {
    var n by remember { mutableStateOf("") }
    var p by remember { mutableStateOf("") }
    var q by remember { mutableStateOf("1") }
    AlertDialog(
        onDismissRequest = onDismiss, title = { Text("Entana hafa") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(n, { n = it }, label = { Text("Anarana") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(p, { p = it.filter { c -> c.isDigit() } }, label = { Text("Vidiny (Ar)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(q, { q = it.filter { c -> c.isDigit() } }, label = { Text("Isany") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val price = p.toLongOrNull() ?: 0L
                val qty = q.toIntOrNull() ?: 0
                if (n.isNotBlank() && qty > 0) onOk(n.trim(), price, qty)
            }) { Text("Ampio") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Foano") } }
    )
}

@Composable
fun KomPicker(cat: CatalogData, initial: Map<String, Line>, onCancel: () -> Unit, onSave: (Map<String, Line>) -> Unit) {
    val draft = remember { mutableStateMapOf<String, Line>().apply { putAll(initial) } }
    var q by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("all") }
    var qtyFor by remember { mutableStateOf<String?>(null) }
    val products = cat.products.filter { (filter == "all" || it.category == filter) && matchesQuery(q, it.name, cat.categories.firstOrNull { c -> c.id == it.category }?.label ?: "") }
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.statusBarsPadding().navigationBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().background(Navy).padding(horizontal = 8.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onCancel) { Text("✕", color = Color.White, fontSize = 18.sp) }
                    Text("Fidio ny entana", Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
                OutlinedTextField(
                    value = q, onValueChange = { q = it }, singleLine = true, placeholder = { Text("Hikaroka entana") },
                    modifier = Modifier.fillMaxWidth().padding(12.dp, 10.dp, 12.dp, 4.dp)
                )
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = filter == "all", onClick = { filter = "all" }, label = { Text("Rehetra") })
                    cat.categories.forEach { c -> FilterChip(selected = filter == c.id, onClick = { filter = c.id }, label = { Text(c.label) }) }
                }
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(products, key = { it.id }) { p ->
                        val cur = draft[p.id]
                        val label = cat.categories.firstOrNull { it.id == p.category }?.label ?: ""
                        Card(colors = CardDefaults.cardColors(containerColor = if (cur != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(12.dp)) {
                            Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(p.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                    Text("${p.price.ar()} · $label", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (cur == null) {
                                    FilledTonalButton(onClick = { draft[p.id] = Line(p.id, p.name, label, p.price, 1) }, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("+") }
                                } else {
                                    OutlinedButton(onClick = { if (cur.isany <= 1) draft.remove(p.id) else draft[p.id] = cur.copy(isany = cur.isany - 1) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(34.dp)) { Text("−") }
                                    Text(
                                        "${cur.isany}",
                                        Modifier.clip(RoundedCornerShape(8.dp)).clickable { qtyFor = p.id }.padding(horizontal = 12.dp, vertical = 6.dp),
                                        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary
                                    )
                                    OutlinedButton(onClick = { draft[p.id] = cur.copy(isany = cur.isany + 1) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(34.dp)) { Text("+") }
                                }
                            }
                        }
                    }
                }
                qtyFor?.let { pid ->
                    val l = draft[pid]
                    if (l != null) InputDialog("Isany", l.anarana, initial = l.isany.toString(), keyboard = KeyboardType.Number,
                        onOk = { v ->
                            val n = v.filter { it.isDigit() }.toIntOrNull() ?: 0
                            if (n <= 0) draft.remove(pid) else draft[pid] = l.copy(isany = n)
                            qtyFor = null
                        }, onDismiss = { qtyFor = null })
                }
                Surface(shadowElevation = 10.dp) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${draft.values.sumOf { it.isany }} entana", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(draft.values.sumOf { it.sousTotal }.ar(), fontWeight = FontWeight.Bold, color = BURG)
                        }
                        Button(onClick = { onSave(draft.toMap()) }, modifier = Modifier.height(48.dp)) { Text("Eny, tehirizo") }
                    }
                }
            }
        }
    }
}

// ---------------- Recap + PDF ----------------
@Composable
fun KomRecapScreen(vm: AppVM, tid: String, fid: String) {
    val ctx = LocalContext.current
    val t = vm.telovolana.firstOrNull { it.id == tid }
    val f = vm.fiangonana.firstOrNull { it.id == fid }
    var mode by remember { mutableStateOf(KomPdf.Mode.GENERAL) }
    var dlg by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(vm.profile.name) }
    var phone by remember { mutableStateOf(vm.profile.phone) }
    val fis = vm.fiangonana.filter { it.telovolanaId == tid }
    val ks = vm.komandy.filter { it.telovolanaId == tid && (fid.isBlank() || it.fiangonanaId == fid) }
    val scope = f?.anarana ?: "Fiangonana rehetra"
    val rows = aggregate(ks)
    Scaffold(topBar = { KomTopBar("Recap", "${t?.let { telovolanaTitle(it) } ?: ""} · $scope", { vm.pop() }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryChip("KÔMANDY", "${ks.size}", BURG)
                SummaryChip("ENTANA", "${rows.sumOf { it.qty }}", BURG)
                SummaryChip("TOTALINY", ks.sumOf { it.totaly }.ar(), BURG)
                SummaryChip("EFA VOALOA", ks.sumOf { it.efaVoaloa }.ar(), Color(0xFF2E9E57))
                SummaryChip("MBOLA", ks.sumOf { it.mbola }.ar(), Color(0xFFD33A3A))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                KomPdf.Mode.values().forEach { m -> FilterChip(selected = mode == m, onClick = { mode = m }, label = { Text(m.label) }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { dlg = true }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = BURG)) { Text("📄 Hamoaka PDF") }
                OutlinedButton(onClick = {
                    runCatching {
                        val client = if (fid.isBlank()) "Fiangonana rehetra" else scope
                        Exporter.share(ctx, Forms.facture(ctx, vm.profile, vm.email, client, shortDate(), factureLinesOf(ks), "Facture_${slug(client)}.pdf"), "application/pdf")
                    }.onFailure { vm.toast("Tsy nahomby: ${it.message}") }
                }, modifier = Modifier.weight(1f)) { Text("🧾 Facture PDF") }
            }
            if (ks.isEmpty()) Text("Tsy misy kômandy.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (mode == KomPdf.Mode.GENERAL) {
                rows.groupBy { it.sokajy }.forEach { (cat, items) ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Row {
                                Text(cat.ifBlank { "Hafa" }.uppercase(), Modifier.weight(1f), fontWeight = FontWeight.Bold, color = BURG)
                                Text(items.sumOf { it.total }.ar(), fontWeight = FontWeight.Bold, color = BURG)
                            }
                            items.forEach { r ->
                                Row(Modifier.padding(top = 4.dp)) {
                                    Text(r.name, Modifier.weight(1f), fontSize = 13.sp)
                                    Text("${r.qty} × ${r.price.fmtL()}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(r.total.fmtL(), Modifier.width(80.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = androidx.compose.ui.text.style.TextAlign.End)
                                }
                            }
                        }
                    }
                }
            } else {
                fis.sortedBy { it.anarana.lowercase() }.forEach { fi ->
                    val kf = ks.filter { it.fiangonanaId == fi.id }
                    if (kf.isNotEmpty()) Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Row {
                                Text(fi.anarana.uppercase(), Modifier.weight(1f), fontWeight = FontWeight.Bold, color = BURG)
                                Text(kf.sumOf { it.totaly }.ar(), fontWeight = FontWeight.Bold, color = BURG)
                            }
                            kf.sortedBy { it.mpanjifa.lowercase() }.forEach { k ->
                                Text("• ${k.mpanjifa} — ${k.lines.sumOf { it.isany }} entana · ${k.totaly.ar()}", fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
    if (dlg) AlertDialog(
        onDismissRequest = { dlg = false }, title = { Text("PDF · ${mode.label}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Mpandray ny komandy") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(phone, { phone = it }, label = { Text("Finday") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = {
                dlg = false
                runCatching {
                    val r = KomPdf.export(ctx, t?.taona ?: 0, t?.trimestre ?: 0, mode, name, phone, scope, fis, ks)
                    if (r.savedToDownloads) vm.toast("Voatahiry ao amin'ny Downloads")
                    Exporter.share(ctx, r.file, "application/pdf")
                }.onFailure { vm.toast("Tsy nahomby: ${it.message}") }
            }) { Text("Hamoaka") }
        },
        dismissButton = { TextButton(onClick = { dlg = false }) { Text("Foano") } }
    )
}
