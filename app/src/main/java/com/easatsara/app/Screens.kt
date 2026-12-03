package com.easatsara.app

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.text.SimpleDateFormat

// ---------------- Authentification ----------------
@Composable
fun AuthScreen(vm: AppVM) {
    var email by rememberSaveable { mutableStateOf("") }
    var pw by rememberSaveable { mutableStateOf("") }
    var create by rememberSaveable { mutableStateOf(false) }
    var show by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Navy, NavyLight)))) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                .verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            Box(Modifier.size(88.dp).clip(CircleShape).background(Gold), contentAlignment = Alignment.Center) {
                Text("✝", fontSize = 46.sp, color = Navy, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
            Text("e-asa Tsara", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Text("Le ministère pastoral, partout avec vous", color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (create) "Créer un compte" else "Connexion", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = email, onValueChange = { email = it }, label = { Text("Adresse e-mail") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = pw, onValueChange = { pw = it }, label = { Text("Mot de passe") }, singleLine = true,
                        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = { TextButton(onClick = { show = !show }) { Text(if (show) "Cacher" else "Voir") } },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { vm.login(email, pw, create) }, enabled = !vm.busy,
                        modifier = Modifier.fillMaxWidth().height(50.dp)
                    ) { Text(if (vm.busy) "Patientez…" else if (create) "Créer mon compte" else "Se connecter") }
                    TextButton(onClick = { create = !create }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text(if (create) "J'ai déjà un compte" else "Première fois ? Créer un compte")
                    }
                    if (!create) TextButton(onClick = { vm.reset(email) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("Mot de passe oublié ?")
                    }
                }
            }
        }
    }
}

