@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.easatsara.app

import android.app.DatePickerDialog
import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

private val topColors
    @Composable get() = TopAppBarDefaults.topAppBarColors(
        containerColor = Navy, titleContentColor = Color.White,
        navigationIconContentColor = Color.White, actionIconContentColor = Color.White
    )

// ---------------- Liste d'un module ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(vm: AppVM, id: String) {
    val m = remember(id) { MODS.getValue(id) }
    val g = remember(id) { GROUPS.first { it.id == m.group } }
    val color = Color(g.color)
    val ctx = LocalContext.current
    val ids = if (m.sources.isEmpty()) listOf(m.id) else m.sources
    val all = sortRecords(m, vm.records.filter { it.module in ids })
    var q by rememberSaveable { mutableStateOf("") }
    val shown = if (q.isBlank()) all else all.filter { r -> r.data.entries.any { (k, v) -> m.field(k)?.type != FT.PHOTO && v.contains(q, true) } }
    var menu by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<Rec?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${m.emoji} ${m.title}", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 18.sp) },
                navigationIcon = { IconButton(onClick = { vm.pop() }) { Icon(Icons.Filled.ArrowBack, "Retour") } },
                actions = {
                    if (m.chart != null) IconButton(onClick = { vm.push(Screen.Chart(m.id)) }) { Text("📊", fontSize = 20.sp) }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.Share, "Exporter") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("📄 Exporter en PDF") }, onClick = {
                                menu = false
                                runCatching { Exporter.share(ctx, Exporter.pdf(ctx, m, shown, vm.year, vm.profile), "application/pdf") }.onFailure { vm.toast("Export impossible : ${it.message}") }
                            })
                            DropdownMenuItem(text = { Text("📊 Exporter en Excel") }, onClick = {
                                menu = false
                                runCatching { Exporter.share(ctx, Exporter.xlsx(ctx, m, shown, vm.year), "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet") }.onFailure { vm.toast("Export impossible : ${it.message}") }
                            })
                        }
                    }
                },
                colors = topColors
            )
        },
        floatingActionButton = {
            if (!m.readOnly) ExtendedFloatingActionButton(
                onClick = { vm.openForm(m.id) }, containerColor = Gold, contentColor = Navy,
                icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Ajouter") }
            )
        }
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.14f)), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text("${all.size} enregistrement(s) · ${vm.year}", fontWeight = FontWeight.Bold)
                        m.sumKeys.forEach { k ->
                            val f = m.field(k) ?: return@forEach
                            val v = fmtN(all.sumOf { num(it.data[k]) }) + if (isMoney(m, k)) " Ar" else ""
                            Text("Total ${f.label} : $v", fontSize = 13.sp)
                        }
                        m.groupCountKey?.let { k ->
                            val counts = all.groupingBy { it.data[k].orEmpty().ifBlank { "—" } }.eachCount()
                            if (counts.isNotEmpty()) Text(counts.entries.joinToString("  ·  ") { "${it.key} : ${it.value}" }, fontSize = 13.sp)
                        }
                    }
                }
            }
            item {
                OutlinedTextField(
                    value = q, onValueChange = { q = it }, singleLine = true, placeholder = { Text("Rechercher dans cette liste") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (shown.isEmpty()) item {
                Column(Modifier.fillMaxWidth().padding(vertical = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(m.emoji, fontSize = 52.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(if (q.isBlank()) "Rien pour le moment" else "Aucun résultat", fontWeight = FontWeight.Bold)
                    if (q.isBlank() && !m.readOnly) Text("Touchez « Ajouter » pour commencer.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
            }
            items(shown, key = { it.id }) { r ->
                RecordCard(vm, m, r, color, onDelete = { del = r })
            }
        }
    }
    del?.let { r ->
        Confirm("Supprimer ?", "« ${titleOf(MODS.getValue(r.module), r.data)} » sera supprimé définitivement.",
            onYes = { vm.delete(r.id); del = null }, onDismiss = { del = null })
    }
}

@Composable
fun RecordCard(vm: AppVM, m: Mod, r: Rec, color: Color, onDelete: () -> Unit) {
    val ctx = LocalContext.current
    val rm = MODS.getValue(r.module)
    val tf = titleField(rm, r.data)
    val date = dateOf(rm, r.data)
    val lines = rm.fields.filter { it.key != tf?.key && it.type != FT.DATE && it.type != FT.PHOTO && !r.data[it.key].isNullOrBlank() }
        .take(3).map { it.label to display(rm, it, r.data[it.key]) }
    var menu by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(2.dp)) {
        Row(Modifier.height(IntrinsicSize.Min).clickable { vm.openForm(rm.id, r.id) }) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(color))
            Column(Modifier.weight(1f).padding(start = 14.dp, top = 12.dp, bottom = 12.dp)) {
                if (m.readOnly) Text("${rm.emoji} ${rm.title}", fontSize = 11.sp, color = color, fontWeight = FontWeight.Bold)
                Text(titleOf(rm, r.data), fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (!date.isNullOrBlank()) Text("📅 $date", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                lines.forEach { (l, v) ->
                    Text("$l : $v", fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Actions") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("✏️ Modifier") }, onClick = { menu = false; vm.openForm(rm.id, r.id) })
                    if (!m.readOnly) DropdownMenuItem(text = { Text("📑 Dupliquer") }, onClick = { menu = false; vm.openForm(rm.id, null, r.data) })
                    DropdownMenuItem(text = { Text("📄 Fiche PDF") }, onClick = {
                        menu = false
                        runCatching { Exporter.share(ctx, Exporter.pdf(ctx, rm, listOf(r), vm.year, vm.profile, asCards = true), "application/pdf") }.onFailure { vm.toast("Export impossible : ${it.message}") }
                    })
                    if (rm.letter != null) DropdownMenuItem(text = { Text("✉️ Lettre PDF") }, onClick = {
                        menu = false
                        runCatching { Exporter.share(ctx, Exporter.letter(ctx, rm, r, vm.profile), "application/pdf") }.onFailure { vm.toast("Export impossible : ${it.message}") }
                    })
                    if (!m.readOnly) DropdownMenuItem(text = { Text("🗑️ Supprimer") }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}

// ---------------- Formulaire ----------------
fun pickDate(ctx: Context, current: String, onPick: (String) -> Unit) {
    val c = Calendar.getInstance()
    parseDate(current)?.let { c.timeInMillis = it }
    DatePickerDialog(ctx, { _, y, mo, d -> onPick(String.format("%02d/%02d/%04d", d, mo + 1, y)) },
        c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
}

fun autoFromDate(m: Mod, values: MutableMap<String, String>, s: String) {
    val t = parseDate(s) ?: return
    val c = Calendar.getInstance().apply { timeInMillis = t }
    if (m.field("mois") != null) values["mois"] = MONTHS[c.get(Calendar.MONTH)]
    if (m.field("jour") != null) values["jour"] = DAYS[(c.get(Calendar.DAY_OF_WEEK) + 5) % 7]
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormScreen(vm: AppVM, s: Screen.Form) {
    val m = remember(s.moduleId) { MODS.getValue(s.moduleId) }
    val existing = remember(s) { s.recordId?.let { rid -> vm.records.firstOrNull { it.id == rid } } }
    val values = remember(s) {
        mutableStateMapOf<String, String>().apply {
            putAll(existing?.data ?: s.prefill)
            if (existing == null && s.prefill.isEmpty()) {
                m.fields.firstOrNull { it.type == FT.DATE }?.let { f ->
                    put(f.key, todayStr())
                    if (f.key == "date") autoFromDate(m, this, todayStr())
                }
            }
        }
    }
    val live = withCalc(m, values.toMap())
    var confirmDel by remember { mutableStateOf(false) }
    val hasData = m.fields.any { it.type != FT.CALC && !values[it.key].isNullOrBlank() }
    val readOnly = m.readOnly

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing != null) "Modifier" else "Nouveau", fontSize = 18.sp) },
                navigationIcon = { IconButton(onClick = { vm.pop() }) { Icon(Icons.Filled.ArrowBack, "Retour") } },
                actions = {
                    if (existing != null && !readOnly) IconButton(onClick = { confirmDel = true }) { Icon(Icons.Filled.Delete, "Supprimer") }
                },
                colors = topColors
            )
        },
        bottomBar = {
            if (!readOnly) Surface(shadowElevation = 8.dp) {
                Button(
                    onClick = {
                        if (!hasData) { vm.toast("Remplissez au moins un champ."); return@Button }
                        vm.save(m, existing?.id, values.toMap(), existing?.year)
                        vm.pop()
                    },
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).height(52.dp)
                ) { Text("Enregistrer", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
            }
        }
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize().imePadding(),
            contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("${m.emoji} ${m.title}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            items(m.fields, key = { it.key }) { f ->
                FieldInput(vm, m, f, values, live)
            }
        }
    }
    if (confirmDel) Confirm("Supprimer ?", "Cet enregistrement sera supprimé définitivement.",
        onYes = { existing?.let { vm.delete(it.id) }; confirmDel = false; vm.pop() }, onDismiss = { confirmDel = false })
}

@Composable
fun FieldInput(vm: AppVM, m: Mod, f: Fld, values: MutableMap<String, String>, live: Map<String, String>) {
    val ctx = LocalContext.current
    val v = values[f.key].orEmpty()
    val ro = m.readOnly
    when (f.type) {
        FT.TEXT, FT.PHONE, FT.EMAIL -> OutlinedTextField(
            value = v, onValueChange = { values[f.key] = it }, label = { Text(f.label) }, singleLine = true, enabled = !ro,
            keyboardOptions = KeyboardOptions(keyboardType = when (f.type) { FT.PHONE -> KeyboardType.Phone; FT.EMAIL -> KeyboardType.Email; else -> KeyboardType.Text }),
            modifier = Modifier.fillMaxWidth()
        )
        FT.LONG -> OutlinedTextField(
            value = v, onValueChange = { values[f.key] = it }, label = { Text(f.label) }, minLines = 3, enabled = !ro,
            modifier = Modifier.fillMaxWidth()
        )
        FT.NUMBER -> OutlinedTextField(
            value = v, onValueChange = { t -> values[f.key] = t.filter { c -> c.isDigit() || c == '.' || c == ',' || c == '-' } },
            label = { Text(f.label + if (isMoney(m, f.key)) " (Ar)" else "") }, singleLine = true, enabled = !ro,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth()
        )
        FT.CALC -> OutlinedTextField(
            value = display(m, f, live[f.key]), onValueChange = {}, readOnly = true, singleLine = true,
            label = { Text("${f.label} (calcul automatique)") }, modifier = Modifier.fillMaxWidth()
        )
        FT.DATE -> PickerField(f.label, v, "📅", onClick = {
            if (!ro) pickDate(ctx, v) { d -> values[f.key] = d; if (f.key == "date") autoFromDate(m, values, d) }
        })
        FT.CHOICE -> {
            var open by remember { mutableStateOf(false) }
            Box {
                PickerField(f.label, v, "▾", onClick = { if (!ro) open = true })
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    f.options.forEach { o -> DropdownMenuItem(text = { Text(o) }, onClick = { values[f.key] = o; open = false }) }
                    if (v.isNotBlank()) DropdownMenuItem(text = { Text("— Effacer —") }, onClick = { values.remove(f.key); open = false })
                }
            }
        }
        FT.CHURCH -> {
            var open by remember { mutableStateOf(false) }
            Box {
                OutlinedTextField(
                    value = v, onValueChange = { values[f.key] = it }, label = { Text(f.label) }, singleLine = true, enabled = !ro,
                    trailingIcon = { TextButton(onClick = { open = true }) { Text("▾", fontSize = 18.sp) } },
                    modifier = Modifier.fillMaxWidth()
                )
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    if (vm.churches.isEmpty()) DropdownMenuItem(text = { Text("Ajoutez d'abord vos églises dans « Infos du district »") }, enabled = false, onClick = {})
                    vm.churches.forEach { c -> DropdownMenuItem(text = { Text(c) }, onClick = { values[f.key] = c; open = false }) }
                }
            }
        }
        FT.PHOTO -> {
            val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                if (uri != null) {
                    val b = Exporter.encodePhoto(ctx, uri)
                    if (b != null) values[f.key] = b else vm.toast("Image illisible.")
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(f.label, fontWeight = FontWeight.SemiBold)
                    if (v.isNotBlank()) {
                        val bmp = remember(v) {
                            runCatching { Base64.decode(v, Base64.NO_WRAP).let { BitmapFactory.decodeByteArray(it, 0, it.size) } }.getOrNull()
                        }
                        if (bmp != null) Image(
                            bitmap = bmp.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(12.dp))
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, enabled = !ro) {
                            Text(if (v.isBlank()) "📷 Importer une photo" else "Changer la photo")
                        }
                        if (v.isNotBlank() && !ro) TextButton(onClick = { values.remove(f.key) }) { Text("Retirer") }
                    }
                }
            }
        }
    }
}

// ---------------- Diagramme ----------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartScreen(vm: AppVM, id: String) {
    val m = remember(id) { MODS.getValue(id) }
    val g = remember(id) { GROUPS.first { it.id == m.group } }
    val (lk, vk) = m.chart ?: ("" to "")
    val data = vm.records.filter { it.module == id }
        .groupBy { it.data[lk].orEmpty().ifBlank { "—" } }
        .mapValues { e -> e.value.sumOf { num(it.data[vk]) } }
        .toList().sortedByDescending { it.second }
    val mx = data.maxOfOrNull { it.second }?.takeIf { it > 0 } ?: 1.0
    val vlabel = m.field(vk)?.label ?: vk
    Scaffold(topBar = {
        TopAppBar(
            title = { Text("📊 ${m.title}", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 18.sp) },
            navigationIcon = { IconButton(onClick = { vm.pop() }) { Icon(Icons.Filled.ArrowBack, "Retour") } },
            colors = topColors
        )
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { Text("$vlabel · ${vm.year}", fontWeight = FontWeight.Bold, fontSize = 16.sp) }
            if (data.isEmpty()) item { Text("Pas encore de données à afficher.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(data) { (label, value) ->
                Column {
                    Row {
                        Text(label, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(fmtN(value) + if (isMoney(m, vk)) " Ar" else "", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height(18.dp).clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                        Box(
                            Modifier.fillMaxWidth((value / mx).toFloat().coerceIn(0.02f, 1f)).fillMaxHeight()
                                .clip(RoundedCornerShape(9.dp)).background(Color(g.color))
                        )
                    }
                }
            }
        }
    }
}
