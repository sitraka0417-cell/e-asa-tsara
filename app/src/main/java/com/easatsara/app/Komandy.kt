package com.easatsara.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.Normalizer

// ---------------- Modèles (Komandy Sekoly Sabata) ----------------
data class Product(val id: String, val name: String, val category: String, val language: String, val price: Long)
data class Category(val id: String, val label: String, val count: Int)

data class CatalogData(val version: Long, val updatedAt: String, val categories: List<Category>, val products: List<Product>)

data class Telovolana(val id: String, val taona: Int, val trimestre: Int)
data class Fiangonana(val id: String, val telovolanaId: String, val anarana: String)

data class Line(val articleId: String, val anarana: String, val sokajy: String, val vidiny: Long, val isany: Int) {
    val sousTotal: Long get() = vidiny * isany
}

data class Komandy(
    val id: String,
    val telovolanaId: String,
    val fiangonanaId: String,
    val mpanjifa: String,
    val telefona: String,
    val daty: String,
    val lines: List<Line>,
    val livre: Boolean,
    val vola: Long = 0L,
    val pending: Boolean = false
) {
    val totaly: Long get() = lines.sumOf { it.sousTotal }
    val efaVoaloa: Long get() = maxOf(0L, minOf(vola, totaly))
    val mbola: Long get() = totaly - efaVoaloa
    val voaloa: Boolean get() = totaly > 0L && efaVoaloa >= totaly
}

fun Long.fmtL(): String {
    val s = Math.abs(this).toString()
    val sb = StringBuilder()
    for ((i, c) in s.withIndex()) {
        if (i > 0 && (s.length - i) % 3 == 0) sb.append(' ')
        sb.append(c)
    }
    return (if (this < 0) "-" else "") + sb.toString()
}

fun Long.ar(): String = fmtL() + " Ar"

