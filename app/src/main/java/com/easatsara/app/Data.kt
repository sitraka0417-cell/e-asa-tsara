package com.easatsara.app

import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class FT { TEXT, LONG, NUMBER, DATE, TIME, CHOICE, COMBO, CHURCH, CHURCHLIST, PHONE, EMAIL, PHOTO, CALC }

class Fld(
    val key: String,
    val label: String,
    val type: FT = FT.TEXT,
    val options: List<String> = emptyList(),
    val calc: ((Map<String, String>) -> String)? = null,
    val section: String? = null
)

fun fullLabel(f: Fld): String = if (f.section != null) "${f.section} · ${f.label}" else f.label

class Profile(
    val name: String = "",
    val district: String = "",
    val phone: String = "",
    val federation: String = "Federation Madagascar Sud-Est",
    val city: String = "Fianarantsoa",
    val fedAddress: String = "Station Adventiste Antarandolo, BP 1126, Fianarantsoa 301 MADAGASCAR\nTel : +261 20 75 513 27\nEmail : fmse@fmse.adventist.org",
    val phone2: String = "",
    val email: String = "",
    val website: String = ""
)

class LetterDoc(
    val recipient: String,
    val subject: String,
    val paragraphs: List<String>,
    val official: Boolean = false,
    val dateLine: String = ""
)

class Mod(
    val id: String,
    val group: String,
    val title: String,
    val emoji: String,
    val fields: List<Fld>,
    val sumKeys: List<String> = emptyList(),
    val groupCountKey: String? = null,
    val chart: Pair<String, String>? = null,
    val carry: Boolean = false,
    val sources: List<String> = emptyList(),
    val asc: Boolean = false,
    val letter: ((Map<String, String>, Profile) -> LetterDoc)? = null,
    val dateKey: String? = null,
    val docCols: List<String> = emptyList(),
    val docGroup: String? = null,
    val special: String? = null,
    val form: String? = null
) {
    val readOnly: Boolean get() = sources.isNotEmpty()
    fun field(k: String): Fld? = fields.firstOrNull { it.key == k }
}

class Grp(val id: String, val title: String, val emoji: String, val color: Long)

class Rec(val id: String, val module: String, val year: Int, val data: Map<String, String>, val updated: Long)

// ---------- utilitaires ----------

fun num(v: String?): Double = v?.trim()?.replace(" ", "")?.replace(',', '.')?.toDoubleOrNull() ?: 0.0

fun fmt(d: Double): String {
    val r = Math.round(d * 10) / 10.0
    return if (r == Math.floor(r)) r.toLong().toString() else String.format(Locale.US, "%.1f", r)
}

fun pct(a: Double, b: Double): String = if (b <= 0.0) "0" else fmt(a / b * 100.0)

fun pctText(a: Double, b: Double): String = if (b <= 0.0) "—" else fmt(a / b * 100.0).replace('.', ',') + "%"

fun fmtN(d: Double): String {
    val neg = d < 0
    val a = Math.abs(d)
    val r1 = Math.round(a * 10) / 10.0
    val whole = Math.floor(r1).toLong()
    val tenth = Math.round((r1 - whole) * 10).toInt()
    val s = whole.toString().reversed().chunked(3).joinToString(" ").reversed()
    val out = if (tenth > 0) "$s,$tenth" else s
    return if (neg) "-$out" else out
}

fun normKey(s: String): String =
    Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(Regex("[^a-z0-9]"), "")

private val DF = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).apply { isLenient = false }

fun parseDate(s: String?): Long? {
    if (s.isNullOrBlank()) return null
    return try { synchronized(DF) { DF.parse(s.trim())?.time } } catch (e: Exception) { null }
}

fun todayStr(): String = synchronized(DF) { DF.format(Date()) }

fun longDate(s: String?): String {
    val t = parseDate(s) ?: return s.orEmpty()
    return SimpleDateFormat("EEEE d MMMM yyyy", Locale.FRANCE).format(Date(t))
}

fun fmtDateCap(s: String?): String {
    val t = parseDate(s) ?: return s.orEmpty()
    val c = Calendar.getInstance().apply { timeInMillis = t }
    return "${c.get(Calendar.DAY_OF_MONTH)} ${MONTHS[c.get(Calendar.MONTH)]} ${c.get(Calendar.YEAR)}"
}

fun startOfToday(): Long {
    val c = Calendar.getInstance()
    c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
    return c.timeInMillis
}

fun durationText(a: String?, b: String?): String {
    val d1 = parseDate(a) ?: return ""
    val d2 = parseDate(if (b.isNullOrBlank()) todayStr() else b) ?: return ""
    if (d2 < d1) return ""
    val c1 = Calendar.getInstance().apply { timeInMillis = d1 }
    val c2 = Calendar.getInstance().apply { timeInMillis = d2 }
    var months = (c2.get(Calendar.YEAR) - c1.get(Calendar.YEAR)) * 12 + (c2.get(Calendar.MONTH) - c1.get(Calendar.MONTH))
    if (c2.get(Calendar.DAY_OF_MONTH) < c1.get(Calendar.DAY_OF_MONTH)) months--
    if (months < 0) months = 0
    val y = months / 12
    val m = months % 12
    val sb = StringBuilder()
    if (y > 0) sb.append("$y an").append(if (y > 1) "s" else "")
    if (m > 0) { if (sb.isNotEmpty()) sb.append(" "); sb.append("$m mois") }
    if (sb.isEmpty()) sb.append("Moins d'un mois")
    return sb.toString()
}

