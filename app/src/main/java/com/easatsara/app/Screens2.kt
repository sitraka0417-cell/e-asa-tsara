@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.easatsara.app

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

val topColors
    @Composable get() = TopAppBarDefaults.topAppBarColors(
        containerColor = Navy, titleContentColor = Color.White,
        navigationIconContentColor = Color.White, actionIconContentColor = Color.White
    )

private fun colWidth(f: Fld): Dp = when (f.type) {
    FT.DATE -> 112.dp
    FT.TIME -> 92.dp
    FT.COMBO -> 160.dp
    FT.NUMBER, FT.CALC -> 104.dp
    FT.CHOICE -> 130.dp
    FT.LONG, FT.CHURCHLIST -> 250.dp
    FT.CHURCH -> 150.dp
    FT.PHONE -> 130.dp
    FT.EMAIL -> 190.dp
    FT.PHOTO -> 84.dp
    FT.TEXT -> 160.dp
}

// ---------------- Liste d'un module (tableau) ----------------
@Composable
fun ListScreen(vm: AppVM, id: String) {
    val m = remember(id) { MODS.getValue(id) }
    val g = remember(id) { GROUPS.first { it.id == m.group } }
    val color = Color(g.color)
    val ctx = LocalContext.current
    val ids = if (m.sources.isEmpty()) listOf(m.id) else m.sources
    val isBap = m.id == "baptises"
    val base = if (isBap) vm.baptisesAll else vm.records.filter { it.module in ids }
    var yearSel by rememberSaveable { mutableStateOf<Int?>(null) }
    val years = if (isBap) base.map { bapYear(it) }.distinct().sortedDescending() else emptyList()
    val all = sortRecords(m, if (isBap && yearSel != null) base.filter { bapYear(it) == yearSel } else base)
    var q by rememberSaveable { mutableStateOf("") }
    val shown = if (q.isBlank()) all else all.filter { r -> r.data.entries.any { (k, v) -> m.field(k)?.type != FT.PHOTO && v.contains(q, true) } }
    var menu by remember { mutableStateOf(false) }
    var del by remember { mutableStateOf<Rec?>(null) }
    var exportDlg by remember { mutableStateOf(false) }
    var factureDlg by remember { mutableStateOf(false) }
    val churchKey = m.fields.firstOrNull { it.type == FT.CHURCH }?.key
    val churches = if (churchKey == null) emptyList() else shown.mapNotNull { it.data[churchKey]?.takeIf { s -> s.isNotBlank() } }.distinct().sorted()
    val dates = shown.mapNotNull { dateOf(m, it.data)?.takeIf { s -> s.isNotBlank() } }.distinct().sortedByDescending { parseDate(it) ?: 0L }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importExcel(ctx, uri, m)
    }

    val scope = rememberCoroutineScope()
    fun doExport(asPdf: Boolean, f: ExportFilter) {
        val list = filterRecs(m, shown, f)
        val parts = ArrayList<String>()
        if (isBap && yearSel != null) parts.add("Année $yearSel")
        f.label()?.let { parts.add(it) }
        val note = if (parts.isEmpty()) null else parts.joinToString(" · ")
        val prof = vm.profile
        val yr = vm.year
        scope.launch {
            vm.busy = true
            try {
                val file = withContext(Dispatchers.Default) {
                    if (asPdf) Exporter.pdf(ctx, m, list, yr, prof, note = note) else Exporter.xlsx(ctx, m, list, yr, prof, note)
                }
                Exporter.share(ctx, file, if (asPdf) "application/pdf" else Exporter.XLSX_MIME)
            } catch (e: Throwable) {
                vm.toast("Export impossible : ${e.javaClass.simpleName} ${e.message ?: ""}")
            } finally {
                vm.busy = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("${m.emoji} ${m.title}", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 18.sp) },
                navigationIcon = { IconButton(onClick = { vm.pop() }) { Icon(Icons.Filled.ArrowBack, "Retour") } },
                actions = {
                    if (m.chart != null) IconButton(onClick = { vm.push(Screen.Chart(m.id)) }) { Text("📊", fontSize = 20.sp) }
                    if (m.special == "recap_bap" || m.special == "recap_tour") IconButton(onClick = { vm.push(Screen.Recap(if (m.special == "recap_tour") "tour" else "bap")) }) { Text("📊", fontSize = 20.sp) }
                    IconButton(onClick = { exportDlg = true }) { Icon(Icons.Filled.Share, "Exporter") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Plus") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            if (!m.readOnly) DropdownMenuItem(text = { Text("📥 Importer un fichier Excel") }, onClick = {
                                menu = false
                                importer.launch(arrayOf("*/*"))
                            })
                            if (m.id == "mat_partager") DropdownMenuItem(text = { Text("🧾 Facture PDF (par église)") }, onClick = {
                                menu = false
                                factureDlg = true
                            })
                            if (!m.readOnly) DropdownMenuItem(text = { Text("📋 Modèle Excel vide") }, onClick = {
                                menu = false
                                try {
                                    Exporter.share(ctx, Exporter.xlsx(ctx, m, emptyList(), vm.year, vm.profile), Exporter.XLSX_MIME)
                                } catch (e: Throwable) {
                                    vm.toast("Export impossible : ${e.message}")
                                }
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
        Column(
            Modifier.padding(pad).fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryChip("ENREGISTREMENTS", "${all.size}", color)
                m.sumKeys.forEach { k ->
                    val f = m.field(k) ?: return@forEach
                    val v = fmtN(all.sumOf { num(it.data[k]) }) + if (isMoney(m, k)) " Ar" else ""
                    SummaryChip(f.label.uppercase(), v, color)
                }
                m.groupCountKey?.let { k ->
                    all.groupingBy { it.data[k].orEmpty().ifBlank { "—" } }.eachCount().entries.forEach { e ->
                        SummaryChip(e.key.uppercase(), "${e.value}", color)
                    }
                }
            }
            if (years.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = yearSel == null, onClick = { yearSel = null }, label = { Text("Toutes les années") })
                    years.forEach { y -> FilterChip(selected = yearSel == y, onClick = { yearSel = y }, label = { Text("$y") }) }
                }
            }
            OutlinedTextField(
                value = q, onValueChange = { q = it }, singleLine = true, placeholder = { Text("Rechercher dans cette liste") },
                modifier = Modifier.fillMaxWidth()
            )
            Card(
                Modifier.weight(1f).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(3.dp), shape = RoundedCornerShape(16.dp)
            ) {
                DataTable(vm, m, shown, q.isBlank()) { del = it }
            }
        }
    }
    if (vm.busy) AlertDialog(
        onDismissRequest = {}, title = { Text("Création du fichier…") },
        text = { LinearProgressIndicator(Modifier.fillMaxWidth()) }, confirmButton = {}
    )
    if (exportDlg) ExportDialog(
        churches, dates, dateKeyOf(m) != null, shown.size,
        onPdf = { exportDlg = false; doExport(true, it) },
        onExcel = { exportDlg = false; doExport(false, it) },
        onDismiss = { exportDlg = false }
    )
    if (factureDlg) {
        val clients = shown.mapNotNull { it.data["eglise"]?.takeIf { s -> s.isNotBlank() } }.distinct().sorted()
        AlertDialog(
            onDismissRequest = { factureDlg = false }, title = { Text("Facture : quelle église ?") },
            text = {
                Column(Modifier.heightIn(max = 380.dp).verticalScroll(rememberScrollState())) {
                    if (clients.isEmpty()) Text("Aucune église dans la liste.")
                    clients.forEach { c ->
                        TextButton(onClick = {
                            factureDlg = false
                            try {
                                val rs = shown.filter { it.data["eglise"] == c }.sortedBy { parseDate(it.data["date"]) ?: 0L }
                                val lines = rs.mapIndexed { i, r ->
                                    val tot = num(r.data["pu"]).toLong() * num(r.data["qte"]).toLong()
                                    Forms.FLine((i + 1).toString(), r.data["date"].orEmpty(), r.data["district"].orEmpty(), r.data["designation"].orEmpty(),
                                        num(r.data["pu"]).toLong(), num(r.data["qte"]).toInt(), tot, minOf(tot, num(r.data["avance"]).toLong()))
                                }
                                val f = Forms.facture(ctx, vm.profile, vm.email, c, longDate(todayStr()).substringAfter(' '), lines, "Facture_${slug(c)}.pdf")
                                Exporter.share(ctx, f, "application/pdf")
                            } catch (e: Throwable) {
                                vm.toast("Facture impossible : ${e.message}")
                            }
                        }) { Text(c) }
                    }
                }
            },
            confirmButton = {}, dismissButton = { TextButton(onClick = { factureDlg = false }) { Text("Annuler") } }
        )
    }
    del?.let { r ->
        Confirm("Supprimer ?", "« ${titleOf(MODS.getValue(r.module), r.data)} » sera supprimé définitivement.",
            onYes = { vm.delete(r.id); del = null }, onDismiss = { del = null })
    }
}