// ---------------- Onglets ----------------
@Composable
fun TabsScreen(vm: AppVM) {
    val items: List<Pair<String, ImageVector>> = listOf(
        "Accueil" to Icons.Filled.Home, "Modules" to Icons.Filled.Menu,
        "Recherche" to Icons.Filled.Search, "Profil" to Icons.Filled.Person
    )
    Scaffold(
        bottomBar = {
            NavigationBar {
                items.forEachIndexed { i, (label, icon) ->
                    NavigationBarItem(
                        selected = vm.tab == i, onClick = { vm.tab = i },
                        icon = { Icon(icon, contentDescription = label) }, label = { Text(label) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (vm.tab) {
                0 -> HomeTab(vm)
                1 -> MenuTab(vm)
                2 -> SearchTab(vm)
                else -> ProfileTab(vm)
            }
        }
    }
}

@Composable
fun YearChip(vm: AppVM) {
    var open by remember { mutableStateOf(false) }
    val cur = Calendar.getInstance().get(Calendar.YEAR)
    Box {
        Surface(shape = CircleShape, color = Gold, modifier = Modifier.clickable { open = true }) {
            Text("${vm.year}  ▾", Modifier.padding(horizontal = 16.dp, vertical = 8.dp), color = Navy, fontWeight = FontWeight.Bold)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            (cur - 6..cur + 3).reversed().forEach { y ->
                DropdownMenuItem(text = { Text(if (y == vm.year) "$y  ✓" else "$y") }, onClick = { vm.changeYear(y); open = false })
            }
        }
    }
}

// ---------------- Accueil ----------------
@Composable
fun HomeTab(vm: AppVM) {
    val recs = vm.records
    fun sum(mod: String, key: String) = recs.filter { it.module == mod }.sumOf { num(it.data[key]) }
    val visites = recs.count { it.module == "visite" }
    val baptises = recs.count { it.module == "baptises" }
    val obj = sum("suivi_tournee", "objectif")
    val att = sum("suivi_tournee", "atteint")
    val dimes = sum("donateur", "dimes")
    val dep = sum("journal_depense", "valeur")
    val prog = if (obj > 0) (att / obj).toFloat().coerceIn(0f, 1f) else 0f
    val today = startOfToday()
    val upcoming = recs.filter { it.module in UPCOMING }.mapNotNull { r ->
        val m = MODS[r.module]!!
        val t = parseDate(dateOf(m, r.data))
        if (t != null && t >= today) Triple(t, m, r) else null
    }.sortedBy { it.first }.take(5)
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val greeting = if (hour < 18) "Bonjour" else "Bonsoir"
    val name = vm.profile.name.ifBlank { "cher pasteur" }
    val df = remember { SimpleDateFormat("dd MMM", Locale.FRANCE) }

    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            PageHeader("$greeting, ${name.substringBefore(' ')}", "Tableau de bord · année ${vm.year}") { YearChip(vm) }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("🤝", "Visites", "$visites", Color(0xFF1E5AA8), Modifier.weight(1f))
                    StatCard("💧", "Baptisés enregistrés", "$baptises", Color(0xFF0F8B8D), Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatCard("🎁", "Dîmes collectées", fmtN(dimes) + " Ar", Color(0xFF2E8B57), Modifier.weight(1f))
                    StatCard("🧮", "Dépenses", fmtN(dep) + " Ar", Color(0xFFC2417A), Modifier.weight(1f))
                }
            }
        }
        item {
            Card(Modifier.padding(horizontal = 16.dp).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), elevation = CardDefaults.cardElevation(2.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Ring(prog, 96.dp, Gold, MaterialTheme.colorScheme.surfaceVariant, "${(prog * 100).toInt()}%")
                    Spacer(Modifier.width(18.dp))
                    Column {
                        Text("Objectif de baptêmes", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("${fmt(att)} atteints sur ${fmt(obj)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Reste : ${fmt(Math.max(0.0, obj - att))}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (obj == 0.0) Text("Renseignez « Suivi de tournée »", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text("Actions rapides", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("visite" to "🤝 Visite", "agenda" to "🕘 Agenda", "donateur" to "🎁 Offrande", "journal_depense" to "🧮 Dépense", "baptises" to "💧 Baptisé", "evenement" to "🎉 Événement").forEach { (id, label) ->
                        AssistChip(onClick = { vm.openForm(id) }, label = { Text(label) })
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 16.dp)) {
                Text("À venir", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(8.dp))
                if (upcoming.isEmpty()) {
                    Text("Aucune échéance. Ajoutez des éléments à l'Agenda, aux Événements ou au Planning de tournée.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
                upcoming.forEach { (t, m, r) ->
                    Card(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { vm.openForm(m.id, r.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            val g = GROUPS.first { it.id == m.group }
                            EmojiBadge(m.emoji, Color(g.color))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(titleOf(m, r.data), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(m.title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(df.format(Date(t)), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

// ---------------- Modules ----------------
@Composable
fun MenuTab(vm: AppVM) {
    val counts = vm.records.groupingBy { it.module }.eachCount()
    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
        item { PageHeader("Modules", "Toutes vos rubriques pastorales") }
        GROUPS.forEach { g ->
            item {
                Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    EmojiBadge(g.emoji, Color(g.color), 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(g.title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            }
            val mods = MODULES.filter { it.group == g.id }
            items(mods.chunked(2)) { pair ->
                Row(Modifier.padding(horizontal = 16.dp).padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { m ->
                        val n = if (m.sources.isEmpty()) counts[m.id] ?: 0 else m.sources.sumOf { counts[it] ?: 0 }
                        Card(
                            Modifier.weight(1f).clickable { vm.openList(m.id) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(1.dp)
                        ) {
                            Column(Modifier.padding(12.dp).heightIn(min = 88.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(m.emoji, fontSize = 24.sp)
                                    Spacer(Modifier.weight(1f))
                                    if (n > 0) Surface(shape = CircleShape, color = Color(g.color).copy(alpha = 0.18f)) {
                                        Text("$n", Modifier.padding(horizontal = 8.dp, vertical = 2.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(m.title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

// ---------------- Recherche globale ----------------
@Composable
fun SearchTab(vm: AppVM) {
    var q by rememberSaveable { mutableStateOf("") }
    val res = if (q.trim().length < 2) emptyList() else vm.records.filter { r ->
        MODS[r.module]?.readOnly == false && r.data.entries.any { (k, v) ->
            MODS[r.module]?.field(k)?.type != FT.PHOTO && v.contains(q.trim(), ignoreCase = true)
        }
    }.take(60)
    Column(Modifier.fillMaxSize()) {
        PageHeader("Recherche", "Dans tous les modules · année ${vm.year}")
        OutlinedTextField(
            value = q, onValueChange = { q = it }, singleLine = true, placeholder = { Text("Nom, église, date, lieu…") },
            modifier = Modifier.fillMaxWidth().padding(16.dp)
        )
        LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (q.trim().length >= 2 && res.isEmpty()) item { Text("Aucun résultat.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(res, key = { it.id }) { r ->
                val m = MODS[r.module]!!
                val g = GROUPS.first { it.id == m.group }
                Card(
                    Modifier.fillMaxWidth().clickable { vm.openForm(m.id, r.id) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        EmojiBadge(m.emoji, Color(g.color), 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(titleOf(m, r.data), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(m.title, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

// ---------------- Profil ----------------
@Composable
fun ProfileTab(vm: AppVM) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(vm.profile.name) }
    var district by remember { mutableStateOf(vm.profile.district) }
    var phone by remember { mutableStateOf(vm.profile.phone) }
    var confirmCarry by remember { mutableStateOf(false) }
    var confirmOut by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val t = try { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } } catch (e: Exception) { null }
            if (t != null) vm.restore(t) else vm.toast("Lecture du fichier impossible.")
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PageHeader("Profil", vm.email)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Informations du pasteur", fontWeight = FontWeight.Bold)
                    Text("Utilisées pour signer les lettres et les exports PDF.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(name, { name = it }, label = { Text("Nom et prénoms") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(district, { district = it }, label = { Text("District") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        phone, { phone = it }, label = { Text("Téléphone") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth()
                    )
                    Button(onClick = { vm.saveProfile(Profile(name.trim(), district.trim(), phone.trim())) }, modifier = Modifier.fillMaxWidth()) { Text("Enregistrer") }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Années et sauvegarde", fontWeight = FontWeight.Bold)
                    Text(
                        "Changer d'année (puce en haut de l'accueil) ne supprime rien : les données de chaque année restent enregistrées et réapparaissent en revenant sur l'année.",
                        fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FilledTonalButton(onClick = { confirmCarry = true }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) {
                        Text("Reporter les listes de ${vm.year} vers ${vm.year + 1}")
                    }
                    OutlinedButton(onClick = { vm.backup(ctx) }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) { Text("Sauvegarder toutes les données (fichier)") }
                    OutlinedButton(onClick = { picker.launch(arrayOf("*/*")) }, enabled = !vm.busy, modifier = Modifier.fillMaxWidth()) { Text("Restaurer depuis un fichier") }
                    if (vm.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Compte", fontWeight = FontWeight.Bold)
                    Text("Vos données sont enregistrées dans le cloud et fonctionnent aussi sans internet : elles se synchronisent dès que le réseau revient.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedButton(onClick = { confirmOut = true }, modifier = Modifier.fillMaxWidth()) { Text("Se déconnecter") }
                }
            }
            Text("e-asa Tsara · version 1.0.0", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    if (confirmCarry) Confirm(
        "Reporter vers ${vm.year + 1} ?",
        "Les listes permanentes (églises, diacres, familles, contacts, MIFEM, clients, communes…) seront copiées dans ${vm.year + 1}. Les modules déjà remplis en ${vm.year + 1} ne sont pas touchés.",
        yes = "Reporter", onYes = { confirmCarry = false; vm.carryOver() }, onDismiss = { confirmCarry = false }
    )
    if (confirmOut) Confirm(
        "Se déconnecter ?", "Vous devrez saisir à nouveau votre e-mail et votre mot de passe.",
        yes = "Déconnexion", onYes = { confirmOut = false; vm.logout() }, onDismiss = { confirmOut = false }
    )
}