fun daysInclusive(a: String?, b: String?): String {
    val d1 = parseDate(a) ?: return ""
    val d2 = parseDate(b) ?: return "1"
    if (d2 < d1) return ""
    return (((d2 - d1) / 86400000L) + 1).toString()
}

fun withCalc(m: Mod, data: Map<String, String>): Map<String, String> {
    val out = data.toMutableMap()
    m.fields.forEach { f -> if (f.type == FT.CALC && f.calc != null) out[f.key] = f.calc.invoke(out) }
    return out
}

fun dateKeyOf(m: Mod): String? = m.dateKey ?: m.fields.firstOrNull { it.type == FT.DATE }?.key

fun dateOf(m: Mod, d: Map<String, String>): String? = dateKeyOf(m)?.let { d[it] }

fun sortRecords(m: Mod, l: List<Rec>): List<Rec> {
    if (dateKeyOf(m) == null) return l.sortedByDescending { it.updated }
    val c = compareBy<Rec> { parseDate(dateOf(m, it.data)) ?: 0L }
    return if (m.asc) l.sortedWith(c) else l.sortedWith(c.reversed())
}

fun titleField(m: Mod, d: Map<String, String>): Fld? =
    m.fields.firstOrNull {
        it.type != FT.DATE && it.type != FT.TIME && it.type != FT.PHOTO && it.type != FT.NUMBER && it.type != FT.CALC && !d[it.key].isNullOrBlank()
    } ?: m.fields.firstOrNull { it.type != FT.PHOTO && !d[it.key].isNullOrBlank() }

fun titleOf(m: Mod, d: Map<String, String>): String =
    titleField(m, d)?.let { d[it.key] } ?: "(vide)"

val MONEY_KEYS = setOf("dimes", "total_fed", "total_eglise", "versement", "valeur", "total", "avance", "a_payer", "reste_m", "montant", "dime", "offrandes", "pu", "ss", "culte", "combine", "off_fed", "off_eglise", "autre", "frais", "ss_culte", "off_fed_plan", "off_egl_plan", "construction", "off_distr")

fun isMoney(m: Mod, key: String): Boolean = m.group in setOf("finances", "materiel", "eds", "profil") && key in MONEY_KEYS

fun display(m: Mod?, f: Fld, v: String?): String {
    if (v.isNullOrBlank()) return ""
    if (f.type == FT.PHOTO) return "📷 Photo"
    if (f.type == FT.NUMBER || f.type == FT.CALC) {
        val d = v.trim().replace(',', '.').toDoubleOrNull() ?: return v
        val s = fmtN(d)
        return if (m != null && isMoney(m, f.key)) "$s Ar" else s
    }
    return v
}

// ---------- filtres d'export ----------
class ExportFilter(val church: String? = null, val mode: Int = 0, val idx: Int = 0, val date: String? = null) {
    fun label(): String? {
        val parts = ArrayList<String>()
        if (!church.isNullOrBlank()) parts.add("Église : $church")
        when (mode) {
            1 -> parts.add("Trimestre ${idx + 1}")
            2 -> parts.add(MONTHS[idx])
            3 -> if (!date.isNullOrBlank()) parts.add("Date : $date")
        }
        return if (parts.isEmpty()) null else parts.joinToString(" · ")
    }
}

fun filterRecs(m: Mod, list: List<Rec>, f: ExportFilter): List<Rec> {
    val ck = m.fields.firstOrNull { it.type == FT.CHURCH }?.key
    return list.filter { r ->
        val okChurch = f.church.isNullOrBlank() || ck == null || r.data[ck] == f.church
        val okPeriod = when (f.mode) {
            0 -> true
            else -> {
                val t = parseDate(dateOf(m, r.data))
                if (t == null) false else {
                    val c = Calendar.getInstance().apply { timeInMillis = t }
                    when (f.mode) {
                        1 -> c.get(Calendar.MONTH) / 3 == f.idx
                        2 -> c.get(Calendar.MONTH) == f.idx
                        else -> dateOf(m, r.data) == f.date
                    }
                }
            }
        }
        okChurch && okPeriod
    }
}

// ---------- récapitulatifs ----------
val KILASY = listOf(
    "Zaza minono(0-12mois)", "Zazakely(1-3 taona)", "Kilonga(4-6 taona)", "Ankizy(7-9 taona)",
    "Tanora zandriny(10-12 taona)", "Matoanto(13-14 taona)", "Zatovo(15-18 taona)",
    "Tanora zokiny(19-35 taona)", "Lehibe (36 + taona)", "Manao dingana 1", "Manao dingana 2"
)

class EdsRow(val label: String, val naf: DoubleArray, val mam: DoubleArray)

class BapRecap(val churches: List<Pair<String, Int>>, val tri: IntArray, val total: Int)

fun bapYear(r: Rec): Int {
    val t = parseDate(r.data["bapteme"]) ?: return r.year
    return Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.YEAR)
}

fun bapRecap(all: List<Rec>, year: Int?): BapRecap {
    val l = all.filter { it.module == "baptises" && (year == null || bapYear(it) == year) }
    val tri = IntArray(4)
    val byChurch = LinkedHashMap<String, Int>()
    l.forEach { r ->
        val t = parseDate(r.data["bapteme"])
        if (t != null) {
            val m = Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.MONTH)
            tri[m / 3]++
        }
        val c = r.data["eglise"]?.trim().orEmpty().ifBlank { "—" }
        byChurch[c] = (byChurch[c] ?: 0) + 1
    }
    return BapRecap(byChurch.entries.sortedBy { it.key.lowercase() }.map { it.key to it.value }, tri, l.size)
}