@Composable
fun SummaryChip(label: String, value: String, color: Color) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(2.dp), shape = RoundedCornerShape(14.dp)
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = color)
        }
    }
}

@Composable
fun ExportDialog(
    churches: List<String>, dates: List<String>, hasDate: Boolean, count: Int,
    onPdf: (ExportFilter) -> Unit, onExcel: (ExportFilter) -> Unit, onDismiss: () -> Unit
) {
    var church by remember { mutableStateOf<String?>(null) }
    var mode by remember { mutableStateOf(0) }
    var idx by remember { mutableStateOf(0) }
    var date by remember { mutableStateOf(dates.firstOrNull()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Exporter") },
        text = {
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                if (churches.size >= 2) {
                    Text("Quelle église ?", fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth().clickable { church = null }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = church == null, onClick = { church = null })
                        Text("Toutes les églises")
                    }
                    churches.forEach { c ->
                        Row(Modifier.fillMaxWidth().clickable { church = c }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = church == c, onClick = { church = c })
                            Text(c)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
                if (hasDate) {
                    Text("Quelle période ?", fontWeight = FontWeight.Bold)
                    listOf("Toute la période", "Un trimestre", "Un mois", "Une date précise (ex. un Sabbat)").forEachIndexed { i, t ->
                        Row(Modifier.fillMaxWidth().clickable { mode = i; idx = 0 }, verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = mode == i, onClick = { mode = i; idx = 0 })
                            Text(t)
                        }
                    }
                    when (mode) {
                        1 -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            (0..3).forEach { i -> FilterChip(selected = idx == i, onClick = { idx = i }, label = { Text("Trimestre ${i + 1}") }) }
                        }
                        2 -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MONTHS.forEachIndexed { i, mo -> FilterChip(selected = idx == i, onClick = { idx = i }, label = { Text(mo) }) }
                        }
                        3 -> {
                            if (dates.isEmpty()) Text("Aucune date dans la liste.")
                            dates.take(80).forEach { d ->
                                Row(Modifier.fillMaxWidth().clickable { date = d }, verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(selected = date == d, onClick = { date = d })
                                    Text(d)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("$count élément(s) dans la liste actuelle.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = {
            Row {
                TextButton(onClick = { onPdf(ExportFilter(church, mode, idx, date)) }) { Text("📄 PDF") }
                TextButton(onClick = { onExcel(ExportFilter(church, mode, idx, date)) }) { Text("📊 Excel") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } }
    )
}

@Composable
fun DataTable(vm: AppVM, m: Mod, rows: List<Rec>, noFilter: Boolean, onDelete: (Rec) -> Unit) {
    val widths = m.fields.map { colWidth(it) }
    val actionW = if (m.readOnly) 64.dp else 128.dp
    val total = widths.fold(actionW) { a, w -> a + w }
    val hs = rememberScrollState()
    Box(Modifier.fillMaxSize().horizontalScroll(hs)) {
        Column(Modifier.width(total).fillMaxHeight()) {
            Row(Modifier.fillMaxWidth().background(Navy), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "ACTIONS", Modifier.width(actionW).padding(horizontal = 12.dp, vertical = 14.dp),
                    color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold
                )
                m.fields.forEachIndexed { i, f ->
                    Text(
                        fullLabel(f).uppercase(), Modifier.width(widths[i]).padding(horizontal = 10.dp, vertical = 14.dp),
                        color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(3.dp).background(Gold))
            LazyColumn(Modifier.weight(1f)) {
                if (rows.isEmpty()) item {
                    Column(Modifier.padding(24.dp)) {
                        Text(m.emoji, fontSize = 40.sp)
                        Text(if (noFilter) "Rien pour le moment" else "Aucun résultat", fontWeight = FontWeight.Bold)
                        if (noFilter && !m.readOnly) Text("Touchez « Ajouter » pour commencer.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                itemsIndexed(rows, key = { _, r -> r.id }) { i, r -> TableRow(vm, m, r, i, widths, actionW, onDelete) }
            }
        }
    }
}

@Composable
fun RoundIcon(bg: Color, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(
        Modifier.size(34.dp).clip(CircleShape).background(bg).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { content() }
}

@Composable
fun TableRow(vm: AppVM, m: Mod, r: Rec, index: Int, widths: List<Dp>, actionW: Dp, onDelete: (Rec) -> Unit) {
    val ctx = LocalContext.current
    val rm = MODS.getValue(r.module)
    var menu by remember { mutableStateOf(false) }
    val cs = MaterialTheme.colorScheme
    Column {
        Row(
            Modifier.fillMaxWidth()
                .background(if (index % 2 == 0) cs.surface else cs.surfaceVariant.copy(alpha = 0.45f))
                .clickable { if (!m.readOnly) vm.openForm(rm.id, r.id) }
                .heightIn(min = 54.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(Modifier.width(actionW).padding(start = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!m.readOnly) {
                    RoundIcon(Color(0xFFFFF1D0), { vm.openForm(rm.id, r.id) }) {
                        Icon(Icons.Filled.Edit, "Modifier", Modifier.size(18.dp), tint = Color(0xFFB8860B))
                    }
                    RoundIcon(Color(0xFFFFE1E1), { onDelete(r) }) {
                        Icon(Icons.Filled.Delete, "Supprimer", Modifier.size(18.dp), tint = Color(0xFFD33A3A))
                    }
                }
                Box {
                    RoundIcon(cs.surfaceVariant, { menu = true }) { Icon(Icons.Filled.MoreVert, "Plus", Modifier.size(18.dp)) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (!m.readOnly) DropdownMenuItem(text = { Text("📑 Dupliquer") }, onClick = { menu = false; vm.openForm(rm.id, null, r.data) })
                        DropdownMenuItem(text = { Text("📄 Fiche PDF") }, onClick = {
                            menu = false
                            try {
                                Exporter.share(ctx, Exporter.pdf(ctx, rm, listOf(r), vm.year, vm.profile, asCards = true), "application/pdf")
                            } catch (e: Throwable) {
                                vm.toast("Export impossible : ${e.message}")
                            }
                        })
                        if (rm.form != null) DropdownMenuItem(text = { Text("📄 Formulaire PDF (demande)") }, onClick = {
                            menu = false
                            try {
                                Exporter.share(ctx, Exporter.formPdf(ctx, rm, r, vm.profile), "application/pdf")
                            } catch (e: Throwable) {
                                vm.toast("Export impossible : ${e.message}")
                            }
                        })
                        if (rm.letter != null) DropdownMenuItem(text = { Text("✉️ Lettre PDF") }, onClick = {
                            menu = false
                            try {
                                Exporter.share(ctx, Exporter.letter(ctx, rm, r, vm.profile), "application/pdf")
                            } catch (e: Throwable) {
                                vm.toast("Export impossible : ${e.message}")
                            }
                        })
                    }
                }
            }
            rm.fields.forEachIndexed { i, f ->
                Text(
                    display(rm, f, r.data[f.key]), Modifier.width(widths[i]).padding(horizontal = 10.dp, vertical = 8.dp),
                    fontSize = 13.sp, maxLines = if (f.type == FT.LONG || f.type == FT.CHURCHLIST) 4 else 2, overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(cs.outline.copy(alpha = 0.35f)))
    }
}

// ---------------- Formulaire ----------------
fun pickDate(ctx: Context, current: String, onPick: (String) -> Unit) {
    val c = Calendar.getInstance()
    parseDate(current)?.let { c.timeInMillis = it }
    val y0 = c.get(Calendar.YEAR)
    val m0 = c.get(Calendar.MONTH)
    val d0 = c.get(Calendar.DAY_OF_MONTH)
    val dlg = DatePickerDialog(ctx, null, y0, m0, d0)
    // Un simple appui sur le jour valide et ferme tout de suite le calendrier
    dlg.datePicker.init(y0, m0, d0) { _, y, mo, d ->
        onPick(String.format("%02d/%02d/%04d", d, mo + 1, y))
        dlg.dismiss()
    }
    dlg.show()
}

fun pickTime(ctx: Context, current: String, onPick: (String) -> Unit) {
    val parts = current.split(":")
    val h = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: 8
    val mi = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
    TimePickerDialog(ctx, { _, hh, mm -> onPick(String.format("%02d:%02d", hh, mm)) }, h, mi, true).show()
}

fun autoFromDate(m: Mod, values: MutableMap<String, String>, s: String) {
    val t = parseDate(s) ?: return
    val c = Calendar.getInstance().apply { timeInMillis = t }
    if (m.field("mois") != null) values["mois"] = MONTHS[c.get(Calendar.MONTH)]
    if (m.field("jour") != null) values["jour"] = DAYS[(c.get(Calendar.DAY_OF_WEEK) + 5) % 7]
}

fun applyDefaults(vm: AppVM, m: Mod, values: MutableMap<String, String>) {
    if (!vm.autoDate) return
    m.fields.firstOrNull { it.type == FT.DATE }?.let { f ->
        values[f.key] = todayStr()
        if (f.key == "date") autoFromDate(m, values, todayStr())
    }
}

@Composable
fun SectionHeading(text: String) {
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Text(text, Modifier.padding(horizontal = 12.dp, vertical = 8.dp), fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
fun FormScreen(vm: AppVM, s: Screen.Form) {
    val m = remember(s.moduleId) { MODS.getValue(s.moduleId) }
    val existing = remember(s) { s.recordId?.let { rid -> vm.findRec(rid) } }
    var editId by remember(s) { mutableStateOf(existing?.id) }
    var editYear by remember(s) { mutableStateOf(existing?.year) }
    val values = remember(s) {
        mutableStateMapOf<String, String>().apply {
            putAll(existing?.data ?: s.prefill)
            if (existing == null && s.prefill.isEmpty()) applyDefaults(vm, m, this)
        }
    }
    val live = withCalc(m, values.toMap())
    var confirmDel by remember { mutableStateOf(false) }
    val hasData = m.fields.any { it.type != FT.CALC && !values[it.key].isNullOrBlank() }
    val readOnly = m.readOnly

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (editId != null) "Modifier" else "Nouveau", fontSize = 18.sp) },
                navigationIcon = { IconButton(onClick = { vm.pop() }) { Icon(Icons.Filled.ArrowBack, "Retour") } },
                actions = {
                    if (editId != null && !readOnly) IconButton(onClick = { confirmDel = true }) { Icon(Icons.Filled.Delete, "Supprimer") }
                },
                colors = topColors
            )
        },
        bottomBar = {
            if (!readOnly) Surface(shadowElevation = 8.dp) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (!hasData) { vm.toast("Remplissez au moins un champ."); return@OutlinedButton }
                            vm.save(m, editId, values.toMap(), editYear)
                            values.clear(); editId = null; editYear = null
                            applyDefaults(vm, m, values)
                            vm.toast("Enregistré ✓ — formulaire vidé")
                        },
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) { Text("＋ Enregistrer et nouveau", fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                    Button(
                        onClick = {
                            if (!hasData) { vm.toast("Remplissez au moins un champ."); return@Button }
                            vm.save(m, editId, values.toMap(), editYear)
                            vm.pop()
                        },
                        modifier = Modifier.weight(1f).height(52.dp)
                    ) { Text("Enregistrer", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("${m.emoji} ${m.title}", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            var lastSec: String? = null
            m.fields.forEach { f ->
                if (f.section != null && f.section != lastSec) {
                    SectionHeading(f.section)
                    lastSec = f.section
                }
                FieldInput(vm, m, f, values, live)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (confirmDel) Confirm("Supprimer ?", "Cet enregistrement sera supprimé définitivement.",
        onYes = { editId?.let { vm.delete(it) }; confirmDel = false; vm.pop() }, onDismiss = { confirmDel = false })
}

@Composable
fun ComboField(f: Fld, v: String, options: List<String>, enabled: Boolean, emptyHint: String, values: MutableMap<String, String>) {
    val fm = LocalFocusManager.current
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedTextField(
            value = v, onValueChange = { values[f.key] = it }, label = { Text(f.label) }, singleLine = true, enabled = enabled,
            trailingIcon = { TextButton(onClick = { open = true }) { Text("▾", fontSize = 18.sp) } },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            keyboardActions = KeyboardActions(onNext = { fm.moveFocus(FocusDirection.Down) }), modifier = Modifier.fillMaxWidth()
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (options.isEmpty()) DropdownMenuItem(text = { Text(emptyHint) }, enabled = false, onClick = {})
            options.forEach { c ->
                DropdownMenuItem(text = { Text(c) }, onClick = { values[f.key] = c; open = false; fm.moveFocus(FocusDirection.Down) })
            }
        }
    }
}

@Composable
fun FieldInput(vm: AppVM, m: Mod, f: Fld, values: MutableMap<String, String>, live: Map<String, String>) {
    val ctx = LocalContext.current
    val fm = LocalFocusManager.current
    val v = values[f.key].orEmpty()
    val ro = m.readOnly
    val next = KeyboardActions(onNext = { fm.moveFocus(FocusDirection.Down) })
    when (f.type) {
        FT.TEXT -> OutlinedTextField(
            value = v, onValueChange = { values[f.key] = it }, label = { Text(f.label) }, singleLine = true, enabled = !ro,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            keyboardActions = next, modifier = Modifier.fillMaxWidth()
        )
        FT.PHONE -> OutlinedTextField(
            value = v, onValueChange = { values[f.key] = it }, label = { Text(f.label) }, singleLine = true, enabled = !ro,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
            keyboardActions = next, modifier = Modifier.fillMaxWidth()
        )
        FT.EMAIL -> OutlinedTextField(
            value = v, onValueChange = { values[f.key] = it }, label = { Text(f.label) }, singleLine = true, enabled = !ro,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            keyboardActions = next, modifier = Modifier.fillMaxWidth()
        )
        FT.LONG -> OutlinedTextField(
            value = v, onValueChange = { values[f.key] = it }, label = { Text(f.label) }, minLines = 3, enabled = !ro,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth()
        )
        FT.NUMBER -> OutlinedTextField(
            value = v, onValueChange = { t -> values[f.key] = t.filter { c -> c.isDigit() || c == '.' || c == ',' || c == '-' } },
            label = { Text(f.label + if (isMoney(m, f.key)) " (Ar)" else "") }, singleLine = true, enabled = !ro,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            keyboardActions = next, modifier = Modifier.fillMaxWidth()
        )
        FT.CALC -> OutlinedTextField(
            value = display(m, f, live[f.key]), onValueChange = {}, readOnly = true, singleLine = true,
            label = { Text("${f.label} (calcul automatique)") }, modifier = Modifier.fillMaxWidth()
        )
        FT.DATE -> Column {
            PickerField(f.label, v, "📅", onClick = {
                if (!ro) pickDate(ctx, v) { d ->
                    values[f.key] = d
                    if (f.key == "date") autoFromDate(m, values, d)
                    fm.moveFocus(FocusDirection.Down)
                }
            })
            if (!ro && v != todayStr()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(
                    onClick = {
                        values[f.key] = todayStr()
                        if (f.key == "date") autoFromDate(m, values, todayStr())
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) { Text("Aujourd'hui", fontSize = 12.sp) }
            }
        }
        FT.TIME -> PickerField(f.label, v, "🕘", onClick = {
            if (!ro) pickTime(ctx, v) { t ->
                values[f.key] = t
                fm.moveFocus(FocusDirection.Down)
            }
        })
        FT.CHOICE -> if (f.options == listOf("Oui", "Non")) {
            Column {
                Text(f.label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("Oui", "Non").forEach { o ->
                        FilterChip(
                            selected = v == o,
                            onClick = { if (!ro) { if (v == o) values.remove(f.key) else values[f.key] = o } },
                            label = { Text(o, fontSize = 15.sp) }
                        )
                    }
                }
            }
        } else {
            var open by remember { mutableStateOf(false) }
            Box {
                PickerField(f.label, v, "▾", onClick = { if (!ro) open = true })
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    f.options.forEach { o ->
                        DropdownMenuItem(text = { Text(o) }, onClick = { values[f.key] = o; open = false; fm.moveFocus(FocusDirection.Down) })
                    }
                    if (v.isNotBlank()) DropdownMenuItem(text = { Text("— Effacer —") }, onClick = { values.remove(f.key); open = false })
                }
            }
        }
        FT.COMBO -> ComboField(f, v, f.options, !ro, "", values)
        FT.CHURCH -> ComboField(f, v, vm.churches, !ro, "Ajoutez d'abord vos églises dans « Infos du district »", values)
        FT.CHURCHLIST -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            OutlinedTextField(
                value = v, onValueChange = { values[f.key] = it }, label = { Text(f.label) }, minLines = 3, enabled = !ro,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth()
            )
            if (!ro) TextButton(onClick = {
                if (vm.churches.isNotEmpty()) values[f.key] = vm.churches.joinToString(", ")
                else vm.toast("Ajoutez d'abord vos églises dans « Infos du district ».")
            }) { Text("➕ Insérer toutes mes églises") }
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
            itemsIndexed(data) { _, p ->
                val label = p.first
                val value = p.second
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
