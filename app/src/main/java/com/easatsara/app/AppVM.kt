package com.easatsara.app

import android.app.Application
import android.content.Context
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
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar

sealed class Screen {
    data class ModuleList(val moduleId: String) : Screen()
    data class Form(val moduleId: String, val recordId: String?, val prefill: Map<String, String> = emptyMap()) : Screen()
    data class Chart(val moduleId: String) : Screen()
}

class AppVM(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("easa", Context.MODE_PRIVATE)
    private val auth = FirebaseAuth.getInstance()

    var uid by mutableStateOf<String?>(auth.currentUser?.uid)
    var email by mutableStateOf(auth.currentUser?.email ?: "")
    var year by mutableIntStateOf(prefs.getInt("year", Calendar.getInstance().get(Calendar.YEAR)))
    var records by mutableStateOf<List<Rec>>(emptyList())
    var profile by mutableStateOf(Profile(prefs.getString("p_name", "") ?: "", prefs.getString("p_district", "") ?: "", prefs.getString("p_phone", "") ?: ""))
    var churches by mutableStateOf((prefs.getStringSet("churches", emptySet()) ?: emptySet()).toList().sorted())
    var tab by mutableIntStateOf(0)
    var busy by mutableStateOf(false)
    val stack = mutableStateListOf<Screen>()

    private var reg: ListenerRegistration? = null

    init {
        auth.addAuthStateListener { a ->
            uid = a.currentUser?.uid
            email = a.currentUser?.email ?: ""
            restart()
        }
    }

    private fun restart() {
        reg?.remove(); reg = null
        records = emptyList()
        val u = uid ?: return
        reg = Repo.listen(u, year, { list -> records = list; learn(list) }, { toast(it) })
    }

    private fun learn(list: List<Rec>) {
        val found = list.filter { it.module == "infos_district" || it.module == "infos_eglise" }
            .mapNotNull { it.data["eglise"]?.trim()?.takeIf { s -> s.isNotEmpty() } }
        val merged = (churches + found).distinct().sorted()
        if (merged != churches) {
            churches = merged
            prefs.edit().putStringSet("churches", merged.toSet()).apply()
        }
    }

    fun toast(s: String) = Toast.makeText(getApplication(), s, Toast.LENGTH_LONG).show()

    // ----- navigation -----
    fun push(s: Screen) { stack.add(s) }
    fun pop() { if (stack.isNotEmpty()) stack.removeAt(stack.size - 1) }
    fun openList(id: String) = push(Screen.ModuleList(id))
    fun openForm(id: String, rid: String? = null, prefill: Map<String, String> = emptyMap()) = push(Screen.Form(id, rid, prefill))

    // ----- année -----
    fun changeYear(y: Int) {
        year = y
        prefs.edit().putInt("year", y).apply()
        restart()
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
        prefs.edit().putString("p_name", p.name).putString("p_district", p.district).putString("p_phone", p.phone).apply()
        toast("Profil enregistré.")
    }

    // ----- données -----
    fun save(m: Mod, id: String?, data: Map<String, String>, recYear: Int? = null) {
        val u = uid ?: return
        val clean = withCalc(m, data).filterValues { it.isNotBlank() }
        Repo.save(u, Rec(id ?: Repo.newId(u), m.id, recYear ?: year, clean, System.currentTimeMillis()))
    }

    fun delete(id: String) {
        val u = uid ?: return
        Repo.delete(u, id)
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
