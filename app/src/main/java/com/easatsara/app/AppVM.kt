package com.easatsara.app

import android.app.Application
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Calendar

sealed class Screen {
    data class ModuleList(val moduleId: String) : Screen()
    data class Form(val moduleId: String, val recordId: String?, val prefill: Map<String, String> = emptyMap()) : Screen()
    data class Chart(val moduleId: String) : Screen()
    data class Recap(val kind: String) : Screen()
    data class Kom(val page: String, val tid: String = "", val fid: String = "", val kid: String = "") : Screen()
}

class AppVM(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("easa", Context.MODE_PRIVATE)
    private val auth = FirebaseAuth.getInstance()

    var uid by mutableStateOf<String?>(auth.currentUser?.uid)
    var email by mutableStateOf(auth.currentUser?.email ?: "")
    var year by mutableIntStateOf(prefs.getInt("year", Calendar.getInstance().get(Calendar.YEAR)))
    var records by mutableStateOf<List<Rec>>(emptyList())
    var baptisesAll by mutableStateOf<List<Rec>>(emptyList())
    var tourAll by mutableStateOf<List<Rec>>(emptyList())
    var donAll by mutableStateOf<List<Rec>>(emptyList())
    var objTick by mutableIntStateOf(0)
    var profile by mutableStateOf(
        Profile(
            prefs.getString("p_name", "") ?: "", prefs.getString("p_district", "") ?: "", prefs.getString("p_phone", "") ?: "",
            prefs.getString("p_fed", "Federation Madagascar Sud-Est") ?: "Federation Madagascar Sud-Est",
            prefs.getString("p_city", "Fianarantsoa") ?: "Fianarantsoa",
            prefs.getString("p_fedaddr", null) ?: Profile().fedAddress,
            prefs.getString("p_phone2", "") ?: "", prefs.getString("p_email", "") ?: "", prefs.getString("p_site", "") ?: ""
        )
    )
    var churches by mutableStateOf((prefs.getStringSet("churches", emptySet()) ?: emptySet()).toList().sorted())
    var tab by mutableIntStateOf(0)
    var themeMode by mutableIntStateOf(prefs.getInt("theme", 0))
    var autoDate by mutableStateOf(prefs.getBoolean("auto_date", true))
    var showBadges by mutableStateOf(prefs.getBoolean("badges_v2", false))
    var busy by mutableStateOf(false)
    var telovolana by mutableStateOf<List<Telovolana>>(emptyList())
    var fiangonana by mutableStateOf<List<Fiangonana>>(emptyList())
    var komandy by mutableStateOf<List<Komandy>>(emptyList())
    val stack = mutableStateListOf<Screen>()

    private var reg: ListenerRegistration? = null
    private var regBap: ListenerRegistration? = null
    private var regTour: ListenerRegistration? = null
    private var regDon: ListenerRegistration? = null
    private var regT: ListenerRegistration? = null
    private var regF: ListenerRegistration? = null
    private var regK: ListenerRegistration? = null

    init {
        Reminders.ensureChannel(app)
        try { Catalog.load(app) } catch (e: Exception) { }
        auth.addAuthStateListener { a ->
            uid = a.currentUser?.uid
            email = a.currentUser?.email ?: ""
            restart()
        }
    }

    private fun restart() {
        reg?.remove(); reg = null
        regBap?.remove(); regBap = null
        regTour?.remove(); regTour = null
        regDon?.remove(); regDon = null
        regT?.remove(); regT = null; regF?.remove(); regF = null; regK?.remove(); regK = null
        records = emptyList()
        telovolana = emptyList(); fiangonana = emptyList(); komandy = emptyList()
        baptisesAll = emptyList()
        tourAll = emptyList()
        donAll = emptyList()
        val u = uid ?: return
        reg = Repo.listen(u, year, { list -> records = list; learn(list) }, { toast(it) })
        regBap = Repo.listenModule(u, "baptises", { list -> baptisesAll = list }, { })
        regTour = Repo.listenModule(u, "tournee", { list -> tourAll = list }, { })
        regDon = Repo.listenModule(u, "donateur", { list -> donAll = list }, { })
        regT = Repo.listenTelovolana(u) { l -> telovolana = l.sortedWith(compareByDescending<Telovolana> { it.taona }.thenByDescending { it.trimestre }) }
        regF = Repo.listenFiangonana(u) { l -> fiangonana = l }
        regK = Repo.listenKomandy(u) { l -> komandy = l }
    }

    private fun learn(list: List<Rec>) {
        val found = list.filter { it.module == "infos_district" || it.module == "infos_eglise" }
            .mapNotNull { it.data["eglise"]?.trim()?.takeIf { s -> s.isNotEmpty() } }
        val merged = (churches + found).distinct().sorted()
        if (merged != churches) {
            churches = merged
            prefs.edit().putStringSet("churches", merged.toSet()).apply()
        }
        try { Reminders.sync(getApplication<Application>(), list) } catch (e: Exception) { }
    }

    fun toast(s: String) = Toast.makeText(getApplication<Application>(), s, Toast.LENGTH_LONG).show()

    fun findRec(id: String): Rec? = records.firstOrNull { it.id == id } ?: baptisesAll.firstOrNull { it.id == id } ?: tourAll.firstOrNull { it.id == id }

    // ----- navigation -----
    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.isNotEmpty()) stack.removeAt(stack.size - 1) }
    fun openList(id: String) = push(Screen.ModuleList(id))
    fun openForm(id: String, rid: String? = null, prefill: Map<String, String> = emptyMap()) = push(Screen.Form(id, rid, prefill))

    // ----- année / apparence -----
    fun changeYear(y: Int) {
        year = y
        prefs.edit().putInt("year", y).apply()
        restart()
    }

    fun objective(key: String, y: Int): Long { objTick; return prefs.getLong("${key}_$y", 0L) }
    fun setObjective(key: String, y: Int, v: Long) { prefs.edit().putLong("${key}_$y", v).apply(); objTick++ }

    fun changeTheme(mode: Int) {
        themeMode = mode
        prefs.edit().putInt("theme", mode).apply()
    }

    fun changeBadges(on: Boolean) {
        showBadges = on
        prefs.edit().putBoolean("badges_v2", on).apply()
    }

    fun changeAutoDate(on: Boolean) {
        autoDate = on
        prefs.edit().putBoolean("auto_date", on).apply()
    }

    fun importExcel(ctx: Context, uri: Uri, m: Mod) {
        viewModelScope.launch {
            busy = true
            try {
                val rows = withContext(Dispatchers.IO) { Exporter.importXlsx(ctx, uri, m) }
                if (rows.isEmpty()) toast("Aucune ligne reconnue. Utilisez le « Modèle Excel » (mêmes titres de colonnes).")
                else {
                    rows.forEach { save(m, null, it) }
                    toast("${rows.size} ligne(s) importée(s).")
                }
            } catch (ex: Exception) {
                toast("Import impossible : ${ex.message}")
            } finally {
                busy = false
            }
        }
    }

    // ----- compte -----
    fun login(e: String, p: String, create: Boolean) {
        if (e.isBlank() || p.isBlank()) { toast("Entrez votre e-mail et votre mot de passe."); return }
        viewModelScope.launch {
            busy = true
            try { if (create) Repo.register(e, p) else Repo.login(e, p) } catch (ex: Exception) { toast(Repo.frError(ex)) } finally { busy = false }
        }
    }

    fun reset(e: String) {
        if (e.isBlank()) { toast("Entrez d'abord votre e-mail."); return }
        viewModelScope.launch {
            try { Repo.reset(e); toast("E-mail de réinitialisation envoyé.") } catch (ex: Exception) { toast(Repo.frError(ex)) }
        }
    }

    fun logout() {
        Repo.logout()
        stack.clear(); tab = 0; churches = emptyList()
        prefs.edit().remove("churches").apply()
    }

    fun saveProfile(p: Profile) {
        profile = p
        prefs.edit().putString("p_name", p.name).putString("p_district", p.district).putString("p_phone", p.phone).putString("p_fed", p.federation).putString("p_city", p.city).putString("p_fedaddr", p.fedAddress).putString("p_phone2", p.phone2).putString("p_email", p.email).putString("p_site", p.website).apply()
        toast("Profil enregistré.")
    }

    // ----- données -----
    fun save(m: Mod, id: String?, data: Map<String, String>, recYear: Int? = null) {
        val u = uid ?: return
        val clean = withCalc(m, data).filterValues { it.isNotBlank() }
        var y = recYear ?: year
        if (m.id == "baptises" || m.id == "tournee") {
            val t = parseDate(clean[if (m.id == "baptises") "bapteme" else "date"])
            if (t != null) y = Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.YEAR)
        }
        Repo.save(u, Rec(id ?: Repo.newId(u), m.id, y, clean, System.currentTimeMillis()))
    }

    // ----- Komandy Sekoly Sabata -----
    fun addTelovolana(taona: Int, trim: Int) { uid?.let { Repo.addTelovolana(it, taona, trim) } }
    fun addFiangonana(tid: String, name: String) { uid?.let { Repo.addFiangonana(it, tid, name) } }
    fun renameFiangonana(id: String, name: String) { uid?.let { Repo.renameFiangonana(it, id, name) } }
    fun deleteFiangonana(f: Fiangonana) { uid?.let { Repo.deleteFiangonana(it, f, komandy.filter { k -> k.fiangonanaId == f.id }) } }
    fun deleteTelovolana(t: Telovolana) {
        uid?.let { Repo.deleteTelovolana(it, t, fiangonana.filter { f -> f.telovolanaId == t.id }, komandy.filter { k -> k.telovolanaId == t.id }) }
    }
    fun saveKomandy(k: Komandy) { uid?.let { Repo.saveKomandy(it, k) } }
    fun deleteKomandy(id: String) { uid?.let { Repo.deleteKomandy(it, id) } }

    fun delete(id: String) {
        val u = uid ?: return
        Repo.delete(u, id)
        try { Reminders.cancel(getApplication<Application>(), id) } catch (e: Exception) { }
    }

    fun carryOver() {
        val u = uid ?: return
        val from = year
        viewModelScope.launch {
            busy = true
            try {
                val n = Repo.carry(u, from, from + 1)
                toast(if (n == 0) "Rien à reporter (déjà fait ou aucune liste)." else "$n éléments reportés vers ${from + 1}.")
            } catch (ex: Exception) { toast("Échec du report : ${ex.message}") } finally { busy = false }
        }
    }

    fun backup(ctx: Context) {
        val u = uid ?: return
        viewModelScope.launch {
            busy = true
            try {
                val f: File = Exporter.backup(ctx, Repo.all(u))
                Exporter.share(ctx, f, "application/json")
            } catch (ex: Exception) { toast("Sauvegarde impossible : ${ex.message}") } finally { busy = false }
        }
    }

    fun restore(text: String) {
        val u = uid ?: return
        viewModelScope.launch {
            busy = true
            try {
                val list = Exporter.parseBackup(text)
                val n = Repo.restore(u, list)
                toast("$n enregistrements restaurés.")
            } catch (ex: Exception) { toast("Fichier invalide ou hors ligne : ${ex.message}") } finally { busy = false }
        }
    }
}