class TourRecap(val churches: List<Pair<String, Int>>, val tri: IntArray, val months: IntArray, val total: Int)

fun tourYear(r: Rec): Int {
    val t = parseDate(r.data["date"]) ?: return r.year
    return Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.YEAR)
}

fun tourRecap(all: List<Rec>, year: Int?): TourRecap {
    val l = all.filter { it.module == "tournee" && (year == null || tourYear(it) == year) }
    val tri = IntArray(4)
    val mo = IntArray(12)
    val byChurch = LinkedHashMap<String, Int>()
    l.forEach { r ->
        val t = parseDate(r.data["date"])
        if (t != null) {
            val m = Calendar.getInstance().apply { timeInMillis = t }.get(Calendar.MONTH)
            tri[m / 3]++
            mo[m]++
        }
        val c = r.data["eglise"]?.trim().orEmpty().ifBlank { "—" }
        byChurch[c] = (byChurch[c] ?: 0) + 1
    }
    return TourRecap(byChurch.entries.sortedByDescending { it.value }.map { it.key to it.value }, tri, mo, l.size)
}

// ---------- champs ----------
private fun tx(k: String, l: String) = Fld(k, l)
private fun lg(k: String, l: String) = Fld(k, l, FT.LONG)
private fun nb(k: String, l: String) = Fld(k, l, FT.NUMBER)
private fun dt(k: String, l: String) = Fld(k, l, FT.DATE)
private fun tm(k: String, l: String) = Fld(k, l, FT.TIME)
private fun ch(k: String, l: String, vararg o: String) = Fld(k, l, FT.CHOICE, o.toList())
private fun cb(k: String, l: String, vararg o: String) = Fld(k, l, FT.COMBO, o.toList())
private fun eg(k: String = "eglise", l: String = "Église") = Fld(k, l, FT.CHURCH)
private fun ls(k: String, l: String) = Fld(k, l, FT.CHURCHLIST)
private fun tel(k: String, l: String) = Fld(k, l, FT.PHONE)
private fun mail(k: String, l: String) = Fld(k, l, FT.EMAIL)
private fun pic(k: String, l: String) = Fld(k, l, FT.PHOTO)
private fun cl(k: String, l: String, f: (Map<String, String>) -> String) = Fld(k, l, FT.CALC, calc = f)
private fun Fld.sec(s: String) = Fld(key, label, type, options, calc, s)
private fun gv(d: Map<String, String>, k: String): String = d[k]?.trim().orEmpty()
private fun sm(d: Map<String, String>, vararg k: String): Double = k.sumOf { num(d[it]) }

val MONTHS = listOf("Janvier", "Février", "Mars", "Avril", "Mai", "Juin", "Juillet", "Août", "Septembre", "Octobre", "Novembre", "Décembre")
val DAYS = listOf("Lundi", "Mardi", "Mercredi", "Jeudi", "Vendredi", "Samedi", "Dimanche")
private val MONTHS_A = MONTHS.toTypedArray()
private val DAYS_A = DAYS.toTypedArray()
private val STATUTS = arrayOf("Église organisée", "Groupe organisé", "SSZ (EDS annexe)")

val GROUPS = listOf(
    Grp("planning", "Planning", "📅", 0xFF1E5AA8),
    Grp("cahier", "Cahier de bord", "📓", 0xFF0F8B8D),
    Grp("profil", "Profil du district", "🏷️", 0xFF3F51B5),
    Grp("eds", "Commande École du Sabbat", "📚", 0xFFE07B1F),
    Grp("materiel", "Matériel", "📦", 0xFF7B4FBF),
    Grp("communication", "Communication et lettres", "✉️", 0xFFC2417A),
    Grp("finances", "Finances de l'église", "💰", 0xFF2E8B57),
    Grp("evavaka", "E-Vavaka", "🙏", 0xFFB8860B)
)

