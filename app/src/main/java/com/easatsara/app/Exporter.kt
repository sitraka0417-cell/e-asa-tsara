package com.easatsara.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Base64
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object Exporter {
    private const val NAVY = 0xFF0F2C59.toInt()
    private const val GOLD = 0xFFE0A526.toInt()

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

    // ---------- PDF ----------
    private class Pdf(val title: String, val sub: String, val landscape: Boolean, val banner: Boolean = true) {
        val doc = PdfDocument()
        val pw = if (landscape) 842 else 595
        val ph = if (landscape) 595 else 842
        val mg = 36f
        private var page: PdfDocument.Page? = null
        lateinit var c: Canvas
        var y = 0f
        var n = 0

        fun paint(color: Int, size: Float, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; textSize = size; typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

        fun newPage() {
            close()
            n++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, n).create())
            c = page!!.canvas
            if (banner) {
                c.drawRect(0f, 0f, pw.toFloat(), 58f, Paint().apply { color = NAVY })
                c.drawText(title.take(70), mg, 28f, paint(Color.WHITE, 17f, true))
                c.drawText(sub.take(110), mg, 47f, paint(GOLD, 10f))
                y = 78f
            } else y = 56f
        }

        fun close() {
            page?.let {
                if (banner) c.drawText("e-asa Tsara · page $n", pw / 2f - 40f, ph - 18f, paint(0xFF888888.toInt(), 8f))
                doc.finishPage(it)
            }
            page = null
        }

        fun need(h: Float) { if (page == null || y + h > ph - 40) newPage() }

        fun layout(t: String, p: TextPaint, w: Int): StaticLayout =
            StaticLayout.Builder.obtain(t, 0, t.length, p, Math.max(w, 10)).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()

        fun text(t: String, p: TextPaint, x: Float, w: Int, gap: Float = 4f) {
            val l = layout(t, p, w)
            need(l.height + gap)
            c.save(); c.translate(x, y); l.draw(c); c.restore()
            y += l.height + gap
        }

        fun table(headers: List<String>, rows: List<List<String>>) {
            val total = pw - 2 * mg
            val w = total / headers.size
            val hp = paint(Color.WHITE, 9f, true)
            val bp = paint(0xFF222222.toInt(), 9f)
            fun drawRow(cells: List<String>, p: TextPaint, bg: Int?, header: Boolean) {
                val ls = cells.map { layout(it, p, (w - 8).toInt()) }
                val h = (ls.maxOfOrNull { it.height } ?: 12) + 10f
                if (page == null || y + h > ph - 40) {
                    newPage()
                    if (!header) drawRow(headers, hp, NAVY, true)
                }
                if (bg != null) c.drawRect(mg, y, mg + total, y + h, Paint().apply { color = bg })
                ls.forEachIndexed { i, l ->
                    c.save(); c.translate(mg + i * w + 4f, y + 5f); l.draw(c); c.restore()
                }
                y += h
            }
            drawRow(headers, hp, NAVY, true)
            rows.forEachIndexed { i, r -> drawRow(r, bp, if (i % 2 == 0) 0xFFF1F4FA.toInt() else null, false) }
            y += 10f
        }

        fun card(titleText: String, pairs: List<Pair<String, String>>) {
            val total = pw - 2 * mg
            need(70f)
            c.drawRect(mg, y, mg + total, y + 22f, Paint().apply { color = 0xFFDCE6F7.toInt() })
            c.drawText(titleText.take(80), mg + 8f, y + 15f, paint(NAVY, 11f, true))
            y += 28f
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

    fun pdf(ctx: Context, m: Mod, recs: List<Rec>, year: Int, p: Profile, asCards: Boolean = false): File {
        val cs = cols(m)
        val wide = asCards || cs.size > 7
        val sub = buildString {
            append("e-asa Tsara · Année $year")
            if (p.name.isNotBlank()) append(" · ${p.name}")
            if (p.district.isNotBlank()) append(" · ${p.district}")
        }
        val pdf = Pdf(m.title, sub, !wide)
        pdf.newPage()
        val body = pdf.paint(0xFF222222.toInt(), 10f)
        val bold = pdf.paint(NAVY, 11f, true)
        if (recs.isEmpty()) {
            pdf.text("Aucune donnée pour cette année.", body, pdf.mg, 400)
        } else if (wide) {
            recs.forEach { r ->
                pdf.card(titleOf(m, r.data), cs.mapNotNull { f ->
                    val v = display(m, f, r.data[f.key])
                    if (v.isBlank()) null else f.label to v
                })
            }
        } else {
            pdf.table(cs.map { it.label }, recs.map { r -> cs.map { f -> display(m, f, r.data[f.key]) } })
        }
        if (!asCards && recs.isNotEmpty()) {
            pdf.text("${recs.size} enregistrement(s)", bold, pdf.mg, 500)
            m.sumKeys.forEach { k ->
                val f = m.field(k) ?: return@forEach
                val s = fmtN(recs.sumOf { num(it.data[k]) }) + if (isMoney(m, k)) " Ar" else ""
                pdf.text("Total ${f.label} : $s", bold, pdf.mg, 500)
            }
        }
        return pdf.save(File(dir(ctx), "${safe(m.title)}_$year.pdf"))
    }

    fun letter(ctx: Context, m: Mod, r: Rec, p: Profile): File {
        val d = m.letter!!.invoke(r.data, p)
        val pdf = Pdf("", "", false, banner = false)
        pdf.newPage()
        val w = (pdf.pw - 2 * pdf.mg).toInt()
        val body = pdf.paint(Color.BLACK, 12f)
        val bold = pdf.paint(Color.BLACK, 12f, true)
        val head = listOf("Pasteur ${p.name}".trim(), p.district, p.phone).filter { it.isNotBlank() }
        head.forEach { pdf.text(it, if (it == head.first()) bold else body, pdf.mg, w, 2f) }
        pdf.y += 20f
        val place = (if (p.district.isNotBlank()) p.district + ", le " else "Le ") + todayStr()
        val dp = pdf.paint(Color.BLACK, 12f)
        pdf.c.drawText(place, pdf.pw - pdf.mg - dp.measureText(place), pdf.y, dp)
        pdf.y += 30f
        pdf.text("À l'attention de : ${d.recipient}", bold, pdf.mg, w, 14f)
        pdf.text("Objet : ${d.subject}", bold, pdf.mg, w, 20f)
        pdf.text("Madame, Monsieur,", body, pdf.mg, w, 12f)
        d.paragraphs.forEach { pdf.text(it, body, pdf.mg, w, 12f) }
        pdf.y += 6f
        pdf.text("Respectueusement,", body, pdf.mg, w, 40f)
        pdf.text(if (p.name.isNotBlank()) "Pasteur ${p.name}" else "Le Pasteur", bold, pdf.mg, w, 4f)
        return pdf.save(File(dir(ctx), "Lettre_${safe(m.title)}.pdf"))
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

    fun xlsx(ctx: Context, m: Mod, recs: List<Rec>, year: Int): File {
        val cs = cols(m)
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><cols>""")
        cs.indices.forEach { sb.append("""<col min="${it + 1}" max="${it + 1}" width="24" customWidth="1"/>""") }
        sb.append("</cols><sheetData><row r=\"1\">")
        cs.forEachIndexed { i, f -> sb.append("<c r=\"${colName(i)}1\" t=\"inlineStr\" s=\"1\"><is><t>${esc(f.label)}</t></is></c>") }
        sb.append("</row>")
        recs.forEachIndexed { ri, r ->
            val rn = ri + 2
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
        sb.append("</sheetData></worksheet>")
        val sheetName = esc(m.title.replace(Regex("[\\[\\]:*?/\\\\]"), " ").take(31))
        val f = File(dir(ctx), "${safe(m.title)}_$year.xlsx")
        ZipOutputStream(FileOutputStream(f)).use { z ->
            fun put(n: String, s: String) { z.putNextEntry(ZipEntry(n)); z.write(s.toByteArray(Charsets.UTF_8)); z.closeEntry() }
            val h = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>"""
            put("[Content_Types].xml", h + """<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/></Types>""")
            put("_rels/.rels", h + """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""")
            put("xl/workbook.xml", h + """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="$sheetName" sheetId="1" r:id="rId1"/></sheets></workbook>""")
            put("xl/_rels/workbook.xml.rels", h + """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
            put("xl/styles.xml", h + """<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/></font></fonts><fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF0F2C59"/><bgColor indexed="64"/></patternFill></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="2"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="0" xfId="0" applyFont="1" applyFill="1"/></cellXfs></styleSheet>""")
            put("xl/worksheets/sheet1.xml", sb.toString())
        }
        return f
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
