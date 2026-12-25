package com.easatsara.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import android.util.Xml
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object Exporter {
    private const val NAVY = 0xFF0F2C59.toInt()
    private const val GOLD = 0xFFB8860B.toInt()
    private const val TEAL = 0xFF2096B0.toInt()
    const val XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    private fun fill(argb: Int) = Paint().apply { color = argb }

    private fun dir(ctx: Context) = File(ctx.cacheDir, "exports").apply { mkdirs() }
    private fun safe(s: String) = s.replace(Regex("[^A-Za-z0-9_-]"), "_")

    fun share(ctx: Context, f: File, mime: String) {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, "Ouvrir / Partager / Imprimer").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    // ---------- En-tête (liste) ----------
    fun headerLines(m: Mod, year: Int, p: Profile, note: String?): List<String> {
        val g = GROUPS.first { it.id == m.group }
        val l = ArrayList<String>()
        l.add(g.title.uppercase(Locale.FRANCE))
        l.add(m.title)
        l.add(year.toString())
        if (!note.isNullOrBlank()) l.add(note)
        if (p.name.isNotBlank()) l.add("Pasteur ${p.name}")
        if (p.district.isNotBlank()) {
            l.add(if (p.district.trim().startsWith("district", ignoreCase = true)) p.district.trim() else "District de ${p.district.trim()}")
        }
        return l
    }

    // ---------- PDF ----------
    private class GRow(val label: String, val sub: String)

    private class Pdf(val landscape: Boolean, val footer: Boolean = true, val logo: Bitmap? = null, val contact: Profile? = null) {
        val doc = PdfDocument()
        val pw = if (landscape) 842 else 595
        val ph = if (landscape) 595 else 842
        val mg = 36f
        var x0 = 36f
        private var page: PdfDocument.Page? = null
        lateinit var c: Canvas
        var y = 0f
        var n = 0
        val bottomLimit: Float get() = if (contact != null) ph - 86f else bottomLimit

        fun paint(color: Int, size: Float, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; textSize = size; typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

        fun newPage() {
            close()
            n++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, n).create())
            c = page!!.canvas
            y = 40f
        }

        fun close() {
            page?.let {
                if (contact != null) drawContactFooter(contact)
                if (footer) c.drawText("Page $n", pw - mg - 30f, ph - 10f, paint(0xFF888888.toInt(), 8f))
                doc.finishPage(it)
            }
            page = null
        }

        fun need(h: Float) { if (page == null || y + h > bottomLimit) newPage() }

        fun layout(t: String, p: TextPaint, w: Int, a: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): StaticLayout =
            StaticLayout.Builder.obtain(t, 0, t.length, p, Math.max(w, 10)).setAlignment(a).build()

        fun text(t: String, p: TextPaint, x: Float, w: Int, gap: Float = 4f) {
            val l = layout(t, p, w)
            need(l.height + gap)
            c.save(); c.translate(x, y); l.draw(c); c.restore()
            y += l.height + gap
        }

        fun drawLogo(x: Float, yy: Float, w: Float = 50f) {
            logo?.let {
                val h = w * it.height / it.width
                c.drawBitmap(it, null, RectF(x, yy, x + w, yy + h), Paint(Paint.FILTER_BITMAP_FLAG))
            }
        }

        fun serif(size: Float, color: Int = 0xFF111111.toInt(), bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; textSize = size
            typeface = Typeface.create(Typeface.SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }

        // En-tête « modèle » : logo + EGLISE ADVENTISTE à gauche, bloc de titres à droite, trait bleu
        fun centered(lines: List<String>) {
            val top = y
            drawLogo(mg, top - 6f, 62f)
            c.drawText("EGLISE", mg + 2f, top + 66f, serif(12f, bold = true))
            c.drawText("ADVENTISTE", mg + 2f, top + 85f, serif(18f, bold = true))
            c.drawText("Du septième Jour", mg + 2f, top + 99f, serif(10f, bold = true))
            val bx = pw * (if (landscape) 0.52f else 0.50f)
            val bw = (pw - mg - bx).toInt()
            var yy = top + 12f
            lines.forEachIndexed { i, s ->
                val p = when (i) {
                    0 -> serif(15f, 0xFFED7D31.toInt(), true)
                    1 -> paint(0xFF000000.toInt(), 14f, true)
                    else -> serif(12.5f)
                }
                val l = layout(if (i == 1) s.uppercase() else s, p, bw)
                c.save(); c.translate(bx, yy); l.draw(c); c.restore()
                yy += l.height + 3f
            }
            y = Math.max(yy, top + 108f) + 6f
            c.drawRect(mg, y, pw - mg, y + 2f, Paint().apply { color = 0xFF4472C4.toInt() })
            y += 18f
        }

        fun drawContactFooter(p: Profile) {
            val yb = ph - 58f
            val white = paint(Color.WHITE, 10f, true)
            val tx = serif(10.5f)
            fun icon(cx: Float, cy: Float, ch: String, col: Int) {
                c.drawCircle(cx, cy, 11f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = col })
                c.drawText(ch, cx - white.measureText(ch) / 2f, cy + 3.5f, white)
            }
            icon(mg + 13f, yb + 12f, "T", 0xFF111111.toInt())
            c.drawText(p.phone, mg + 32f, yb + 10f, tx)
            if (p.phone2.isNotBlank()) c.drawText(p.phone2, mg + 32f, yb + 24f, tx)
            val ex = pw * 0.36f
            icon(ex, yb + 12f, "@", 0xFF111111.toInt())
            val link = serif(10.5f, 0xFF1155CC.toInt())
            link.isUnderlineText = true
            if (p.email.isNotBlank()) c.drawText(p.email, ex + 19f, yb + 10f, link)
            if (p.website.isNotBlank()) c.drawText(p.website, ex + 19f, yb + 24f, tx)
            val px = pw * 0.76f
            icon(px, yb + 12f, "•", 0xFF2B7BD9.toInt())
            c.drawText(p.district.uppercase(Locale.FRANCE), px + 19f, yb + 16f, tx)
        }

        // Ancien en-tête (utilisé pour le RECAP EDS)
        fun centeredLegacy(lines: List<String>) {
            val top = y
            val side = if (logo != null) 64f else 0f
            drawLogo(mg, top)
            val w = (pw - 2 * mg - 2 * side).toInt()
            lines.forEachIndexed { i, s ->
                val p = when (i) {
                    0 -> paint(GOLD, 11f, true)
                    1 -> paint(NAVY, 19f, true)
                    2 -> paint(0xFF222222.toInt(), 13f, true)
                    else -> paint(0xFF333333.toInt(), 11f)
                }
                val l = layout(s, p, w, Layout.Alignment.ALIGN_CENTER)
                need(l.height + 4f)
                c.save(); c.translate(mg + side, y); l.draw(c); c.restore()
                y += l.height + 3f
            }
            y = Math.max(y, top + 56f)
            y += 4f
            c.drawRect(mg, y, pw - mg, y + 2f, Paint().apply { color = NAVY })
            y += 16f
        }

        fun row(cells: List<String>, ws: List<Float>, p: TextPaint, bg: Int?, header: List<String>?, hp: TextPaint, aligns: List<Layout.Alignment>?, hdrColor: Int) {
            val ls = cells.mapIndexed { i, s ->
                layout(s, p, (ws[i] - 8f).toInt(), aligns?.getOrNull(i) ?: Layout.Alignment.ALIGN_NORMAL)
            }
            val h = (ls.maxOfOrNull { it.height } ?: 12) + 10f
            val limit = bottomLimit
            val border = Paint().apply { color = 0xFF222222.toInt(); style = Paint.Style.STROKE; strokeWidth = 0.7f }
            if (y + h > limit && h <= limit - 70f) {
                newPage()
                if (header != null) row(header, ws, hp, hdrColor, null, hp, aligns, hdrColor)
            }
            var offset = 0f
            while (offset < h) {
                var avail = limit - y
                if (avail < 24f) {
                    newPage()
                    if (header != null) row(header, ws, hp, hdrColor, null, hp, aligns, hdrColor)
                    avail = limit - y
                }
                val sl = Math.min(h - offset, avail)
                if (bg != null) c.drawRect(x0, y, x0 + ws.sum(), y + sl, Paint().apply { color = bg })
                var x = x0
                ls.forEachIndexed { i, l ->
                    c.save()
                    c.clipRect(x, y, x + ws[i], y + sl)
                    c.translate(x + 4f, y + 5f - offset)
                    l.draw(c)
                    c.restore()
                    c.drawRect(x, y, x + ws[i], y + sl, border)
                    x += ws[i]
                }
                y += sl
                offset += sl
            }
        }

        fun groupRow(g: GRow, tw: Float, tint: Int, color: Int) {
            need(24f)
            c.drawRect(x0, y, x0 + tw, y + 20f, fill(tint))
            val bp = paint(color, 10f, true)
            c.drawText(g.label, x0 + 6f, y + 14f, bp)
            if (g.sub.isNotBlank()) c.drawText(g.sub, x0 + tw - 6f - bp.measureText(g.sub), y + 14f, bp)
            y += 20f
        }

        fun table(
            headers: List<String>, weights: List<Float>, rows: List<Any>,
            aligns: List<Layout.Alignment>? = null, hdrColor: Int = NAVY, tw: Float? = null, tint: Int = 0xFFDCE6F7.toInt(), fs: Float = 9f, zebra: Boolean = true
        ) {
            val total = tw ?: (pw - 2 * mg)
            val sw = weights.sum()
            val ws = weights.map { it / sw * total }
            val hp = paint(Color.WHITE, fs, true)
            val bp = paint(0xFF1B1B1B.toInt(), fs)
            row(headers, ws, hp, hdrColor, null, hp, aligns, hdrColor)
            var k = 0
            rows.forEach { r ->
                if (r is GRow) groupRow(r, total, tint, hdrColor)
                else {
                    val cells = (r as List<*>).map { it.toString() }
                    row(cells, ws, bp, if (zebra && k % 2 == 0) 0xFFF4F7FC.toInt() else null, headers, hp, aligns, hdrColor)
                    k++
                }
            }
            y += 10f
        }

        fun groupedTable(headers: List<String>, weights: List<Float>, groups: List<Pair<String, List<List<String>>>>, hdrColor: Int, fs: Float) {
            val total = pw - 2 * mg
            val ws = weights.map { it / weights.sum() * total }
            val hp = paint(Color.WHITE, fs + 1f, true)
            val bp = paint(0xFF111111.toInt(), fs)
            val ctr = List(headers.size) { Layout.Alignment.ALIGN_CENTER }
            val border = Paint().apply { color = 0xFF222222.toInt(); style = Paint.Style.STROKE; strokeWidth = 0.7f }
            row(headers, ws, hp, hdrColor, null, hp, ctr, hdrColor)
            groups.forEach { (label, rows) ->
                val ls = rows.map { r -> r.mapIndexed { i, s -> layout(s, bp, (ws[i] - 8f).toInt(), Layout.Alignment.ALIGN_CENTER) } }
                val hs = ls.map { l -> (l.maxOfOrNull { it.height } ?: 12) + 10f }
                val full = hs.sum()
                if (y + full > bottomLimit && full <= bottomLimit - 140f) {
                    newPage()
                    row(headers, ws, hp, hdrColor, null, hp, ctr, hdrColor)
                }
                var merged = y + full <= bottomLimit
                val startY = y
                ls.forEachIndexed { ri, cells ->
                    if (y + hs[ri] > bottomLimit) {
                        newPage()
                        row(headers, ws, hp, hdrColor, null, hp, ctr, hdrColor)
                        merged = false
                    }
                    var x = x0 + ws[0]
                    for (ci in 1 until ws.size) {
                        c.save(); c.clipRect(x, y, x + ws[ci], y + hs[ri]); c.translate(x + 4f, y + 5f); cells[ci].draw(c); c.restore()
                        c.drawRect(x, y, x + ws[ci], y + hs[ri], border)
                        x += ws[ci]
                    }
                    if (!merged) {
                        c.drawRect(x0, y, x0 + ws[0], y + hs[ri], border)
                        if (ri == 0) { c.save(); c.translate(x0 + 4f, y + 5f); cells[0].draw(c); c.restore() }
                    }
                    y += hs[ri]
                }
                if (merged) {
                    val lab = layout(label, paint(0xFF111111.toInt(), fs, true), (ws[0] - 8f).toInt(), Layout.Alignment.ALIGN_CENTER)
                    c.drawRect(x0, startY, x0 + ws[0], y, border)
                    c.save(); c.translate(x0 + 4f, startY + (y - startY - lab.height) / 2f); lab.draw(c); c.restore()
                }
            }
            y += 10f
        }

        fun cellText(t: String, x: Float, yy: Float, w: Float, p: TextPaint) {
            c.drawText(t, x + (w - p.measureText(t)) / 2f, yy, p)
        }

        // Fiche compacte : les champs sont rangés en grille (plusieurs par ligne) pour économiser les pages
        fun dense(titleText: String, pairs: List<Pair<String, String>>, cols: Int = 4) {
            val total = pw - 2 * mg
            val cw = total / cols
            val lp = paint(0xFF777777.toInt(), 7f, true)
            val vp = paint(0xFF111111.toInt(), 8.5f)
            val tl = layout(titleText, paint(NAVY, 10f, true), (total - 12f).toInt())
            val cells = pairs.map { (l, v) -> layout(l, lp, (cw - 10f).toInt()) to layout(v, vp, (cw - 10f).toInt()) }
            val chunks = cells.chunked(cols)
            val hs = chunks.map { ch -> ch.maxOf { it.first.height + it.second.height } + 7f }
            need(Math.min(tl.height + 14f + hs.sum() + 8f, ph - 100f))
            c.drawRect(mg, y, mg + total, y + tl.height + 8f, Paint().apply { color = 0xFFDCE6F7.toInt() })
            c.save(); c.translate(mg + 6f, y + 4f); tl.draw(c); c.restore()
            y += tl.height + 12f
            chunks.forEachIndexed { ri, ch ->
                if (y + hs[ri] > bottomLimit) newPage()
                ch.forEachIndexed { ci, pr ->
                    val x = mg + ci * cw + 5f
                    c.save(); c.translate(x, y); pr.first.draw(c); c.restore()
                    c.save(); c.translate(x, y + pr.first.height); pr.second.draw(c); c.restore()
                }
                y += hs[ri]
            }
            c.drawRect(mg, y, mg + total, y + 0.8f, Paint().apply { color = 0xFFB4BCCB.toInt() })
            y += 8f
        }

        fun card(titleText: String, pairs: List<Pair<String, String>>) {
            val total = pw - 2 * mg
            val tl = layout(titleText, paint(NAVY, 11f, true), (total - 16f).toInt())
            need(tl.height + 50f)
            c.drawRect(mg, y, mg + total, y + tl.height + 10f, Paint().apply { color = 0xFFDCE6F7.toInt() })
            c.save(); c.translate(mg + 8f, y + 5f); tl.draw(c); c.restore()
            y += tl.height + 16f
            val lp = paint(0xFF666666.toInt(), 9f, true)
            val vp = paint(0xFF111111.toInt(), 10f)
            pairs.forEach { (l, v) ->
                val a = layout(l, lp, 150)
                val b = layout(v, vp, (total - 170).toInt())
                val h = Math.max(a.height, b.height) + 5f
                need(h)
                c.save(); c.translate(mg + 8f, y); a.draw(c); c.restore()
                c.save(); c.translate(mg + 170f, y); b.draw(c); c.restore()
                y += h
            }
            y += 10f
        }

        fun save(f: File): File {
            close()
            FileOutputStream(f).use { doc.writeTo(it) }
            doc.close()
            return f
        }
    }

    private fun cols(m: Mod) = m.fields.filter { it.type != FT.PHOTO }

    private fun weight(f: Fld): Float = when (f.type) {
        FT.DATE, FT.TIME -> 1f
        FT.NUMBER, FT.CALC -> 0.9f
        FT.CHOICE -> 1f
        FT.COMBO -> 1.5f
        FT.LONG, FT.CHURCHLIST -> 2.4f
        FT.CHURCH -> 1.3f
        FT.PHONE -> 1.2f
        FT.EMAIL -> 1.8f
        FT.PHOTO -> 0.6f
        FT.TEXT -> 1.5f
    }

    fun pdf(ctx: Context, m: Mod, recs: List<Rec>, year: Int, p: Profile, asCards: Boolean = false, note: String? = null): File {
        if (m.docCols.isNotEmpty() && !asCards) return docPdf(ctx, m, recs, year, p, note)
        val cs = cols(m)
        val dense = !asCards && cs.size > 12
        val tour = m.id == "tournee" && !asCards
        val landscape = !asCards && !tour && cs.size > 6
        val pdf = Pdf(landscape, !asCards, logo(ctx), if (asCards) null else p)
        pdf.newPage()
        if (asCards) pdf.centeredLegacy(headerLines(m, year, p, note)) else pdf.centered(headerLines(m, year, p, note))
        val body = pdf.paint(0xFF222222.toInt(), 10f)
        val bold = pdf.paint(NAVY, 11f, true)
        if (recs.isEmpty()) {
            pdf.text("Aucune donnée.", body, pdf.mg, 400)
        } else if (tour) {
            val sorted = recs.sortedBy { parseDate(it.data["date"]) ?: 0L }
            val groups = ArrayList<Pair<String, List<List<String>>>>()
            var lastKey = ""
            var cur = ArrayList<List<String>>()
            var curLabel = ""
            sorted.forEach { r ->
                val t = parseDate(r.data["date"])
                val cal = Calendar.getInstance().apply { timeInMillis = t ?: 0L }
                val key = if (t == null) "?" else "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH)}"
                val lab = (if (t == null) r.data["mois"].orEmpty() else MONTHS[cal.get(Calendar.MONTH)]).uppercase(Locale.FRANCE)
                if (key != lastKey) {
                    if (cur.isNotEmpty()) groups.add(curLabel to cur)
                    cur = ArrayList(); lastKey = key; curLabel = lab
                }
                val day = if (t == null) "" else cal.get(Calendar.DAY_OF_MONTH).toString()
                val first = if (cur.isEmpty()) lab else ""
                cur.add(listOf(first, r.data["jour"].orEmpty(), day, r.data["programmes"].orEmpty(), r.data["formations"].orEmpty(), r.data["eglise"].orEmpty()))
            }
            if (cur.isNotEmpty()) groups.add(curLabel to cur)
            pdf.groupedTable(
                listOf("MOIS", "JOURS", "DATE", "PROGRAMME", "FORMATION", "EGLISE"),
                listOf(0.95f, 0.95f, 0.55f, 2.4f, 2.0f, 1.3f), groups, TEAL, 9f
            )
        } else if (asCards) {
            recs.forEach { r ->
                pdf.card(titleOf(m, r.data), cs.mapNotNull { f ->
                    val v = display(m, f, r.data[f.key])
                    if (v.isBlank()) null else fullLabel(f) to v
                })
            }
        } else if (dense) {
            recs.forEach { r ->
                pdf.dense(titleOf(m, r.data), cs.mapNotNull { f ->
                    val v = display(m, f, r.data[f.key])
                    if (v.isBlank()) null else fullLabel(f) to v
                })
            }
        } else {
            val fs = if (cs.size <= 7) 9f else if (cs.size <= 10) 8f else 7f
            val ctr = cs.map { Layout.Alignment.ALIGN_CENTER }
            pdf.table(cs.map { fullLabel(it).uppercase(Locale.FRANCE) }, cs.map { weight(it) }, recs.map { r -> cs.map { f -> display(m, f, r.data[f.key]) } }, ctr, TEAL, null, 0xFFDCE6F7.toInt(), fs, false)
        }
        if (!asCards && recs.isNotEmpty()) {
            m.sumKeys.forEach { k ->
                val f = m.field(k) ?: return@forEach
                val s = fmtN(recs.sumOf { num(it.data[k]) }) + if (isMoney(m, k)) " Ar" else ""
                pdf.text("Total ${f.label} : $s", bold, pdf.mg, 500)
            }
        }
        val suffix = if (note.isNullOrBlank()) "" else "_" + safe(note)
        return pdf.save(File(dir(ctx), "${safe(m.title)}_$year$suffix.pdf"))
    }

    private fun logo(ctx: Context): Bitmap? = try {
        BitmapFactory.decodeResource(ctx.resources, R.drawable.logo_sda)
    } catch (e: Exception) {
        null
    }

    private fun pastorLines(p: Profile): List<String> {
        val l = ArrayList<String>()
        if (p.name.isNotBlank()) l.add("Pasteur ${p.name}")
        if (p.district.isNotBlank()) l.add(if (p.district.trim().startsWith("district", true)) p.district.trim() else "District de ${p.district.trim()}")
        return l
    }

    // ---------- PDF « document » (matériel, commandes) ----------
    private fun docPdf(ctx: Context, m: Mod, recs: List<Rec>, year: Int, p: Profile, note: String?): File {
        val color = when (m.group) {
            "eds" -> 0xFF8E1B3F.toInt()
            "materiel" -> 0xFF5B3A9E.toInt()
            else -> GROUPS.first { it.id == m.group }.color.toInt()
        }
        val tint = (color and 0x00FFFFFF) or 0x1F000000
        val fs = m.docCols.mapNotNull { m.field(it) }
        val pdf = Pdf(true, true, logo(ctx))
        pdf.newPage()
        pdf.drawLogo(pdf.mg, 34f, 52f)
        val tx0 = pdf.mg + 66f
        pdf.c.drawText(m.title.uppercase(Locale.FRANCE), tx0, 58f, pdf.paint(color, 21f, true))
        val sub = (if (m.group == "eds") "Taona $year" else "Année $year") + (if (note.isNullOrBlank()) "" else " · $note")
        pdf.c.drawText(sub, tx0, 78f, pdf.paint(0xFF444444.toInt(), 12f, true))
        pdf.y = 96f
        pdf.c.drawRect(pdf.mg, pdf.y, pdf.pw - pdf.mg, pdf.y + 2.5f, fill(color))
        pdf.y += 14f
        val info = ArrayList<Pair<String, String>>()
        if (p.name.isNotBlank()) info.add("Responsable" to p.name)
        if (p.phone.isNotBlank()) info.add("Téléphone" to p.phone)
        if (p.district.isNotBlank()) info.add("District" to p.district)
        info.add("Date d'export" to todayStr())
        val boxH = info.size * 16f + 14f
        pdf.c.drawRoundRect(RectF(pdf.mg, pdf.y, pdf.pw - pdf.mg, pdf.y + boxH), 10f, 10f, fill(tint))
        val lp = pdf.paint(0xFF666666.toInt(), 9.5f)
        val vp = pdf.paint(0xFF111111.toInt(), 10.5f, true)
        var iy = pdf.y + 17f
        info.forEach { (l, v) ->
            pdf.c.drawText(l, pdf.mg + 14f, iy, lp)
            pdf.c.drawText(v, pdf.mg + 130f, iy, vp)
            iy += 16f
        }
        pdf.y += boxH + 14f

        val headers = listOf("N°") + fs.map { fullLabel(it) + if (isMoney(m, it.key)) " (Ar)" else "" }
        val weights = listOf(0.4f) + fs.map { weight(it) }
        val aligns = listOf(Layout.Alignment.ALIGN_CENTER) + fs.map {
            if (it.type == FT.NUMBER || it.type == FT.CALC) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
        }
        fun cell(f: Fld, r: Rec): String {
            val v = r.data[f.key].orEmpty()
            if (v.isBlank()) return ""
            if (f.type == FT.NUMBER || f.type == FT.CALC) return v.trim().replace(',', '.').toDoubleOrNull()?.let { fmtN(it) } ?: v
            return v
        }
        val items = ArrayList<Any>()
        var n = 1
        val g = m.docGroup
        if (g != null) {
            recs.groupBy { it.data[g].orEmpty().ifBlank { "—" } }.toSortedMap().forEach { (label, list) ->
                val subTotal = if (m.field("total") != null) fmtN(list.sumOf { num(it.data["total"]) }) + " Ar" else ""
                items.add(GRow(label.uppercase(Locale.FRANCE), subTotal))
                list.forEach { r -> items.add(listOf(n.toString()) + fs.map { cell(it, r) }); n++ }
            }
        } else {
            recs.forEach { r -> items.add(listOf(n.toString()) + fs.map { cell(it, r) }); n++ }
        }
        if (recs.isEmpty()) {
            pdf.text("Aucune donnée.", pdf.paint(0xFF222222.toInt(), 10f), pdf.mg, 400)
        } else {
            pdf.table(headers, weights, items, aligns, color, null, tint)
            val totals = listOf("") + fs.mapIndexed { i, f ->
                if (f.key in m.sumKeys) fmtN(recs.sumOf { num(it.data[f.key]) }) else if (i == 0) "TOTAL" else ""
            }
            val ws = weights.map { it / weights.sum() * (pdf.pw - 2 * pdf.mg) }
            pdf.row(totals, ws, pdf.paint(color, 10f, true), tint, null, pdf.paint(Color.WHITE, 9f, true), aligns, color)
        }
        val suffix = if (note.isNullOrBlank()) "" else "_" + safe(note)
        return pdf.save(File(dir(ctx), "${safe(m.title)}_$year$suffix.pdf"))
    }

    fun formPdf(ctx: Context, m: Mod, r: Rec, p: Profile): File = Forms.absence(ctx, p, withCalc(m, r.data))

    // ---------- Lettres ----------
    private fun letterhead(pdf: Pdf, p: Profile, church: String) {
        pdf.drawLogo(pdf.mg, 38f, 56f)
        val x = pdf.mg + 70f
        val b = pdf.paint(Color.BLACK, 11f, true)
        val n = pdf.paint(Color.BLACK, 11f)
        var yy = 52f
        if (p.federation.isNotBlank()) { pdf.c.drawText(p.federation, x, yy, b); yy += 14f }
        if (p.district.isNotBlank()) {
            val pre = "DISTRICT DE "
            pdf.c.drawText(pre, x, yy, n)
            pdf.c.drawText(p.district.uppercase(Locale.FRANCE), x + n.measureText(pre), yy, b)
            yy += 14f
        }
        pdf.c.drawText("EGLISE ADVENTISTE DU SEPTIEME JOUR", x, yy, n); yy += 14f
        if (church.isNotBlank()) { pdf.c.drawText(church.uppercase(Locale.FRANCE), x, yy, b); yy += 14f }
        pdf.y = Math.max(yy, 100f) + 4f
        pdf.c.drawRect(pdf.mg, pdf.y, pdf.pw - pdf.mg, pdf.y + 1.5f, Paint().apply { color = Color.BLACK })
        pdf.y += 34f
    }

    /** Affiliation religieuse : mise en page identique au modèle (tout en noir). */
    private fun affiliation(ctx: Context, r: Rec, p: Profile): File {
        val pdf = Pdf(false, footer = false, logo = logo(ctx))
        pdf.newPage()
        val c = pdf.c
        fun fx(px: Float) = px * 0.775f
        fun fy(py: Float) = (py - 100f) * 0.775f + 62f
        val sz = 11.5f
        val n = pdf.paint(Color.BLACK, sz)
        val b = pdf.paint(Color.BLACK, sz, true)
        val ital = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF222222.toInt(); textSize = sz - 1.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.ITALIC)
        }
        val boldItal = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK; textSize = sz - 1.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
        }
        fun txt(s: String, px: Float, py: Float, pt: TextPaint) = c.drawText(s, fx(px), fy(py), pt)
        fun fit(s: String, px: Float, py: Float) {
            val pt = pdf.paint(Color.BLACK, sz, true)
            while (pt.measureText(s) > pdf.pw - 28f - fx(px) && pt.textSize > 7f) pt.textSize -= 0.5f
            c.drawText(s, fx(px), fy(py), pt)
        }
        val d = r.data
        val district = p.district.uppercase(Locale.FRANCE)
        val church = d["eglise"].orEmpty().uppercase(Locale.FRANCE)
        val person = d["etudiant"].orEmpty()
        val naiss = fmtDateCap(d["naissance"])
        val dateLine = longDate(d["date_lettre"].orEmpty().ifBlank { todayStr() })

        pdf.drawLogo(fx(15f), fy(113f), 54f)
        if (p.federation.isNotBlank()) txt(p.federation, 97f, 118f, b)
        txt("DISTRICT DE", 98f, 135f, n)
        txt(district, 203f, 135f, b)
        txt("EGLISE ADVENTISTE DU SEPTIEME JOUR", 97f, 155f, n)
        if (church.isNotBlank()) txt(church, 97f, 172f, b)
        c.drawRect(fx(8f), fy(190f), pdf.pw - 26f, fy(190f) + 1.2f, Paint().apply { color = Color.BLACK })

        txt("AFFILIATION RELIGIEUSE", 203f, 247f, b)
        c.drawRect(fx(200f), fy(263f), fx(488f), fy(263f) + 1.2f, Paint().apply { color = Color.BLACK })

        txt("Je soussigné,  Pasteur", 202f, 322f, n)
        fit(p.name, 392f, 322f)
        txt("du District", 108f, 342f, n)
        fit(district, 203f, 342f)
        txt("de la fédération des Eglises Adventistes Du Septième Jour de Madagascar", 96f, 361f, n)
        txt("Certifie que :", 96f, 381f, n)

        txt("M/Mme/Mlle", 96f, 436f, n)
        fit(if (naiss.isBlank()) person else "$person, né le $naiss", 203f, 436f)
        txt("est membre de notre Eglise et comme tel,", 96f, 455f, n)
        txt("observe le Samedi comme Jour consacré au service religieux.", 96f, 471f, n)

        val body = "Au sein de notre communauté, l'intéressé participe régulièrement aux activités religieuses, aux enseignements spirituels ainsi qu'aux actions communautaires organisées par notre église. Son comportement est conforme aux valeurs de respect, de discipline, d'intégrité et de solidarité que nous promouvons."
        val l1 = pdf.layout(body, n, (pdf.pw - 28f - fx(96f)).toInt())
        c.save(); c.translate(fx(96f), fy(511f) - sz); l1.draw(c); c.restore()
        val l2 = pdf.layout("La présente lettre est délivrée à la demande de l'intéressé pour servir et valoir ce que de droit auprès de votre établissement.", n, (pdf.pw - 28f - fx(96f)).toInt())
        c.save(); c.translate(fx(96f), fy(603f) - sz); l2.draw(c); c.restore()

        txt("Date :", 392f, 679f, n)
        txt(dateLine, 494f, 679f, b)
        txt("Le Pasteur", 392f, 716f, n)
        txt(p.name, 392f, 806f, b)
        txt("Pasteur de l'église Adventiste du Septième Jour", 392f, 824f, ital)
        if (p.federation.isNotBlank()) txt(p.federation, 392f, 843f, boldItal)
        txt("District:", 392f, 863f, ital)
        txt(district, 450f, 863f, b)
        return pdf.save(File(dir(ctx), "Affiliation_${safe(person.ifBlank { "lettre" })}.pdf"))
    }

    fun letter(ctx: Context, m: Mod, r: Rec, p: Profile): File {
        if (m.id == "lt_affiliation") return affiliation(ctx, r, p)
        val d = m.letter!!.invoke(r.data, p)
        val pdf = Pdf(false, footer = false, logo = logo(ctx))
        pdf.newPage()
        val w = (pdf.pw - 2 * pdf.mg).toInt()
        val body = pdf.paint(Color.BLACK, 12f)
        val bold = pdf.paint(Color.BLACK, 12f, true)
        letterhead(pdf, p, r.data["eglise"].orEmpty())
        if (d.official) {
            val tx = pdf.pw * 0.26f
            val tw = bold.measureText(d.subject)
            pdf.c.drawText(d.subject, tx, pdf.y, bold)
            pdf.c.drawRect(tx, pdf.y + 12f, tx + Math.max(tw, pdf.pw * 0.375f), pdf.y + 13.5f, Paint().apply { color = Color.BLACK })
            pdf.y += 38f
            d.paragraphs.forEach { pdf.text(it, body, pdf.mg + 6f, w - 12, 14f) }
            pdf.y += 10f
            val sx = pdf.pw / 2f - 30f
            val sw = (pdf.pw - pdf.mg - sx).toInt()
            pdf.text("Date : ${d.dateLine}", body, sx, sw, 6f)
            pdf.text("Le Pasteur", body, sx, sw, 52f)
            pdf.text(p.name, bold, sx, sw, 2f)
            pdf.text("Pasteur de l'église Adventiste du Septième Jour", pdf.paint(0xFF444444.toInt(), 10f), sx, sw, 2f)
            if (p.federation.isNotBlank()) pdf.text(p.federation, pdf.paint(Color.BLACK, 10f, true), sx, sw, 2f)
            if (p.district.isNotBlank()) pdf.text("District : ${p.district}", pdf.paint(0xFF444444.toInt(), 10f), sx, sw, 2f)
        } else {
            val place = (if (p.district.isNotBlank()) p.district + ", le " else "Le ") + todayStr()
            pdf.c.drawText(place, pdf.pw - pdf.mg - body.measureText(place), pdf.y, body)
            pdf.y += 28f
            pdf.text("À l'attention de : ${d.recipient}", bold, pdf.mg, w, 14f)
            pdf.text("Objet : ${d.subject}", bold, pdf.mg, w, 20f)
            pdf.text("Madame, Monsieur,", body, pdf.mg, w, 12f)
            d.paragraphs.forEach { pdf.text(it, body, pdf.mg, w, 12f) }
            pdf.y += 6f
            pdf.text("Respectueusement,", body, pdf.mg, w, 40f)
            pdf.text(if (p.name.isNotBlank()) "Pasteur ${p.name}" else "Le Pasteur", bold, pdf.mg, w, 4f)
        }
        return pdf.save(File(dir(ctx), "Lettre_${safe(m.title)}.pdf"))
    }

    // ---------- Récapitulatif baptêmes ----------
    fun recapBap(ctx: Context, all: List<Rec>, year: Int?, p: Profile): File {
        val r = bapRecap(all, year)
        return recapDraw(
            ctx, listOf("CAHIER DE BORD", "Récapitulatif des baptêmes", if (year == null) "Toutes les années" else year.toString()),
            r.tri, r.total, r.churches, p, "TOTAL DE BAPTÊME", "Nbr baptême", "Diagramme de baptême par trimestre",
            "Recap_baptemes_${year ?: "tous"}.pdf"
        )
    }

    fun recapTour(ctx: Context, all: List<Rec>, year: Int?, p: Profile): File {
        val r = tourRecap(all, year)
        return recapDraw(
            ctx, listOf("PLANNING", "Récapitulatif des tournées", if (year == null) "Toutes les années" else year.toString()),
            r.tri, r.total, r.churches, p, "TOTAL DE TOURNÉES", "Nbr de tournées", "Diagramme des tournées par trimestre",
            "Recap_tournees_${year ?: "toutes"}.pdf"
        )
    }

    private fun recapDraw(
        ctx: Context, lines: List<String>, tri: IntArray, total: Int, churches: List<Pair<String, Int>>, p: Profile,
        totalLabel: String, colLabel: String, chartTitle: String, file: String
    ): File {
        val pdf = Pdf(true, true, logo(ctx), p)
        pdf.newPage()
        pdf.centered(lines + pastorLines(p))
        val gap = 10f
        val cw = (pdf.pw - 2 * pdf.mg - 4 * gap) / 5f
        val labels = listOf("1er Trimestre", "2ème Trimestre", "3ème Trimestre", "4ème Trimestre", totalLabel)
        val cols = intArrayOf(0xFF3B5BA9.toInt(), 0xFF2E9E57.toInt(), 0xFFE0A526.toInt(), 0xFFD33A3A.toInt(), NAVY)
        for (i in 0 until 5) {
            val x = pdf.mg + i * (cw + gap)
            val v = if (i < 4) tri[i] else total
            pdf.c.drawRoundRect(RectF(x, pdf.y, x + cw, pdf.y + 54f), 10f, 10f, Paint().apply { color = 0xFFEEF3FC.toInt() })
            pdf.c.drawRect(x, pdf.y + 6f, x + 4f, pdf.y + 48f, Paint().apply { color = cols[i] })
            pdf.c.drawText(labels[i], x + 12f, pdf.y + 18f, pdf.paint(0xFF444444.toInt(), 9f, true))
            pdf.c.drawText("$v", x + 12f, pdf.y + 42f, pdf.paint(cols[i], 20f, true))
            if (i < 4) pdf.c.drawText(pctText(v.toDouble(), total.toDouble()), x + cw - 12f - pdf.paint(0xFF000000.toInt(), 11f, true).measureText(pctText(v.toDouble(), total.toDouble())), pdf.y + 42f, pdf.paint(0xFF222222.toInt(), 11f, true))
        }
        pdf.y += 74f
        val yStart = pdf.y
        val items = ArrayList<Any>()
        churches.forEach { items.add(listOf(it.first, it.second.toString())) }
        items.add(listOf("TOTAL", total.toString()))
        pdf.table(listOf("Église", colLabel), listOf(2f, 1f), items, listOf(Layout.Alignment.ALIGN_NORMAL, Layout.Alignment.ALIGN_OPPOSITE), NAVY, 320f)
        val yEnd = pdf.y
        // diagramme par trimestre
        val cx = pdf.mg + 360f
        val cwid = pdf.pw - pdf.mg - cx
        val base = yStart + 170f
        pdf.c.drawText(chartTitle, cx, yStart + 12f, pdf.paint(NAVY, 11f, true))
        val mx = Math.max(1, tri.maxOrNull() ?: 1).toFloat()
        val bw = cwid / 4f
        for (i in 0 until 4) {
            val hgt = 120f * tri[i] / mx
            val bx = cx + i * bw + bw * 0.2f
            pdf.c.drawRect(bx, base - hgt, bx + bw * 0.6f, base, Paint().apply { color = cols[i] })
            val t = "${tri[i]}"
            pdf.c.drawText(t, bx + bw * 0.3f - pdf.paint(0xFF000000.toInt(), 9f, true).measureText(t) / 2f, base - hgt - 4f, pdf.paint(0xFF222222.toInt(), 9f, true))
            val tl = "Trimestre ${i + 1}"
            pdf.c.drawText(tl, bx + bw * 0.3f - pdf.paint(0xFF000000.toInt(), 8f).measureText(tl) / 2f, base + 12f, pdf.paint(0xFF444444.toInt(), 8f))
        }
        pdf.c.drawRect(cx, base, cx + cwid, base + 1f, Paint().apply { color = 0xFF888888.toInt() })
        pdf.y = Math.max(yEnd, base + 24f)
        return pdf.save(File(dir(ctx), file))
    }

    fun absenceForm(ctx: Context, r: Rec, p: Profile): File = Forms.absence(ctx, p, withCalc(MODS.getValue("absence"), r.data))

    // ---------- Récapitulatif EDS ----------
    fun recapEds(ctx: Context, rows: List<EdsRow>, year: Int, p: Profile): File {
        val pdf = Pdf(true, true, logo(ctx))
        pdf.newPage()
        pdf.centeredLegacy(listOf("COMMANDE ÉCOLE DU SABBAT", "Récapitulatif général de l'École du Sabbat", year.toString()) + pastorLines(p))
        val labelW = 150f
        val cw = (pdf.pw - 2 * pdf.mg - labelW) / 12f
        val tri = listOf("PREMIÈRE TRIMESTRE", "DEUXIÈME TRIMESTRE", "TROISIÈME TRIMESTRE", "QUATRIÈME TRIMESTRE")
        val tc = intArrayOf(0xFF92D050.toInt(), 0xFFFFE699.toInt(), 0xFFB4C6E7.toInt(), 0xFFF4B183.toInt())
        val line = Paint().apply { color = 0xFF9AA5B8.toInt(); style = Paint.Style.STROKE; strokeWidth = 0.6f }
        val hp = pdf.paint(0xFF111111.toInt(), 8f, true)
        val bp = pdf.paint(0xFF111111.toInt(), 8f)
        val rh = 17f
        var y = pdf.y
        // en-têtes
        for (t in 0 until 4) {
            val x = pdf.mg + labelW + t * 3 * cw
            pdf.c.drawRect(x, y, x + 3 * cw, y + rh, Paint().apply { color = tc[t] })
            pdf.c.drawRect(x, y, x + 3 * cw, y + rh, line)
            pdf.cellText(tri[t], x, y + 12f, 3 * cw, pdf.paint(0xFF111111.toInt(), 7.5f, true))
        }
        y += rh
        pdf.c.drawRect(pdf.mg, y, pdf.mg + labelW, y + rh, line)
        pdf.cellText("Kilasy", pdf.mg, y + 12f, labelW, hp)
        for (i in 0 until 12) {
            val x = pdf.mg + labelW + i * cw
            pdf.c.drawRect(x, y, x + cw, y + rh, line)
            pdf.cellText(listOf("Nafarana", "Mambra", "%")[i % 3], x, y + 12f, cw, hp)
        }
        y += rh
        val totN = DoubleArray(4)
        val totM = DoubleArray(4)
        rows.forEach { r ->
            pdf.c.drawRect(pdf.mg, y, pdf.mg + labelW, y + rh, line)
            pdf.c.drawText(r.label, pdf.mg + 4f, y + 12f, bp)
            for (t in 0 until 4) {
                totN[t] += r.naf[t]; totM[t] += r.mam[t]
                val vals = listOf(if (r.naf[t] == 0.0) "-" else fmt(r.naf[t]), if (r.mam[t] == 0.0) "-" else fmt(r.mam[t]), pctText(r.naf[t], r.mam[t]))
                for (k in 0 until 3) {
                    val x = pdf.mg + labelW + (t * 3 + k) * cw
                    pdf.c.drawRect(x, y, x + cw, y + rh, line)
                    pdf.cellText(vals[k], x, y + 12f, cw, bp)
                }
            }
            y += rh
        }
        pdf.c.drawRect(pdf.mg, y, pdf.mg + labelW, y + rh, line)
        pdf.c.drawText("Totaliny :", pdf.mg + 4f, y + 12f, hp)
        for (t in 0 until 4) {
            val vals = listOf(fmt(totN[t]), fmt(totM[t]), pctText(totN[t], totM[t]))
            for (k in 0 until 3) {
                val x = pdf.mg + labelW + (t * 3 + k) * cw
                pdf.c.drawRect(x, y, x + cw, y + rh, line)
                pdf.cellText(vals[k], x, y + 12f, cw, hp)
            }
        }
        y += rh + 14f
        // cartes de synthèse
        val names = listOf("Trimestre I", "Trimestre II", "Trimestre III", "Trimestre IV")
        val cc = intArrayOf(0xFF3B5BA9.toInt(), 0xFF2E9E57.toInt(), 0xFF9A7B12.toInt(), 0xFFD33A3A.toInt())
        val w4 = (pdf.pw - 2 * pdf.mg - 3 * 10f) / 4f
        pdf.c.drawText("POURCENTAGE ET NOMBRE DE COMMANDE EDS", pdf.mg, y + 4f, pdf.paint(0xFF111111.toInt(), 9f, true))
        y += 12f
        for (t in 0 until 4) {
            val x = pdf.mg + t * (w4 + 10f)
            pdf.c.drawRoundRect(RectF(x, y, x + w4, y + 50f), 10f, 10f, Paint().apply { color = 0xFFEEF3FC.toInt() })
            pdf.c.drawRect(x, y + 6f, x + 4f, y + 44f, Paint().apply { color = cc[t] })
            pdf.c.drawText(names[t], x + 14f, y + 18f, pdf.paint(cc[t], 10f, true))
            pdf.c.drawText(pctText(totN[t], totM[t]), x + 14f, y + 40f, pdf.paint(cc[t], 15f, true))
            pdf.c.drawText(fmt(totN[t]), x + w4 - 14f - pdf.paint(0xFF000000.toInt(), 15f, true).measureText(fmt(totN[t])), y + 40f, pdf.paint(0xFF111111.toInt(), 15f, true))
        }
        pdf.y = y + 60f
        return pdf.save(File(dir(ctx), "Recap_EDS_$year.pdf"))
    }

    // ---------- Excel (.xlsx minimal) ----------
    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun colName(i: Int): String {
        var n = i
        var s = ""
        do {
            s = ('A' + n % 26) + s
            n = n / 26 - 1
        } while (n >= 0)
        return s
    }

    fun xlsx(ctx: Context, m: Mod, recs: List<Rec>, year: Int, p: Profile, note: String? = null): File {
        val cs = cols(m)
        val lines = headerLines(m, year, p, note)
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><cols>""")
        cs.indices.forEach { sb.append("""<col min="${it + 1}" max="${it + 1}" width="24" customWidth="1"/>""") }
        sb.append("</cols><sheetData>")
        lines.forEachIndexed { i, s ->
            val rn = i + 1
            val st = if (i == 1) 2 else 3
            sb.append("<row r=\"$rn\"><c r=\"B$rn\" t=\"inlineStr\" s=\"$st\"><is><t>${esc(s)}</t></is></c></row>")
        }
        val hr = Math.max(lines.size, 5) + 2
        sb.append("<row r=\"$hr\">")
        cs.forEachIndexed { i, f -> sb.append("<c r=\"${colName(i)}$hr\" t=\"inlineStr\" s=\"1\"><is><t>${esc(fullLabel(f))}</t></is></c>") }
        sb.append("</row>")
        recs.forEachIndexed { ri, r ->
            val rn = hr + 1 + ri
            sb.append("<row r=\"$rn\">")
            cs.forEachIndexed { ci, f ->
                val v = r.data[f.key].orEmpty()
                if (v.isNotBlank()) {
                    val dv = v.replace(',', '.').toDoubleOrNull()
                    if ((f.type == FT.NUMBER || f.type == FT.CALC) && dv != null)
                        sb.append("<c r=\"${colName(ci)}$rn\"><v>$dv</v></c>")
                    else
                        sb.append("<c r=\"${colName(ci)}$rn\" t=\"inlineStr\"><is><t xml:space=\"preserve\">${esc(v)}</t></is></c>")
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData><drawing r:id=\"rId1\"/></worksheet>")
        val sheetName = esc(m.title.replace(Regex("[\\[\\]:*?/\\\\]"), " ").take(31))
        val suffix = if (note.isNullOrBlank()) "" else "_" + safe(note)
        val prefix = if (recs.isEmpty()) "Modele_" else ""
        val f = File(dir(ctx), "$prefix${safe(m.title)}_$year$suffix.xlsx")
        val logoBytes = try { ctx.resources.openRawResource(R.drawable.logo_sda).use { it.readBytes() } } catch (e: Exception) { ByteArray(0) }
        ZipOutputStream(FileOutputStream(f)).use { z ->
            fun put(n: String, s: String) { z.putNextEntry(ZipEntry(n)); z.write(s.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            val h = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""
            put("[Content_Types].xml", h + """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Default Extension="png" ContentType="image/png"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/><Override PartName="/xl/drawings/drawing1.xml" ContentType="application/vnd.openxmlformats-officedocument.drawing+xml"/></Types>""")
            put("_rels/.rels", h + """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            put("xl/workbook.xml", h + """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="$sheetName" sheetId="1" r:id="rId1"/></sheets></workbook>""")
            put("xl/_rels/workbook.xml.rels", h + """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
            put("xl/styles.xml", h + """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="4"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font><font><b/><sz val="14"/><color rgb="FF0F2C59"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts><fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF0F2C59"/><bgColor indexed="64"/></patternFill></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="4"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/><xf numFmtId="0" fontId="2" fillId="0" borderId="0" xfId="0" applyFont="1"/><xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1"/></cellXfs></styleSheet>""")
            put("xl/worksheets/sheet1.xml", sb.toString())
            put("xl/worksheets/_rels/sheet1.xml.rels", h + """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/drawing" Target="../drawings/drawing1.xml"/></Relationships>""")
            put("xl/drawings/drawing1.xml", h + """<xdr:wsDr xmlns:xdr="http://schemas.openxmlformats.org/drawingml/2006/spreadsheetDrawing" xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main"><xdr:oneCellAnchor><xdr:from><xdr:col>0</xdr:col><xdr:colOff>95250</xdr:colOff><xdr:row>0</xdr:row><xdr:rowOff>47625</xdr:rowOff></xdr:from><xdr:ext cx="685800" cy="613200"/><xdr:pic><xdr:nvPicPr><xdr:cNvPr id="2" name="Logo"/><xdr:cNvPicPr><a:picLocks noChangeAspect="1"/></xdr:cNvPicPr></xdr:nvPicPr><xdr:blipFill><a:blip xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships" r:embed="rId1"/><a:stretch><a:fillRect/></a:stretch></xdr:blipFill><xdr:spPr><a:xfrm><a:off x="0" y="0"/><a:ext cx="685800" cy="613200"/></a:xfrm><a:prstGeom prst="rect"><a:avLst/></a:prstGeom></xdr:spPr></xdr:pic><xdr:clientData/></xdr:oneCellAnchor></xdr:wsDr>""")
            put("xl/drawings/_rels/drawing1.xml.rels", h + """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="../media/image1.png"/></Relationships>""")
            z.putNextEntry(ZipEntry("xl/media/image1.png")); z.write(logoBytes); z.closeEntry()
        }
        return f
    }

    // ---------- Import Excel (.xlsx) ----------
    private fun norm(s: String): String =
        Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFD).replace(Regex("[^a-z0-9]"), "")

    private fun colIndex(ref: String?): Int {
        if (ref == null) return -1
        var n = 0
        for (ch in ref) {
            if (ch in 'A'..'Z') n = n * 26 + (ch - 'A' + 1) else break
        }
        return n - 1
    }

    private fun parseShared(b: ByteArray): List<String> {
        val xp = Xml.newPullParser()
        xp.setInput(ByteArrayInputStream(b), "UTF-8")
        val out = ArrayList<String>()
        var sb: StringBuilder? = null
        var inT = false
        var ev = xp.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                if (xp.name == "si") sb = StringBuilder()
                if (xp.name == "t") inT = true
            } else if (ev == XmlPullParser.TEXT) {
                if (inT) sb?.append(xp.text)
            } else if (ev == XmlPullParser.END_TAG) {
                if (xp.name == "t") inT = false
                if (xp.name == "si") { out.add(sb?.toString() ?: ""); sb = null }
            }
            ev = xp.next()
        }
        return out
    }

    private fun parseSheet(b: ByteArray, shared: List<String>): List<Map<Int, String>> {
        val xp = Xml.newPullParser()
        xp.setInput(ByteArrayInputStream(b), "UTF-8")
        val rows = ArrayList<Map<Int, String>>()
        var cur = HashMap<Int, String>()
        var col = 0
        var type: String? = null
        var buf = StringBuilder()
        var capture = false
        var ev = xp.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            if (ev == XmlPullParser.START_TAG) {
                when (xp.name) {
                    "row" -> { cur = HashMap(); col = 0 }
                    "c" -> {
                        val ci = colIndex(xp.getAttributeValue(null, "r"))
                        if (ci >= 0) col = ci
                        type = xp.getAttributeValue(null, "t")
                        buf = StringBuilder()
                    }
                    "v", "t" -> capture = true
                }
            } else if (ev == XmlPullParser.TEXT) {
                if (capture) buf.append(xp.text)
            } else if (ev == XmlPullParser.END_TAG) {
                when (xp.name) {
                    "v", "t" -> capture = false
                    "c" -> {
                        val raw = buf.toString()
                        val v = if (type == "s") shared.getOrElse(raw.trim().toIntOrNull() ?: -1) { "" } else raw
                        if (v.isNotBlank()) cur[col] = v
                        col++
                    }
                    "row" -> rows.add(cur)
                }
            }
            ev = xp.next()
        }
        return rows
    }

    private fun serialToDate(v: String): String? {
        val d = v.trim().replace(',', '.').toDoubleOrNull() ?: return null
        if (d < 1 || d > 80000) return null
        val ms = (d.toLong() - 25569L) * 86400000L
        val f = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE)
        f.timeZone = TimeZone.getTimeZone("UTC")
        return f.format(Date(ms))
    }

    fun importXlsx(ctx: Context, uri: Uri, m: Mod): List<Map<String, String>> {
        val parts = HashMap<String, ByteArray>()
        val ins = ctx.contentResolver.openInputStream(uri) ?: throw IllegalStateException("Fichier illisible")
        ZipInputStream(ins).use { z ->
            var e = z.nextEntry
            while (e != null) {
                if (e.name == "xl/sharedStrings.xml" || (e.name.startsWith("xl/worksheets/sheet") && e.name.endsWith(".xml"))) {
                    parts[e.name] = z.readBytes()
                }
                e = z.nextEntry
            }
        }
        val sheetName = parts.keys.filter { it.startsWith("xl/worksheets/") }.sorted().firstOrNull()
            ?: throw IllegalStateException("Format non supporté : utilisez un fichier .xlsx")
        val shared = parts["xl/sharedStrings.xml"]?.let { parseShared(it) } ?: emptyList()
        val rows = parseSheet(parts.getValue(sheetName), shared)
        val fields = m.fields.filter { it.type != FT.CALC && it.type != FT.PHOTO }
        val byNorm = HashMap<String, Fld>()
        fields.forEach { byNorm.putIfAbsent(norm(fullLabel(it)), it) }
        fields.forEach { byNorm.putIfAbsent(norm(it.label), it) }
        var headerIdx = -1
        var best = 0
        for (i in 0 until Math.min(rows.size, 20)) {
            val hits = rows[i].values.count { byNorm.containsKey(norm(it)) }
            if (hits > best) { best = hits; headerIdx = i }
        }
        val need = if (fields.size <= 2) 1 else 2
        if (headerIdx < 0 || best < need) return emptyList()
        val map = HashMap<Int, Fld>()
        rows[headerIdx].forEach { (ci, label) -> byNorm[norm(label)]?.let { map[ci] = it } }
        val out = ArrayList<Map<String, String>>()
        for (i in headerIdx + 1 until rows.size) {
            val d = HashMap<String, String>()
            map.forEach { (ci, f) ->
                var v = rows[i][ci]?.trim().orEmpty()
                if (v.isNotEmpty()) {
                    if (f.type == FT.DATE) v = serialToDate(v) ?: v
                    if (f.type == FT.NUMBER) { v = v.replace(',', '.'); if (v.endsWith(".0")) v = v.dropLast(2) }
                    d[f.key] = v
                }
            }
            if (d.isNotEmpty()) out.add(d)
        }
        return out
    }

    // ---------- Sauvegarde JSON ----------
    fun backup(ctx: Context, all: List<Rec>): File {
        val arr = JSONArray()
        all.forEach { r ->
            arr.put(JSONObject().put("id", r.id).put("module", r.module).put("year", r.year).put("data", JSONObject(r.data)))
        }
        val root = JSONObject().put("app", "e-asa Tsara").put("version", 1).put("records", arr)
        val f = File(dir(ctx), "e-asa-Tsara-sauvegarde-${todayStr().replace('/', '-')}.json")
        f.writeText(root.toString())
        return f
    }

    fun parseBackup(text: String): List<Rec> {
        val root = JSONObject(text)
        val arr = root.getJSONArray("records")
        val out = ArrayList<Rec>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            val d = o.getJSONObject("data")
            val map = HashMap<String, String>()
            val it = d.keys()
            while (it.hasNext()) { val k = it.next(); map[k] = d.optString(k, "") }
            out.add(Rec(o.getString("id"), o.getString("module"), o.getInt("year"), map, 0L))
        }
        return out
    }

    // ---------- Photos ----------
    fun encodePhoto(ctx: Context, uri: Uri): String? {
        try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            var s = 1
            while (opts.outWidth / s > 1600 || opts.outHeight / s > 1600) s *= 2
            val o2 = BitmapFactory.Options().apply { inSampleSize = s }
            val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) } ?: return null
            val sc = 800f / Math.max(bmp.width, bmp.height)
            val b2 = if (sc < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * sc).toInt(), (bmp.height * sc).toInt(), true) else bmp
            val bo = ByteArrayOutputStream()
            b2.compress(Bitmap.CompressFormat.JPEG, 70, bo)
            return Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP)
        } catch (e: Exception) {
            return null
        }
    }
}