private val planning = listOf(
    Mod("tournee", "planning", "Planning de tournée", "🗓️", listOf(
        ch("mois", "Mois", *MONTHS_A), ch("jour", "Jour", *DAYS_A), dt("date", "Date"),
        lg("programmes", "Programmes"), lg("formations", "Formations"), eg("eglise", "Église visitée"), tx("theme_mois", "Thème du mois (facultatif)")
    ), asc = true, special = "recap_tour"),
    Mod("visite", "planning", "Plan de visite", "🤝", listOf(
        dt("date", "Date"), eg(), tx("membres", "Membres visités"), tx("domicile", "Domicile"),
        tx("motif", "Motif de visite"), tx("verset", "Verset partagé"), lg("priere", "Sujet de prière")
    )),
    Mod("absence", "planning", "Absences, congés, permissions", "🏖️", listOf(
        ch("evenement", "Type de demande", "Congé", "Permission", "Autorisation d'absence"),
        tx("nom", "Nom et prénoms"), tx("fonction", "Fonction"),
        dt("date_debut", "Date du"), dt("date_fin", "au"),
        cl("jours", "Nombre de jours demandés") { daysInclusive(it["date_debut"], it["date_fin"]) },
        tx("lieu", "Lieu"), lg("motif", "Motif"),
        tx("fait_a", "Fait à (ville)"), dt("date_demande", "Date de la demande")
    ), sumKeys = listOf("jours"), groupCountKey = "evenement", form = "absence"),
    Mod("atouts", "planning", "Plan du district (atouts)", "🗺️", listOf(
        ch("atout", "Atout", "Résidence du pasteur", "Pharmacie", "Hôpital", "Médecin", "Bazar", "Déplacement",
            "Pénétration commune ou FKT", "Membres de comités", "Collecte mensuelle", "VIP du district"),
        tx("lieu", "Lieu"), tx("lien", "Lien (carte, site…)"), pic("photo", "Photo")
    ), groupCountKey = "atout", carry = true),
    Mod("evenement", "planning", "Événements", "🎉", listOf(
        dt("date", "Date"), tx("lieu", "Lieu"), tx("evenement", "Événement"), lg("programmes", "Programmes"), lg("remarques", "Remarques")
    ), asc = true),
    Mod("parcours", "planning", "Parcours du service", "🧭", listOf(
        tx("district", "District"), nb("nb_eglises", "Nombre d'églises"), tx("statut", "Statut"), ls("liste_eglises", "Liste d'églises"),
        dt("date_prise", "Date de prise de service"), dt("date_pres", "Date de présentation"), tx("presentateur", "Présentateur"),
        dt("date_fin", "Date de fin de service"),
        cl("duree", "Durée du service") { durationText(it["date_prise"], it["date_fin"]) }
    )),
    Mod("agenda", "planning", "Agenda", "🕘", listOf(
        dt("date", "Date"), tm("heure", "Heure"), tx("activite", "Activité"), tx("endroit", "Endroit"),
        ch("rappel", "Rappel (sonnerie)", "Aucun", "À l'heure", "15 min avant", "30 min avant", "1 heure avant", "2 heures avant", "1 jour avant"),
        lg("remarque", "Remarque")
    ), asc = true),
    Mod("infos_district", "planning", "Infos du district", "⛪", listOf(
        eg(), ch("statut", "Statut", *STATUTS), nb("distance", "Distance (km)"),
        tx("signes", "Signes ou marques"), nb("membres", "Nombre de membres"), lg("point_fort", "Point fort"), lg("remarques", "Remarques")
    ), sumKeys = listOf("membres"), chart = "eglise" to "membres", carry = true)
)

