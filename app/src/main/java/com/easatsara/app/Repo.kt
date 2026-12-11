package com.easatsara.app

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout

object Repo {
    private val auth get() = FirebaseAuth.getInstance()
    private val db get() = FirebaseFirestore.getInstance()

    private fun col(uid: String) = db.collection("users").document(uid).collection("records")

    fun newId(uid: String): String = col(uid).document().id

    private fun toRec(d: DocumentSnapshot): Rec? {
        val m = d.getString("module") ?: return null
        val y = (d.getLong("year") ?: return null).toInt()
        val raw = d.get("data") as? Map<*, *> ?: emptyMap<Any, Any>()
        val data = HashMap<String, String>()
        raw.forEach { (k, v) -> if (k != null) data[k.toString()] = v?.toString() ?: "" }
        return Rec(d.id, m, y, data, d.getLong("updated") ?: 0L)
    }

    private fun toMap(r: Rec, year: Int = r.year): Map<String, Any> =
        mapOf("module" to r.module, "year" to year.toLong(), "data" to r.data, "updated" to System.currentTimeMillis())

    fun listen(uid: String, year: Int, onData: (List<Rec>) -> Unit, onError: (String) -> Unit): ListenerRegistration =
        col(uid).whereEqualTo("year", year.toLong()).addSnapshotListener { snap, e ->
            if (e != null) {
                onError(e.message ?: "Erreur de lecture")
                return@addSnapshotListener
            }
            onData(snap?.documents?.mapNotNull { toRec(it) } ?: emptyList())
        }

    fun listenModule(uid: String, module: String, onData: (List<Rec>) -> Unit, onError: (String) -> Unit): ListenerRegistration =
        col(uid).whereEqualTo("module", module).addSnapshotListener { snap, e ->
            if (e != null) {
                onError(e.message ?: "Erreur de lecture")
                return@addSnapshotListener
            }
            onData(snap?.documents?.mapNotNull { toRec(it) } ?: emptyList())
        }

    // Écriture « fire and forget » : fonctionne aussi hors ligne (synchronisée au retour du réseau)
    fun save(uid: String, r: Rec) {
        col(uid).document(r.id).set(toMap(r))
    }

    fun delete(uid: String, id: String) {
        col(uid).document(id).delete()
    }

    suspend fun all(uid: String): List<Rec> = withTimeout(30000) {
        col(uid).get().await().documents.mapNotNull { toRec(it) }
    }

    suspend fun restore(uid: String, list: List<Rec>): Int = withTimeout(60000) {
        list.chunked(400).forEach { chunk ->
            val b = db.batch()
            chunk.forEach { r -> b.set(col(uid).document(r.id), toMap(r)) }
            b.commit().await()
        }
        list.size
    }

    suspend fun carry(uid: String, from: Int, to: Int): Int = withTimeout(60000) {
        val ids = MODULES.filter { it.carry }.map { it.id }.toSet()
        val src = col(uid).whereEqualTo("year", from.toLong()).get().await().documents.mapNotNull { toRec(it) }.filter { it.module in ids }
        val existing = col(uid).whereEqualTo("year", to.toLong()).get().await().documents.mapNotNull { toRec(it) }.map { it.module }.toSet()
        val todo = src.filter { it.module !in existing }
        todo.chunked(400).forEach { chunk ->
            val b = db.batch()
            chunk.forEach { r -> b.set(col(uid).document(), toMap(r, to)) }
            b.commit().await()
        }
        todo.size
    }

    suspend fun login(email: String, pw: String) { auth.signInWithEmailAndPassword(email.trim(), pw).await() }
    suspend fun register(email: String, pw: String) { auth.createUserWithEmailAndPassword(email.trim(), pw).await() }
    suspend fun reset(email: String) { auth.sendPasswordResetEmail(email.trim()).await() }
    fun logout() = auth.signOut()

    fun frError(e: Exception): String {
        val code = (e as? FirebaseAuthException)?.errorCode
        return when (code) {
            "ERROR_INVALID_EMAIL" -> "Adresse e-mail invalide."
            "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" -> "E-mail ou mot de passe incorrect."
            "ERROR_USER_NOT_FOUND" -> "Aucun compte avec cet e-mail."
            "ERROR_EMAIL_ALREADY_IN_USE" -> "Un compte existe déjà avec cet e-mail."
            "ERROR_WEAK_PASSWORD" -> "Mot de passe trop faible (6 caractères minimum)."
            "ERROR_USER_DISABLED" -> "Ce compte est désactivé."
            else -> if (e.message?.contains("network", true) == true) "Pas de connexion internet." else (e.message ?: "Erreur inconnue")
        }
    }
}
