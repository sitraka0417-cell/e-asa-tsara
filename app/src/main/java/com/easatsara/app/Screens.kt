package com.easatsara.app

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.platform.LocalLifecycleOwner
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ---------------- Authentification ----------------
@Composable
fun AuthScreen(vm: AppVM) {
    var email by rememberSaveable { mutableStateOf("") }
    var pw by rememberSaveable { mutableStateOf("") }
    var create by rememberSaveable { mutableStateOf(false) }
    var show by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0A2A66), Color(0xFF1D5FD0))))) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                .verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
        ) {
            Surface(shape = RoundedCornerShape(26.dp), color = Color.White, shadowElevation = 8.dp) {
                Image(painterResource(R.drawable.logo_app), null, Modifier.width(260.dp).padding(10.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text("Le ministère pastoral, partout avec vous", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(24.dp)) {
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

// ---------------- Menu latéral + onglets ----------------
@Composable
fun TabsScreen(vm: AppVM) {
    val state = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val open: () -> Unit = { scope.launch { state.open() } }
    val close: () -> Unit = { scope.launch { state.close() } }
    ModalNavigationDrawer(drawerState = state, drawerContent = { AppDrawer(vm, close) }) {
        CompositionLocalProvider(LocalOpenDrawer provides open) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                when (vm.tab) {
                    0 -> HomeTab(vm)
                    1 -> MenuTab(vm)
                    2 -> SearchTab(vm)
                    else -> ProfileTab(vm)
                }
            }
        }
    }
    BackHandler(enabled = state.isOpen) { close() }
}

@Composable
fun DrawerRow(
    emoji: String, label: String, selected: Boolean, color: Color = MaterialTheme.colorScheme.primary,
    badge: Int = 0, indent: Boolean = false, trailing: String? = null, bold: Boolean = false, onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(start = if (indent) 20.dp else 0.dp).padding(vertical = 1.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) color.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 18.sp)
        Spacer(Modifier.width(10.dp))
        Text(
            label, Modifier.weight(1f), fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = if (selected || bold) FontWeight.Bold else FontWeight.Medium
        )
        if (badge > 0) {
            Surface(shape = CircleShape, color = Color(0xFFE5484D)) {
                Text("$badge", Modifier.padding(horizontal = 7.dp, vertical = 1.dp), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(6.dp))
            Text(trailing, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun DrawerLabel(text: String) {
    Text(
        text.uppercase(), Modifier.padding(start = 12.dp, top = 14.dp, bottom = 4.dp), fontSize = 11.sp,
        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
fun AppDrawer(vm: AppVM, close: () -> Unit) {
    val counts = vm.records.groupingBy { it.module }.eachCount()
    var expanded by remember { mutableStateOf<String?>(null) }
    var confirmOut by remember { mutableStateOf(false) }
    ModalDrawerSheet(modifier = Modifier.width(310.dp)) {
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(Modifier.padding(start = 4.dp, top = 8.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(painterResource(R.drawable.logo_app), null, Modifier.height(50.dp).clip(RoundedCornerShape(10.dp)))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("e-asa Tsara", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Ministère pastoral", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth().clickable { vm.tab = 2; close() }
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Search, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.width(8.dp))
                        Text("Rechercher…", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    }
                }
                DrawerLabel("Menu")
                DrawerRow("🏠", "Accueil", vm.tab == 0) { vm.tab = 0; close() }
                DrawerRow("🗂️", "Tous les modules", vm.tab == 1) { vm.tab = 1; close() }
                DrawerRow("🔎", "Recherche", vm.tab == 2) { vm.tab = 2; close() }
                DrawerRow("👤", "Profil et paramètres", vm.tab == 3) { vm.tab = 3; close() }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)))
                DrawerLabel("Programmes")
                GROUPS.forEach { g ->
                    val mods = MODULES.filter { it.group == g.id }
                    val n = mods.sumOf { if (it.sources.isEmpty()) counts[it.id] ?: 0 else 0 }
                    val isOpen = g.id == expanded
                    DrawerRow(
                        g.emoji, g.title, isOpen, Color(g.color), if (vm.showBadges) n else 0, false,
                        if (isOpen) "▾" else "›"
                    ) { expanded = if (isOpen) null else g.id }
                    if (isOpen) mods.forEach { m ->
                        val c = if (m.sources.isEmpty()) counts[m.id] ?: 0 else m.sources.sumOf { counts[it] ?: 0 }
                        DrawerRow(m.emoji, m.title, false, Color(g.color), if (vm.showBadges) c else 0, true, bold = true) { close(); vm.openList(m.id) }
                    }
                }
            }
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ThemeToggle(vm.themeMode) { vm.changeTheme(it) }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val initial = (vm.profile.name.ifBlank { vm.email }).firstOrNull()?.uppercase() ?: "P"
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Gold), contentAlignment = Alignment.Center) {
                        Text(initial, color = Navy, fontWeight = FontWeight.Bold)
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                        Text(vm.profile.name.ifBlank { "Pasteur" }, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(vm.email, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(onClick = { confirmOut = true }) { Text("🚪", fontSize = 20.sp) }
                }
            }
        }
    }
    if (confirmOut) Confirm(
        "Se déconnecter ?", "Vous devrez saisir à nouveau votre e-mail et votre mot de passe.",
        yes = "Déconnexion", onYes = { confirmOut = false; vm.logout() }, onDismiss = { confirmOut = false }
    )
}

@Composable
fun YearChip(vm: AppVM) {
    var open by remember { mutableStateOf(false) }
    val cur = Calendar.getInstance().get(Calendar.YEAR)
    Box {
        Surface(shape = RoundedCornerShape(20.dp), color = Gold, modifier = Modifier.clickable { open = true }, shadowElevation = 4.dp) {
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
    val cs = MaterialTheme.colorScheme

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(cs.background, cs.primaryContainer.copy(alpha = 0.6f))))) {
        LazyColumn(contentPadding = PaddingValues(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item {
                PageHeader("$greeting, ${name.substringBefore(' ')}", "Tableau de bord · année ${vm.year}") { YearChip(vm) }
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard("🤝", "Visites", "$visites", Color(0xFF1E5AA8), Modifier.weight(1f).clickable { vm.openList("visite") })
                        StatCard("💧", "Baptisés enregistrés", "$baptises", Color(0xFF12A4C4), Modifier.weight(1f).clickable { vm.openList("baptises") })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StatCard("🎁", "Dîmes collectées", fmtN(dimes) + " Ar", Color(0xFFE0A526), Modifier.weight(1f).clickable { vm.openList("donateur") })
                        StatCard("🧮", "Dépenses", fmtN(dep) + " Ar", Color(0xFF2E9E57), Modifier.weight(1f).clickable { vm.openList("journal_depense") })
                    }
                }
            }
            item {
                Card(
                    Modifier.padding(horizontal = 16.dp).fillMaxWidth().clickable { vm.openList("suivi_tournee") },
                    colors = CardDefaults.cardColors(containerColor = cs.surface), elevation = CardDefaults.cardElevation(4.dp),
                    shape = RoundedCornerShape(22.dp)
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Ring(prog, 100.dp, Gold, cs.surfaceVariant, "${(prog * 100).toInt()}%")
                        Spacer(Modifier.width(18.dp))
                        Column {
                            Text("🎯 Objectif de baptêmes", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Spacer(Modifier.height(4.dp))
                            Text("👥 ${fmt(att)} atteints sur ${fmt(obj)}", color = cs.onSurfaceVariant)
                            Text("🏆 Reste : ${fmt(Math.max(0.0, obj - att))}", color = cs.onSurfaceVariant)
                            if (obj == 0.0) Text("Renseignez « Suivi de tournée »", fontSize = 12.sp, color = cs.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            item {
                Column {
                    SectionPill("⚡ Actions rapides")
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(
                            Triple("visite", "🤝", "Visite"), Triple("agenda", "🕘", "Agenda"), Triple("donateur", "🎁", "Offrande"),
                            Triple("journal_depense", "🧮", "Dépense"), Triple("baptises", "💧", "Baptisé"), Triple("evenement", "🎉", "Événement")
                        ).forEach { (id, emo, label) ->
                            Card(
                                Modifier.width(88.dp).clickable { vm.openForm(id) },
                                colors = CardDefaults.cardColors(containerColor = cs.surface), elevation = CardDefaults.cardElevation(3.dp),
                                shape = RoundedCornerShape(18.dp)
                            ) {
                                Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(emo, fontSize = 30.sp)
                                    Spacer(Modifier.height(4.dp))
                                    Text(label, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
            item {
                Column {
                    SectionPill("🗓️ À venir")
                    Spacer(Modifier.height(10.dp))
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        if (upcoming.isEmpty()) {
                            Text(
                                "Aucune échéance. Ajoutez des éléments à l'Agenda, aux Événements ou au Planning de tournée.",
                                color = cs.onSurfaceVariant, fontSize = 13.sp
                            )
                        }
                        upcoming.forEach { (t, m, r) ->
                            Card(
                                Modifier.fillMaxWidth().padding(bottom = 8.dp).clickable { vm.openForm(m.id, r.id) },
                                colors = CardDefaults.cardColors(containerColor = cs.surface), shape = RoundedCornerShape(16.dp)
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    val g = GROUPS.first { it.id == m.group }
                                    EmojiBadge(m.emoji, Color(g.color))
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(titleOf(m, r.data), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(m.title, fontSize = 12.sp, color = cs.onSurfaceVariant)
                                    }
                                    Text(df.format(Date(t)), fontWeight = FontWeight.Bold, color = cs.primary)
                                }
                            }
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
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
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
                            elevation = CardDefaults.cardElevation(2.dp), shape = RoundedCornerShape(18.dp)
                        ) {
                            Column {
                                Box(Modifier.fillMaxWidth().height(5.dp).background(Color(g.color)))
                                Column(Modifier.padding(12.dp).heightIn(min = 84.dp)) {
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
    var fed by remember { mutableStateOf(vm.profile.federation) }
    var city by remember { mutableStateOf(vm.profile.city) }
    var fedAddr by remember { mutableStateOf(vm.profile.fedAddress) }
    var phone2 by remember { mutableStateOf(vm.profile.phone2) }
    var email2 by remember { mutableStateOf(vm.profile.email.ifBlank { vm.email }) }
    var website by remember { mutableStateOf(vm.profile.website) }
    var tick by remember { mutableStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    val notifOk = remember(tick) { NotificationManagerCompat.from(ctx).areNotificationsEnabled() }
    val battOk = remember(tick) { (ctx.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(ctx.packageName) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    var confirmCarry by remember { mutableStateOf(false) }
    var confirmOut by remember { mutableStateOf(false) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val t = try { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } } catch (e: Throwable) { null }
            if (t != null) vm.restore(t) else vm.toast("Lecture du fichier impossible.")
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        PageHeader("Profil", vm.email)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Apparence", fontWeight = FontWeight.Bold)
                    ThemeToggle(vm.themeMode) { vm.changeTheme(it) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Date automatique", fontWeight = FontWeight.SemiBold)
                            Text("Pré-remplit la date du jour dans les formulaires (désactivez pour saisir une date passée à la main).", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = vm.autoDate, onCheckedChange = { vm.changeAutoDate(it) })
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Pastilles rouges du menu", fontWeight = FontWeight.SemiBold)
                            Text("Affiche ou masque les compteurs (nombre d'enregistrements) à côté des rubriques.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = vm.showBadges, onCheckedChange = { vm.changeBadges(it) })
                    }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Informations du pasteur", fontWeight = FontWeight.Bold)
                    Text("Utilisées dans l'en-tête des exports PDF/Excel et pour signer les lettres.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(name, { name = it }, label = { Text("Nom et prénoms du pasteur") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(district, { district = it }, label = { Text("District (nom)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        phone, { phone = it }, label = { Text("Téléphone") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        phone2, { phone2 = it }, label = { Text("Deuxième téléphone (pied de page des PDF)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        email2, { email2 = it }, label = { Text("E-mail (pied de page des PDF)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(website, { website = it }, label = { Text("Site web (facultatif)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(fed, { fed = it }, label = { Text("Fédération (pour les lettres)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(city, { city = it }, label = { Text("Ville (formulaires : « Fianarantsoa, le … »)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(fedAddr, { fedAddr = it }, label = { Text("Adresse de la fédération (en-tête)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    Button(onClick = { vm.saveProfile(Profile(name.trim(), district.trim(), phone.trim(), fed.trim(), city.trim(), fedAddr.trim(), phone2.trim(), email2.trim(), website.trim())) }, modifier = Modifier.fillMaxWidth()) { Text("Enregistrer") }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Rappels de l'agenda (sonnerie)", fontWeight = FontWeight.Bold)
                    Text(if (notifOk) "✅ Notifications autorisées" else "❌ Notifications bloquées : la sonnerie ne peut pas s'afficher", fontSize = 13.sp)
                    Text(if (battOk) "✅ Économie d'énergie : application exclue" else "⚠️ Économie d'énergie active : peut retarder ou bloquer la sonnerie", fontSize = 13.sp)
                    Button(onClick = {
                        if (Build.VERSION.SDK_INT >= 33 && !notifOk) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else openNotifSettings(ctx)
                    }, modifier = Modifier.fillMaxWidth()) { Text("🔔 Autoriser les notifications") }
                    OutlinedButton(onClick = { openNotifSettings(ctx) }, modifier = Modifier.fillMaxWidth()) { Text("⚙️ Réglages des notifications") }
                    OutlinedButton(onClick = { askIgnoreBattery(ctx) }, modifier = Modifier.fillMaxWidth()) { Text("🔋 Exclure de l'économie d'énergie") }
                    FilledTonalButton(onClick = { Reminders.testIn(ctx, 10); vm.toast("Sonnerie de test dans 10 secondes…") }, modifier = Modifier.fillMaxWidth()) { Text("🧪 Tester la sonnerie (10 s)") }
                    OutlinedButton(onClick = { Reminders.showNow(ctx, "Test e-asa Tsara : la notification fonctionne ✓", 4242) }, modifier = Modifier.fillMaxWidth()) { Text("🔔 Notification immédiate") }
                    Text("Sur Xiaomi, Huawei, Oppo, Vivo, Samsung : autorisez aussi « Démarrage automatique » et « Aucune restriction » pour e-asa Tsara dans les réglages du téléphone.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
            var crash by remember { mutableStateOf(ctx.getSharedPreferences("easa", Context.MODE_PRIVATE).getString("crash", null)) }
            if (crash != null) Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("⚠️ Dernier incident de l'application", fontWeight = FontWeight.Bold)
                    Text(crash!!.take(500), fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, crash)
                            }
                            ctx.startActivity(android.content.Intent.createChooser(i, "Envoyer le rapport").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                        }) { Text("Partager") }
                        OutlinedButton(onClick = {
                            ctx.getSharedPreferences("easa", Context.MODE_PRIVATE).edit().remove("crash").apply(); crash = null
                        }) { Text("Effacer") }
                    }
                }
            }
            Text("e-asa Tsara · version 1.4.1", Modifier.fillMaxWidth(), textAlign = TextAlign.Center, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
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


fun openNotifSettings(ctx: Context) {
    try {
        ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Throwable) {
        try {
            ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e2: Exception) { }
    }
}

fun askIgnoreBattery(ctx: Context) {
    try {
        ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Throwable) {
        try { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e2: Exception) { }
    }
}