private val cahier = listOf(
    Mod("retrait", "cahier", "Retrait spirituel", "🕊️", listOf(
        dt("date", "Date"), tx("branche", "Branche"), tx("programme", "Programme"), tx("lieu", "Lieu"), nb("nombre", "Nombre"),
        nb("deja", "Déjà fait"),
        cl("reste", "Reste") { fmt(Math.max(0.0, num(it["nombre"]) - num(it["deja"]))) }
    ), sumKeys = listOf("nombre", "deja", "reste")),
    Mod("predicateur_laique", "cahier", "Prédicateurs laïques", "📣", listOf(
        eg(), nb("tami", "Nombre de TAMI"), nb("pl", "Nombre de PL"), nb("sites", "Nombre de sites"),
        nb("objectif", "Objectif de baptême"), nb("atteint", "Baptêmes atteints"),
        cl("reste", "Reste") { fmt(Math.max(0.0, num(it["objectif"]) - num(it["atteint"]))) },
        cl("pct", "Pourcentage de baptême (%)") { pct(num(it["atteint"]), num(it["objectif"])) }
    ), sumKeys = listOf("tami", "pl", "sites", "objectif", "atteint"), chart = "eglise" to "pct"),
    Mod("reunion_district", "cahier", "Réunion du district", "🏛️", listOf(
        dt("date", "Date"), tx("programme", "Programme"), tx("lieu", "Lieu"), nb("evaluation", "Évaluation (%)"), lg("notes", "Remarques")
    ), chart = "programme" to "evaluation"),
    Mod("predication", "cahier", "Prédication et formation", "🎤", listOf(dt("date", "Date"), eg(), lg("theme", "Thème"))),
    Mod("seminaire", "cahier", "Séminaire", "🎓", listOf(
        dt("date", "Date"), lg("theme", "Thème"), tx("lieu", "Lieu"), nb("interesses", "Nombre d'intéressés"),
        nb("baptises", "Baptisés"), lg("remarque", "Remarque")
    ), sumKeys = listOf("interesses", "baptises")),
    Mod("bapteme_annuel", "cahier", "Baptême annuel", "💧", listOf(dt("date", "Date"), eg(), nb("nombre", "Nombre")),
        sumKeys = listOf("nombre"), chart = "eglise" to "nombre"),
    Mod("suivi_tournee", "cahier", "Suivi de tournée", "🎯", listOf(
        eg(), nb("objectif", "Objectif de baptême"), nb("atteint", "Atteint"),
        cl("reste", "Reste") { fmt(Math.max(0.0, num(it["objectif"]) - num(it["atteint"]))) },
        cl("pct", "Pourcentage (%)") { pct(num(it["atteint"]), num(it["objectif"])) }
    ), sumKeys = listOf("objectif", "atteint"), chart = "eglise" to "pct"),
    Mod("communes", "cahier", "Liste des communes", "🏘️", listOf(
        tx("commune", "Commune"), nb("peuple", "Population (peuple)"), ch("existe", "Présence adventiste", "Oui", "Non"),
        nb("membres", "Effectif des membres"),
        cl("non_adv", "Non adventistes") { fmt(Math.max(0.0, num(it["peuple"]) - num(it["membres"]))) },
        cl("ratio", "Ratio (1 adventiste pour … habitants)") {
            if (num(it["membres"]) > 0) fmt(Math.round(num(it["peuple"]) / num(it["membres"])).toDouble()) else ""
        }
    ), sumKeys = listOf("peuple", "membres"), groupCountKey = "existe", carry = true),
    Mod("existe_adv", "cahier", "Existe adventiste", "✅", listOf(tx("commune", "Commune"), eg(), nb("membres", "Nombre de membres")),
        sumKeys = listOf("membres"), carry = true),
    Mod("baptises", "cahier", "Liste des baptisés", "📝", listOf(
        tx("district", "District"), eg(), tx("nom", "Nom"), tx("prenoms", "Prénoms"),
        cl("nom_complet", "Nom complet") { (gv(it, "nom") + " " + gv(it, "prenoms")).trim() },
        ch("sexe", "Sexe", "Masculin", "Féminin"), dt("naissance", "Date de naissance"), dt("bapteme", "Date de baptême"),
        tx("lieu_bapteme", "Lieu de baptême"), tx("activite", "Activité"), mail("email", "E-mail"), tx("domicile", "Domicile"),
        tx("lieu_naissance", "Lieu de naissance"), tel("telephone", "Numéro de téléphone"), tx("pere", "Nom du père"), tx("mere", "Nom de la mère"),
        ch("situation", "Situation matrimoniale", "Célibataire", "Marié(e)", "Veuf(ve)", "Divorcé(e)"), tx("conjoint", "Nom du conjoint(e)"),
        ch("membre", "Membre ?", "Oui", "Non"), ch("membre_avant", "Étiez-vous membre avant ?", "Oui", "Non"),
        dt("date_pf", "Date de profession de foi"), tx("eglise_prec", "Église précédente"),
        ch("mode", "Mode de changement", "Baptême", "Profession de foi", "Transfert", "Autre"), tx("pasteur", "Pasteur qui fait le baptême")
    ), groupCountKey = "sexe", dateKey = "bapteme", special = "recap_bap"),
    Mod("evenement_district", "cahier", "Événements du district", "🎊", listOf(
        dt("date", "Date"), tx("lieu", "Lieu"), tx("evenement", "Événement"), lg("programmes", "Programmes"), lg("remarques", "Remarques")
    ), asc = true),
    Mod("mifem", "cahier", "MIFEM du district", "👩", listOf(
        eg(), tx("nom", "Nom et prénoms"), tx("specificite", "Spécificité"), tel("contact", "Contact")
    ), carry = true),
    Mod("presentation_enfants", "cahier", "Présentation des enfants", "👶", listOf(
        eg(), tx("enfant", "Nom de l'enfant"), tx("pere", "Père"), tx("mere", "Mère"), dt("date", "Date de présentation"), tx("lieu", "Lieu")
    )),
    Mod("groupe_priere", "cahier", "Groupe de prière", "🙌", listOf(
        dt("date", "Date"), eg(), tx("nom", "Nom de la personne"), lg("sujet", "Sujet de prière")
    )),
    Mod("diacres", "cahier", "Liste des diacres", "🧑‍🤝‍🧑", listOf(
        eg(), tx("responsabilite", "Responsabilité"), tx("nom", "Nom et prénoms"), ch("sexe", "Sexe", "Masculin", "Féminin"),
        dt("date_ordination", "Date d'ordination"), tx("lieu", "Lieu"),
        ch("situation", "Situation matrimoniale", "Célibataire", "Marié(e)", "Veuf(ve)", "Divorcé(e)")
    ), groupCountKey = "sexe", carry = true),
    Mod("familles", "cahier", "Liste des familles", "👨‍👩‍👧", listOf(
        eg(), tx("famille", "Nom de la famille"), tx("adresse", "Adresse"), tel("contact", "Contact"), nb("total", "Total de la famille")
    ), sumKeys = listOf("total"), carry = true),
    Mod("minute_comite", "cahier", "Minute de comité", "🗒️", listOf(
        dt("date", "Date"), ch("mois", "Mois", *MONTHS_A), tx("n_vote", "N° de vote"), eg(), lg("decision", "Décision prise"), tx("responsable", "Responsable")
    )),
    Mod("contact_comite", "cahier", "Contacts du comité", "📇", listOf(
        eg(), tx("nom", "Nom et prénoms"), tx("responsabilite", "Responsabilité"), tel("telephone", "Téléphone"), tx("domicile", "Domicile"),
        tx("dons", "Dons"), tx("activite", "Activité (métier)"), tx("facebook", "Facebook"), mail("email", "E-mail")
    ), carry = true)
)