fun slug(s: String): String {
    val n = Normalizer.normalize(s.trim().lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
    return n.replace(Regex("[^a-z0-9]+"), "-").trim('-').ifEmpty { "x" }
}

fun trimLabel(n: Int): String = when (n) {
    1 -> "voalohany"
    2 -> "faharoa"
    3 -> "fahatelo"
    4 -> "fahefatra"
    else -> "faha-$n"
}

fun telovolanaTitle(t: Telovolana): String = "Telovolana ${trimLabel(t.trimestre)} ${t.taona}"

const val CUSTOM_PREFIX = "custom:"
const val CUSTOM_LABEL = "Hafa"
fun isCustom(articleId: String): Boolean = articleId.startsWith(CUSTOM_PREFIX)

fun normalizeSearch(s: String): String =
    Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

fun matchesQuery(q: String, vararg fields: String): Boolean {
    val tokens = normalizeSearch(q).split(' ', '\t').filter { it.isNotBlank() }
    if (tokens.isEmpty()) return true
    val hay = normalizeSearch(fields.joinToString(" "))
    return tokens.all { hay.contains(it) }
}

// ---------------- Katalaogy ----------------
object Catalog {
    private const val FILE = "produits.json"
    const val REMOTE_URL = "https://raw.githubusercontent.com/sitraka0417-cell/impriad-data/main/produits.json"

    var data by mutableStateOf(CatalogData(0L, "", emptyList(), emptyList()))

    fun load(ctx: Context) {
        val local = File(ctx.filesDir, FILE)
        var parsed: CatalogData? = null
        if (local.exists()) parsed = parse(runCatching { local.readText() }.getOrDefault(""))
        if (parsed == null) parsed = parse(ctx.assets.open(FILE).bufferedReader().use { it.readText() })
        if (parsed != null) data = parsed
    }

    fun parse(text: String): CatalogData? = try {
        val o = JSONObject(text)
        val ca = o.getJSONArray("categories")
        val cats = (0 until ca.length()).map {
            val c = ca.getJSONObject(it)
            Category(c.getString("id"), c.getString("label"), c.optInt("count"))
        }
        val pa = o.getJSONArray("products")
        val prods = (0 until pa.length()).map {
            val p = pa.getJSONObject(it)
            Product(p.getString("id"), p.getString("name"), p.getString("category"), p.optString("language", "mg"), p.getLong("price"))
        }
        if (prods.isEmpty() || prods.any { it.price < 0 } || prods.map { it.id }.toSet().size != prods.size) null
        else CatalogData(o.optLong("version"), o.optString("updatedAt"), cats, prods)
    } catch (e: Exception) {
        null
    }

    suspend fun refresh(ctx: Context): String = withContext(Dispatchers.IO) {
        try {
            val conn = URL(REMOTE_URL + "?t=" + System.currentTimeMillis()).openConnection() as HttpURLConnection
            conn.connectTimeout = 15000
            conn.readTimeout = 20000
            conn.setRequestProperty("Cache-Control", "no-cache")
            val code = conn.responseCode
            if (code != 200) return@withContext "Tsy nahomby: HTTP $code"
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            val remote = parse(text) ?: return@withContext "Tsy nahomby: rakitra tsy mety"
            if (remote.version <= data.version) return@withContext "Efa vaovao ny vidiny (v${data.version})"
            File(ctx.filesDir, FILE).writeText(text)
            data = remote
            "Voaavao ny vidiny (v${remote.version})"
        } catch (e: Exception) {
            "Tsy nahomby: ${e.message ?: "tsy misy connexion"}"
        }
    }
}

fun catIndex(label: String): Int {
    val i = Catalog.data.categories.indexOfFirst { it.label == label }
    return if (i < 0) 999 else i
}

fun prodIndex(id: String): Int {
    val i = Catalog.data.products.indexOfFirst { it.id == id }
    return if (i < 0) 99999 else i
}

class GRowK(val articleId: String, val name: String, val sokajy: String, val price: Long, var qty: Int) {
    val total: Long get() = price * qty
}

fun aggregate(komandy: List<Komandy>): List<GRowK> {
    val m = LinkedHashMap<String, GRowK>()
    for (k in komandy) for (l in k.lines) {
        val key = if (isCustom(l.articleId)) "custom|" + normalizeSearch(l.anarana.trim()) + "|" + l.vidiny else l.articleId + "|" + l.vidiny
        m.getOrPut(key) { GRowK(l.articleId, l.anarana, l.sokajy, l.vidiny, 0) }.qty += l.isany
    }
    return m.values.sortedWith(compareBy({ catIndex(it.sokajy) }, { prodIndex(it.articleId) }, { it.name }))
}

// ---------------- Lien miaraka amin'ny RECAP EDS ----------------
fun kilasyOf(name: String): String? {
    val n = normKey(name)
    return when {
        n.contains("dingana1") -> KILASY[9]
        n.contains("dingana2") -> KILASY[10]
        n.contains("zazaminono") || n.contains("rayamandreny") || n.contains("bebe") || n.contains("babies") -> KILASY[0]
        n.contains("zazakely") || n.contains("debutant") || n.contains("beginner") -> KILASY[1]
        n.contains("kilonga") || n.contains("jardindenfant") || n.contains("kindergarten") -> KILASY[2]
        n.contains("ankizy") || n.contains("primaire") || n.contains("primary") -> KILASY[3]
        n.contains("zandriny") || n.contains("preadolescent") || n.contains("powerpoint") || n == "tanora" -> KILASY[4]
        n.contains("mantoanto") || n.contains("matoanto") || n.contains("adolescent") || n.contains("realtimefaith") -> KILASY[5]
        n.contains("zatovo") || n.contains("connexion") || n.contains("cornerstone") -> KILASY[6]
        n.contains("zokiny") || n.contains("inverse") -> KILASY[7]
        n.contains("lehibe") || n.contains("standardedition") -> KILASY[8]
        else -> null
    }
}

/** Lesona (gasy, frantsay, anglisy, fandalinana), tsy anisan'ny « Moniteur » na ny entana hafa. */
fun isLessonLine(l: Line): Boolean {
    val s = normKey(l.sokajy)
    val n = normKey(l.anarana)
    if (n.contains("lehibe") && n.contains("mofonaina")) return true
    if (s.contains("moniteur")) return false
    return s.contains("lesona") || s.contains("fandalinana") || s.contains("frantsay") || s.contains("anglisy")
}

/** RECAP EDS automatique : Nafarana = kômandy « Lesona Malagasy » ; Mambra SS = « Classe SS TAMI ». */
fun edsRecapAuto(year: Int, tels: List<Telovolana>, komandy: List<Komandy>, classes: List<Rec>): List<EdsRow> {
    val rows = LinkedHashMap<String, EdsRow>()
    KILASY.forEach { rows[normKey(it)] = EdsRow(it, DoubleArray(4), DoubleArray(4)) }
    for (t in 1..4) {
        val tid = tels.firstOrNull { it.taona == year && it.trimestre == t }?.id ?: "$year-T$t"
        komandy.filter { it.telovolanaId == tid }.forEach { k ->
            k.lines.filter { isLessonLine(it) }.forEach { l ->
                val kil = kilasyOf(l.anarana) ?: l.anarana.trim()
                val row = rows.getOrPut(normKey(kil)) { EdsRow(kil, DoubleArray(4), DoubleArray(4)) }
                row.naf[t - 1] += l.isany.toDouble()
            }
        }
        classes.filter { it.module == "classe_ss" && (it.data["trimestre"] ?: "").endsWith("$t") }.forEach { r ->
            val kil = r.data["kilasy"]?.trim().orEmpty()
            if (kil.isNotEmpty()) {
                val row = rows.getOrPut(normKey(kil)) { EdsRow(kil, DoubleArray(4), DoubleArray(4)) }
                row.mam[t - 1] += num(r.data["mambra"])
            }
        }
    }
    return rows.values.toList()
}

// ---------------- Nombre en lettres (facture) ----------------
private val UNITS = listOf(
    "zéro", "un", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix", "onze", "douze",
    "treize", "quatorze", "quinze", "seize", "dix sept", "dix huit", "dix neuf"
)
private val TENS = listOf("", "", "vingt", "trente", "quarante", "cinquante", "soixante")

private fun below100(x: Int): String = when {
    x < 20 -> UNITS[x]
    x < 70 -> TENS[x / 10] + if (x % 10 == 0) "" else " " + UNITS[x % 10]
    x < 80 -> "soixante " + UNITS[x - 60]
    else -> "quatre vingt" + if (x == 80) "" else " " + UNITS[x - 80]
}

private fun below1000(x: Int): String {
    val h = x / 100
    val r = x % 100
    val sb = StringBuilder()
    if (h > 0) sb.append(if (h == 1) "cent" else UNITS[h] + " cent")
    if (r > 0) { if (sb.isNotEmpty()) sb.append(' '); sb.append(below100(r)) }
    return sb.toString()
}

fun enLettres(n: Long): String {
    if (n == 0L) return "Zéro ariary"
    var x = Math.abs(n)
    val parts = ArrayList<String>()
    val millions = (x / 1_000_000).toInt()
    x %= 1_000_000
    val milliers = (x / 1000).toInt()
    val reste = (x % 1000).toInt()
    if (millions > 0) parts.add(if (millions == 1) "un million" else below1000(millions) + " millions")
    if (milliers > 0) parts.add(if (milliers == 1) "mille" else below1000(milliers) + " mille")
    if (reste > 0) parts.add(below1000(reste))
    val s = parts.joinToString(" ") + " ariary"
    return (if (n < 0) "Moins " else "") + s.replaceFirstChar { it.uppercase() }
}