private val profil = listOf(
    Mod("infos_eglise", "profil", "Infos générales", "🏠", listOf(
        eg(), ch("statut", "Statut", *STATUTS), tx("adresse", "Adresse"),
        dt("date_ouverture", "Date d'ouverture"), dt("date_organisation", "Date d'organisation"),
        tx("mesure_terrain", "Mesure du terrain"), tx("mesure_eglise", "Mesure de l'église"), tx("ref_terrain", "Référence du terrain"),
        pic("photo", "Photo")
    ), carry = true),
    Mod("profil_dept", "profil", "Département", "🧑‍💼", listOf(
        eg(), tx("nom", "Nom"), tx("profession", "Profession"), tx("fonction_actuelle", "Fonction ecclésiastique actuelle"),
        lg("fonction_ant", "Fonctions ecclésiastiques antérieures"), lg("profil_spirituel", "Profil spirituel"), pic("photo", "Photo")
    ), carry = true),
    Mod("distance_frais", "profil", "Distance et frais", "🚗", listOf(
        tx("depart", "Départ"), tx("arrivee", "Arrivée"), nb("distance", "Distance (km)"),
        cb("transport", "Moyen de transport", "Voiture", "Moto", "Taxi-brousse", "Vélo", "À pied", "Bateau", "Avion", "Autre"),
        nb("frais", "Frais")
    ), sumKeys = listOf("distance", "frais")),
    Mod("biens", "profil", "Liste des biens", "🧰", listOf(
        tx("description", "Description"), nb("nombre", "Nombre"), lg("remarque", "Remarque")
    ), sumKeys = listOf("nombre"), carry = true)
)

private val eds = listOf(
    Mod("komandy", "eds", "Komandy Sekoly Sabata", "🛒", emptyList(), special = "komandy"),
    Mod("classe_ss", "eds", "Classe SS TAMI", "🏫", listOf(
        ch("trimestre", "Trimestre", "Trimestre 1", "Trimestre 2", "Trimestre 3", "Trimestre 4"), eg(),
        cb("kilasy", "Kilasy (classe)", *KILASY.toTypedArray()), tx("mpampianatra", "Mpampianatra"),
        nb("mambra", "Mambra SS (membres)")
    ), sumKeys = listOf("mambra"), groupCountKey = "trimestre"),
    Mod("eds_recap", "eds", "Récapitulatif général (RECAP EDS)", "📊", emptyList(), special = "recap_eds"),
    Mod("eds_eval", "eds", "Tableau d'évaluation", "📈", emptyList(), special = "eval_eds")
)

private val materiel = listOf(
    Mod("mat_entrer", "materiel", "Entrée de matériel", "📥", listOf(
        dt("date", "Date d'arrivée"), tx("designation", "Désignation"), nb("pu", "Prix unitaire"), nb("qte", "Quantité"),
        cl("total", "Total") { fmt(num(it["pu"]) * num(it["qte"])) }, nb("avance", "Avance"),
        cl("a_payer", "Reste à payer") { fmt(num(it["pu"]) * num(it["qte"]) - num(it["avance"])) },
        tx("recu", "N° de reçu / facture")
    ), sumKeys = listOf("total", "avance", "a_payer"),
        docCols = listOf("date", "designation", "pu", "qte", "total", "avance", "a_payer", "recu")),
    Mod("mat_partager", "materiel", "Partage de matériel", "📤", listOf(
        dt("date", "Date"), tx("district", "District"), eg(), tx("designation", "Désignation"), nb("pu", "Prix unitaire"), nb("qte", "Quantité"),
        cl("total", "Total") { fmt(num(it["pu"]) * num(it["qte"])) }, nb("avance", "Avance"),
        cl("reste_m", "Reste") { fmt(num(it["pu"]) * num(it["qte"]) - num(it["avance"])) },
        ch("livre", "Livré ?", "Oui", "Non"), lg("remarque", "Remarque")
    ), sumKeys = listOf("total", "avance", "reste_m"), groupCountKey = "livre",
        docCols = listOf("date", "designation", "pu", "qte", "total", "avance", "reste_m", "livre"), docGroup = "eglise"),
    Mod("factures", "materiel", "Factures", "🧾", listOf(
        tx("numero", "N° de facture"), dt("date", "Date"), tx("client", "Client"), tx("objet", "Objet"), nb("montant", "Montant"),
        ch("statut", "Statut", "Payée", "Partielle", "Impayée")
    ), sumKeys = listOf("montant"), groupCountKey = "statut"),
    Mod("clients", "materiel", "Liste des clients", "👥", listOf(
        tx("nom", "Nom"), tel("contact", "Contact"), tx("adresse", "Adresse"), eg("eglise", "Église / District")
    ), carry = true)
)

private fun dateOr(d: Map<String, String>, k: String) = gv(d, k).ifBlank { todayStr() }

private val communication = listOf(
    Mod("lt_affiliation", "communication", "Affiliation religieuse", "🪪", listOf(
        eg(), tx("etudiant", "Nom et prénoms de l'intéressé(e)"), dt("naissance", "Date de naissance"), dt("date_lettre", "Date de la lettre")
    ), letter = { d, p ->
        val naiss = gv(d, "naissance")
        LetterDoc(
            "À qui de droit", "AFFILIATION RELIGIEUSE", listOf(
                "Je soussigné, Pasteur ${p.name}\ndu District ${p.district}\nde la fédération des Eglises Adventistes Du Septième Jour de Madagascar\nCertifie que :",
                "M/Mme/Mlle ${gv(d, "etudiant")}${if (naiss.isBlank()) "" else ", né le " + fmtDateCap(naiss)}\nest membre de notre Eglise et comme tel,\nobserve le Samedi comme Jour consacré au service religieux.",
                "Au sein de notre communauté, l'intéressé participe régulièrement aux activités religieuses, aux enseignements spirituels ainsi qu'aux actions communautaires organisées par notre église. Son comportement est conforme aux valeurs de respect, de discipline, d'intégrité et de solidarité que nous promouvons.",
                "La présente lettre est délivrée à la demande de l'intéressé pour servir et valoir ce que de droit auprès de votre établissement."
            ), official = true, dateLine = longDate(dateOr(d, "date_lettre"))
        )
    }),
    Mod("lt_autorite", "communication", "Demande d'autorité", "🏛️", listOf(
        tx("destinataire", "Destinataire (autorité)"), tx("district", "District"), eg(), tx("theme", "Thème"),
        dt("date_debut", "Date de début"), dt("date_fin", "Date de fin"), tm("heure_debut", "Heure de début"), tm("heure_fin", "Heure de fin"), tx("lieu", "Lieu")
    ), letter = { d, p ->
        val dist = gv(d, "district").ifBlank { p.district }
        val dest = gv(d, "destinataire").ifBlank { "Monsieur / Madame" }
        LetterDoc(dest, "Demande d'autorisation – ${gv(d, "theme")}", listOf(
            "J'ai l'honneur de solliciter auprès de votre bienveillante autorité l'autorisation d'organiser « ${gv(d, "theme")} » avec l'Église Adventiste du Septième Jour de ${gv(d, "eglise")} (district de $dist), du ${gv(d, "date_debut")} au ${gv(d, "date_fin")}, de ${gv(d, "heure_debut")} à ${gv(d, "heure_fin")}, à ${gv(d, "lieu")}.",
            "Nous nous engageons à respecter l'ordre public ainsi que les consignes qui nous seront communiquées.",
            "Dans l'attente d'une suite favorable, veuillez agréer l'expression de ma haute considération."
        ))
    }),
    Mod("lt_conference", "communication", "Demande de conférence", "🎙️", listOf(
        tx("destinataire", "Destinataire"), tx("district", "District"), eg(), tx("theme", "Thème de la conférence"), tx("lieu", "Lieu"),
        dt("date_debut", "Date de début"), dt("date_fin", "Date de fin"), lg("motif", "Objet / motif")
    ), letter = { d, p ->
        val dist = gv(d, "district").ifBlank { p.district }
        LetterDoc(gv(d, "destinataire").ifBlank { "Monsieur / Madame" }, "Demande de conférence – ${gv(d, "theme")}", listOf(
            "Au nom de l'Église Adventiste du Septième Jour de ${gv(d, "eglise")} (district de $dist), j'ai l'honneur de solliciter votre accord pour tenir une conférence sur le thème « ${gv(d, "theme")} », du ${gv(d, "date_debut")} au ${gv(d, "date_fin")}, à ${gv(d, "lieu")}.",
            gv(d, "motif"),
            "Dans l'attente de votre réponse, veuillez agréer l'expression de ma haute considération."
        ).filter { it.isNotBlank() })
    }),
    Mod("lt_emploi", "communication", "Demande d'emploi", "💼", listOf(
        tx("nom", "Nom et prénoms"), tx("adresse", "Adresse"), tx("destinataire", "Employeur / destinataire"), tx("poste", "Poste sollicité"),
        lg("formation", "Formation"), lg("experience", "Expérience"), lg("motivation", "Motivation")
    ), letter = { d, _ ->
        LetterDoc(gv(d, "destinataire").ifBlank { "Monsieur / Madame" }, "Demande d'emploi – ${gv(d, "poste")}", listOf(
            "Je soussigné(e) ${gv(d, "nom")}, demeurant à ${gv(d, "adresse")}, ai l'honneur de poser ma candidature au poste de ${gv(d, "poste")} au sein de votre structure.",
            gv(d, "formation").let { if (it.isBlank()) "" else "Formation : $it" },
            gv(d, "experience").let { if (it.isBlank()) "" else "Expérience : $it" },
            gv(d, "motivation"),
            "Dans l'espoir d'une suite favorable, veuillez agréer l'expression de mes salutations respectueuses."
        ).filter { it.isNotBlank() })
    }),
    Mod("lt_recommandation", "communication", "Recommandations", "🌟", listOf(
        tx("personne", "Personne recommandée"), eg(), tx("destinataire", "Destinataire"), dt("depuis", "Membre depuis"),
        lg("qualites", "Qualités et services rendus"), dt("date_lettre", "Date de la lettre")
    ), letter = { d, p ->
        LetterDoc(gv(d, "destinataire").ifBlank { "À qui de droit" }, "Lettre de recommandation – ${gv(d, "personne")}", listOf(
            "Je soussigné(e), Pasteur ${p.name}, recommande vivement ${gv(d, "personne")}, membre de l'Église Adventiste du Septième Jour de ${gv(d, "eglise")}${if (gv(d, "depuis").isBlank()) "" else " depuis le " + gv(d, "depuis")}.",
            gv(d, "qualites"),
            "Cette lettre est délivrée pour servir et valoir ce que de droit. Fait le ${dateOr(d, "date_lettre")}."
        ).filter { it.isNotBlank() })
    })
)

private val finances = listOf(
    Mod("donateur", "finances", "Donateurs et offrandes", "🎁", listOf(
        dt("date", "Date"), ch("mois", "Mois", *MONTHS_A), eg(), tx("donateur", "Donateur"),
        nb("dimes", "Dîmes"), nb("ss", "Offrande École du Sabbat"), nb("culte", "Offrande du culte"),
        cl("ss_culte", "SS + Culte") { fmt(sm(it, "ss", "culte")) },
        cl("off_fed", "Offrandes Fédération (50 %)") { fmt(sm(it, "ss", "culte") / 2) },
        cl("off_eglise", "Offrandes Église (50 %)") { fmt(sm(it, "ss", "culte") - sm(it, "ss", "culte") / 2) },
        nb("off_fed_plan", "Offr. Fédération planifiée"), nb("off_egl_plan", "Offr. Église planifiée"),
        nb("construction", "Construction"), nb("off_distr", "Offrandes District"),
        cl("total_fed", "Total offrandes Fédération") { fmt(num(it["off_fed"]) + num(it["off_fed_plan"])) },
        cl("total_eglise", "Total offrandes Église") { fmt(sm(it, "off_eglise", "off_egl_plan", "construction", "off_distr")) },
        cl("total", "TOTAL") { fmt(num(it["dimes"]) + sm(it, "ss", "culte") + sm(it, "off_fed_plan", "off_egl_plan", "construction", "off_distr")) },
        cl("versement", "Versement à la Fédération") { fmt(num(it["dimes"]) + num(it["off_fed"]) + num(it["off_fed_plan"])) }
    ), sumKeys = listOf("dimes", "total_fed", "total_eglise", "total", "versement"), chart = "eglise" to "versement"),
    Mod("fin_suivi", "finances", "Suivi des versements et objectifs", "📈", emptyList(), special = "finance_dash"),
    Mod("versement_mensuel", "finances", "Versement mensuel", "🏦", listOf(
        eg(), tx("statut", "Statut"), tx("code", "Code"), ch("mois", "Mois", *MONTHS_A), nb("dime", "Dîme"), nb("offrandes", "Offrandes"),
        cl("total", "Total") { fmt(sm(it, "dime", "offrandes")) }
    ), sumKeys = listOf("dime", "offrandes", "total"), chart = "eglise" to "total"),
    Mod("journal_depense", "finances", "Journal de dépenses", "🧮", listOf(
        dt("date", "Date"), eg(), tx("departement", "Département"), nb("valeur", "Valeur"), tx("categorie", "Catégorie"),
        lg("description", "Description"), tx("n_vote", "N° de vote")
    ), sumKeys = listOf("valeur"), chart = "categorie" to "valeur")
)

private val evavaka = listOf(
    Mod("evavaka", "evavaka", "E-Vavaka (programme de la semaine)", "🙏", listOf(
        eg("eglise", "Fiangonana"),
        dt("alarobia_daty", "Daty").sec("Alarobia hariva · Fiangonana mivavaka"),
        tx("alarobia_mitarika", "Mitarika").sec("Alarobia hariva · Fiangonana mivavaka"),
        tx("alarobia_boky", "Manao boky").sec("Alarobia hariva · Fiangonana mivavaka"),
        dt("zoma_daty", "Daty").sec("Zoma hariva · Fiangonana midera"),
        tx("zoma_mitarika", "Mitarika").sec("Zoma hariva · Fiangonana midera"),
        tx("zoma_fampaherezana", "Fampaherezana").sec("Zoma hariva · Fiangonana midera"),
        dt("sabata_daty", "Daty").sec("Sabata maraina · Fiangonana mianatra Soratra Masina"),
        tx("t1_mitarika", "Etapa 1 (8h30) · Mitarika fotoana").sec("Sabata maraina · Fiangonana mianatra Soratra Masina"),
        tx("t1_boky", "Etapa 1 · Mamintina boky").sec("Sabata maraina · Fiangonana mianatra Soratra Masina"),
        tx("t1_kira", "Etapa 1 · Fianaran-kira").sec("Sabata maraina · Fiangonana mianatra Soratra Masina"),
        tx("t2_mitarika", "Etapa 2 (9h) · Mitarika").sec("Sabata maraina · Fiangonana mianatra Soratra Masina"),
        tx("t2_tatitra", "Etapa 2 · Tatitra eran-tany (5 min)").sec("Sabata maraina · Fiangonana mianatra Soratra Masina"),
        tx("t2_asa_fi", "Etapa 2 · ASA FI (10 min)").sec("Sabata maraina · Fiangonana mianatra Soratra Masina"),
        tx("t2_fanabeazana", "Etapa 2 · Fanabeazana (5 min)").sec("Sabata maraina · Fiangonana mianatra Soratra Masina"),
        tx("culte_mitarika", "Mitarika").sec("Etapa 3 · Culte"),
        tx("culte_vakiteny", "Vakiteny sy vavaka").sec("Etapa 3 · Culte"),
        tx("culte_fanatitra", "Fanatitra").sec("Etapa 3 · Culte"),
        tx("culte_ankizy", "Toriteny ankizy").sec("Etapa 3 · Culte"),
        tx("culte_lehibe", "Toriteny lehibe").sec("Etapa 3 · Culte"),
        tx("tl_mitarika", "Mitarika").sec("Sabata tolakandro · Fiangonana miofana"),
        tx("tl_mpandrindra", "Mpandrindra").sec("Sabata tolakandro · Fiangonana miofana"),
        tx("tl_fitsipika", "Fitsipika").sec("Sabata tolakandro · Fiangonana miofana"),
        tx("tl_foto", "Foto-pinoana").sec("Sabata tolakandro · Fiangonana miofana"),
        tx("tl_vatsy", "Vatsy").sec("Sabata tolakandro · Fiangonana miofana")
    ), dateKey = "sabata_daty")
)

val MODULES: List<Mod> = planning + cahier + profil + eds + materiel + communication + finances + evavaka
val MODS: Map<String, Mod> = MODULES.associateBy { it.id }
val UPCOMING = setOf("agenda", "evenement", "evenement_district", "tournee", "reunion_district", "seminaire")
