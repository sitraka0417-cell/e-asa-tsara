package com.easatsara.app

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/** PDF « Komandy Sekoly Sabata » (mitovy amin'ny app Impriad). */
object KomPdf {
    enum class Mode(val label: String) { GENERAL("Ankapobeny"), DETAIL("Antsipirihany") }
    class Result(val file: File, val savedToDownloads: Boolean)
    private class Block(val h: Float, val draw: (Canvas, Float) -> Unit)

    private const val PW = 595f
    private const val PH = 842f
    private const val M = 40f
    private const val TOP = 44f
    private const val BOTTOM = 796f
    private const val X_NAME = 70f
    private const val R_PRICE = 395f
    private const val R_QTY = 455f
    private const val R_TOTAL = 555f

    private val BURG = 0xFF8E2447.toInt()
    private val BURG_LIGHT = 0xFFF4E6EA.toInt()
    private val INK = 0xFF1E1B1C.toInt()
    private val GREY = 0xFF6F6A6C.toInt()
    private val ZEBRA = 0xFFF8F5F6.toInt()
    private val WHITE = 0xFFFFFFFF.toInt()

    private fun tp(size: Float, color: Int = INK, bold: Boolean = false, right: Boolean = false) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            textAlign = if (right) Paint.Align.RIGHT else Paint.Align.LEFT
        }

    private fun fill(c: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = c }

    private val body = tp(10f)
    private val bodyR = tp(10f, right = true)
    private val bold = tp(10f, bold = true)
    private val boldR = tp(10f, bold = true, right = true)
    private val hdr = tp(9.5f, WHITE, bold = true)
    private val hdrR = tp(9.5f, WHITE, bold = true, right = true)
    private val grey = tp(9f, GREY)
    private val greyR = tp(9f, GREY, right = true)
    private val fBurg = fill(BURG)
    private val fLight = fill(BURG_LIGHT)
    private val fZebra = fill(ZEBRA)
    private val rule = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BURG; strokeWidth = 1.6f }
    private val thin = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD9D2D5.toInt(); strokeWidth = 0.8f }

    private fun wrap(t: String, p: TextPaint, maxW: Float): List<String> {
        val out = mutableListOf<String>()
        var cur = ""
        for (w in t.split(" ")) {
            val trial = if (cur.isEmpty()) w else "$cur $w"
            if (cur.isEmpty() || p.measureText(trial) <= maxW) cur = trial else { out += cur; cur = w }
        }
        if (cur.isNotEmpty()) out += cur
        return if (out.isEmpty()) listOf("") else out
    }

    private fun merge(a: Block, b: Block) = Block(a.h + b.h) { c, y -> a.draw(c, y); b.draw(c, y + a.h) }
    private fun spacer(h: Float) = Block(h) { _, _ -> }

    private fun titleBlock(trim: Int, taona: Int) = Block(92f) { c, y ->
        c.drawText("KOMANDY SEKOLY SABATA", M, y + 22f, tp(22f, BURG, bold = true))
        c.drawText("Telovolana ${trimLabel(trim)}", M, y + 46f, tp(15f, INK, bold = true))
        c.drawText("Taona $taona", M, y + 66f, tp(13f, INK))
        c.drawLine(M, y + 78f, PW - M, y + 78f, rule)
    }

    private fun infoBlock(name: String, phone: String, scope: String, mode: Mode) = Block(86f) { c, y ->
        c.drawRoundRect(RectF(M, y, PW - M, y + 80f), 8f, 8f, fLight)
        val rows = listOf("Mpandray ny komandy" to name, "Finday" to phone, "Fiangonana" to scope, "Karazana" to mode.label, "Daty namoronana" to todayStr())
        rows.forEachIndexed { i, (k, v) ->
            c.drawText(k, M + 12f, y + 17f + i * 14f, grey)
            c.drawText(v, M + 140f, y + 17f + i * 14f, bold)
        }
    }

    private fun headerRow(general: Boolean) = Block(22f) { c, y ->
        c.drawRect(M, y, PW - M, y + 22f, fBurg)
        if (general) c.drawText("N°", M + 6f, y + 15f, hdr)
        c.drawText("Entana", if (general) X_NAME else M + 12f, y + 15f, hdr)
        c.drawText("Vidin'ny iray", R_PRICE, y + 15f, hdrR)
        c.drawText("Isany", R_QTY, y + 15f, hdrR)
        c.drawText("Totaliny (Ar)", R_TOTAL - 6f, y + 15f, hdrR)
    }

    private fun groupRow(label: String, sub: Long) = Block(21f) { c, y ->
        c.drawRect(M, y, PW - M, y + 21f, fLight)
        c.drawText(label.uppercase(), M + 6f, y + 14.5f, tp(9.5f, BURG, bold = true))
        c.drawText(sub.fmtL(), R_TOTAL - 6f, y + 14.5f, tp(9.5f, BURG, bold = true, right = true))
    }

    private fun itemRow(n: Int?, name: String, price: Long, qty: Int, total: Long, shade: Boolean, nameX: Float): Block {
        val lines = wrap(name, body, R_PRICE - 82f - nameX)
        val h = 9f + lines.size * 12.5f
        return Block(h) { c, y ->
            if (shade) c.drawRect(M, y, PW - M, y + h, fZebra)
            if (n != null) c.drawText(n.toString(), M + 6f, y + 13.5f, body)
            lines.forEachIndexed { i, s -> c.drawText(s, nameX, y + 13.5f + i * 12.5f, body) }
            c.drawText(price.fmtL(), R_PRICE, y + 13.5f, bodyR)
            c.drawText(qty.toString(), R_QTY, y + 13.5f, bodyR)
            c.drawText(total.fmtL(), R_TOTAL - 6f, y + 13.5f, bodyR)
        }
    }

    private fun churchRow(name: String, total: Long) = Block(25f) { c, y ->
        c.drawRect(M, y, PW - M, y + 25f, fBurg)
        c.drawText("FIANGONANA: " + name.uppercase(), M + 8f, y + 17f, tp(10.5f, WHITE, bold = true))
        c.drawText("Totaliny: " + total.ar(), PW - M - 8f, y + 17f, tp(10.5f, WHITE, bold = true, right = true))
    }

    private fun personRow(k: Komandy) = Block(21f) { c, y ->
        c.drawRect(M, y, PW - M, y + 21f, fLight)
        val who = if (k.telefona.isBlank()) k.mpanjifa else k.mpanjifa + "  ·  " + k.telefona
        c.drawText(who, M + 8f, y + 14.5f, tp(10f, BURG, bold = true))
        c.drawText(k.daty, PW - M - 8f, y + 14.5f, greyR)
    }

    private fun personTotal(total: Long) = Block(22f) { c, y ->
        c.drawLine(R_PRICE - 120f, y + 2f, PW - M, y + 2f, thin)
        c.drawText("Totaliny: " + total.ar(), PW - M - 6f, y + 16f, boldR)
    }

    private fun grandTotal(total: Long, qty: Int) = Block(44f) { c, y ->
        c.drawRoundRect(RectF(M, y + 8f, PW - M, y + 44f), 8f, 8f, fBurg)
        c.drawText("TOTALIBENY", M + 14f, y + 31f, tp(12f, WHITE, bold = true))
        c.drawText("Isany: $qty", M + 150f, y + 31f, tp(10f, 0xFFF4E6EA.toInt()))
        c.drawText(total.ar(), PW - M - 14f, y + 32f, tp(15f, WHITE, bold = true, right = true))
    }

    fun export(
        ctx: Context, taona: Int, trim: Int, mode: Mode, mpName: String, mpPhone: String, scope: String,
        fis: List<Fiangonana>, ks: List<Komandy>
    ): Result {
        val blocks = mutableListOf<Block>()
        var pending: Block? = null
        fun add(b: Block) {
            val p = pending
            if (p != null) { blocks += merge(p, b); pending = null } else blocks += b
        }
        blocks += titleBlock(trim, taona)
        blocks += spacer(8f)
        blocks += infoBlock(mpName, mpPhone, scope, mode)
        blocks += spacer(14f)
        var grand = 0L
        var grandQty = 0
        if (ks.isEmpty()) {
            blocks += Block(24f) { c, y -> c.drawText("Tsy misy kômandy.", M, y + 16f, grey) }
        } else if (mode == Mode.GENERAL) {
            val rows = aggregate(ks)
            pending = headerRow(true)
            var n = 0
            for ((cat, items) in rows.groupBy { it.sokajy }) {
                val head = groupRow(cat.ifBlank { "Hafa" }, items.sumOf { it.total })
                items.forEachIndexed { i, r ->
                    n++
                    val row = itemRow(n, r.name, r.price, r.qty, r.total, i % 2 == 1, X_NAME)
                    add(if (i == 0) merge(head, row) else row)
                }
            }
            grand = rows.sumOf { it.total }
            grandQty = rows.sumOf { it.qty }
        } else {
            for (f in fis.sortedBy { it.anarana.lowercase() }) {
                val kf = ks.filter { it.fiangonanaId == f.id }.sortedBy { it.mpanjifa.lowercase() }
                if (kf.isEmpty()) continue
                val ft = kf.sumOf { it.totaly }
                grand += ft
                blocks += spacer(6f)
                pending = merge(churchRow(f.anarana, ft), headerRow(false))
                for (k in kf) {
                    val head = personRow(k)
                    val lines: List<Line> = k.lines.sortedWith(compareBy({ catIndex(it.sokajy) }, { prodIndex(it.articleId) }, { it.anarana }))
                    grandQty += lines.sumOf { it.isany }
                    if (lines.isEmpty()) add(head)
                    lines.forEachIndexed { i, l ->
                        val row = itemRow(null, l.anarana, l.vidiny, l.isany, l.sousTotal, i % 2 == 1, M + 12f)
                        add(if (i == 0) merge(head, row) else row)
                    }
                    add(personTotal(k.totaly))
                }
            }
        }
        blocks += spacer(10f)
        blocks += grandTotal(grand, grandQty)

        val pages = mutableListOf<MutableList<Pair<Block, Float>>>()
        var cur = mutableListOf<Pair<Block, Float>>()
        var y = TOP
        for (b in blocks) {
            if (y + b.h > BOTTOM && cur.isNotEmpty()) {
                pages += cur
                cur = mutableListOf()
                y = TOP
            }
            cur.add(b to y)
            y += b.h
        }
        if (cur.isNotEmpty()) pages += cur

        val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "Komandy_SS_T${trim}_${taona}_${mode.label}.pdf")
        val doc = PdfDocument()
        val footerL = "Komandy sekoly sabata  ·  Telovolana ${trimLabel(trim)} $taona"
        pages.forEachIndexed { i, items ->
            val page = doc.startPage(PdfDocument.PageInfo.Builder(PW.toInt(), PH.toInt(), i + 1).create())
            val c = page.canvas
            items.forEach { (b, by) -> b.draw(c, by) }
            c.drawLine(M, 808f, PW - M, 808f, thin)
            c.drawText(footerL, M, 823f, grey)
            c.drawText("Pejy ${i + 1} / ${pages.size}", PW - M, 823f, greyR)
            doc.finishPage(page)
        }
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return Result(file, saveToDownloads(ctx, file))
    }

    fun saveToDownloads(ctx: Context, file: File): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        return try {
            val v = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, file.name)
                put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            }
            val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: return false
            ctx.contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            true
        } catch (e: Exception) {
            false
        }
    }

    fun open(ctx: Context, file: File): Boolean = try {
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", file)
        val i = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(i)
        true
    } catch (e: Exception) {
        false
    }
}

/** Facture et formulaire d'absence. */
object Forms {
    class FLine(val n: String, val date: String, val name: String, val desc: String, val unit: Long, val qty: Int, val total: Long, val paid: Long)

    private val GREEN = 0xFF3B5E2B.toInt()
    private val HEAD_FILL = 0xFFD9DEE8.toInt()
    private val RED = 0xFFC00000.toInt()

    private fun tp(size: Float, color: Int = 0xFF111111.toInt(), bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size; this.color = color; textAlign = align
            typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        }

    private fun stroke(w: Float, c: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = w; color = c }
    private fun fill(c: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = c }

    private fun out(ctx: Context, name: String) = File(File(ctx.cacheDir, "exports").apply { mkdirs() }, name)

    private fun logo(ctx: Context): Bitmap? = try { BitmapFactory.decodeResource(ctx.resources, R.drawable.logo_sda) } catch (e: Exception) { null }

    /** Répartit « Payer » sur les lignes dans l'ordre (une avance globale). */
    fun allocate(totals: List<Long>, paid: Long): List<Long> {
        var left = paid
        return totals.map { t -> val x = maxOf(0L, minOf(left, t)); left -= x; x }
    }

    fun facture(ctx: Context, p: Profile, email: String, client: String, dateLabel: String, lines: List<FLine>, fileName: String): File {
        val pw = 842
        val ph = 595
        val mg = 28f
        val doc = PdfDocument()
        val cw = floatArrayOf(30f, 66f, 128f, 190f, 70f, 62f, 82f, 82f, 76f)
        val sum = cw.sum()
        val x0 = mg
        val heads = listOf("N°", "Date", "Nom et prénoms", "Description", "Montant", "Nombre de pièce", "Total", "Payer", "Reste à payer")
        val rowH = 17f
        val footerH = 130f
        val limit = ph - 26f

        var pageNo = 0
        var page: PdfDocument.Page? = null
        lateinit var c: Canvas
        var y = 0f

        fun header() {
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, pageNo).create())
            c = page!!.canvas
            c.drawRect(x0, mg, x0 + sum, mg + 84f, stroke(2.5f, 0xFF000000.toInt()))
            logo(ctx)?.let { c.drawBitmap(it, null, RectF(x0 + 8f, mg + 8f, x0 + 50f, mg + 45f), Paint(Paint.FILTER_BITMAP_FLAG)) }
            c.drawText(p.name.ifBlank { "Pasteur" }, x0 + 58f, mg + 26f, tp(15f, GREEN, true))
            c.drawText("Distrika ${p.district}", x0 + 58f, mg + 44f, tp(9f, GREEN, true))
            c.drawText(p.phone, x0 + 58f, mg + 58f, tp(9f, GREEN, true))
            c.drawText(email, x0 + 58f, mg + 72f, tp(9f, 0xFF1155CC.toInt()))
            c.drawText("Facture", x0 + sum - 10f, mg + 26f, tp(9f, GREEN, true, Paint.Align.RIGHT))
            c.drawText(client, x0 + sum - 10f, mg + 44f, tp(12f, RED, true, Paint.Align.RIGHT))
            c.drawText("Date : $dateLabel", x0 + sum - 10f, mg + 62f, tp(9f, GREEN, true, Paint.Align.RIGHT))
            y = mg + 84f
            c.drawRect(x0, y, x0 + sum, y + 28f, fill(HEAD_FILL))
            var x = x0
            heads.forEachIndexed { i, h ->
                c.drawRect(x, y, x + cw[i], y + 28f, stroke(1f, GREEN))
                val hp = tp(8.5f, GREEN, true, Paint.Align.CENTER)
                if (h.length > 12 && h.contains(' ')) {
                    val a = h.substringBeforeLast(' ')
                    val b = h.substringAfterLast(' ')
                    c.drawText(a, x + cw[i] / 2f, y + 12f, hp)
                    c.drawText(b, x + cw[i] / 2f, y + 23f, hp)
                } else c.drawText(h, x + cw[i] / 2f, y + 17f, hp)
                x += cw[i]
            }
            y += 28f
        }

        fun cell(i: Int, text: String, yy: Float, right: Boolean = false, bold: Boolean = false) {
            var x = x0
            for (k in 0 until i) x += cw[k]
            val pt = tp(9f, 0xFF111111.toInt(), bold, if (right) Paint.Align.RIGHT else Paint.Align.LEFT)
            val tx = if (right) x + cw[i] - 6f else x + 5f
            var t = text
            while (t.length > 1 && pt.measureText(t) > cw[i] - 10f) t = t.dropLast(1)
            c.drawText(t, tx, yy + 12f, pt)
        }

        header()
        lines.forEachIndexed { idx, l ->
            val isLast = idx == lines.lastIndex
            if (y + rowH > limit - (if (isLast) footerH else 0f)) {
                c.drawLine(x0, y, x0 + sum, y, stroke(1.5f, GREEN))
                doc.finishPage(page!!)
                header()
            }
            var x = x0
            for (k in cw.indices) { c.drawLine(x, y, x, y + rowH, stroke(1f, GREEN)); x += cw[k] }
            c.drawLine(x0 + sum, y, x0 + sum, y + rowH, stroke(1f, GREEN))
            cell(0, l.n, y)
            cell(1, l.date, y)
            cell(2, l.name, y)
            cell(3, l.desc, y)
            cell(4, l.unit.fmtL(), y, true)
            cell(5, l.qty.toString(), y, true)
            cell(6, l.total.fmtL(), y, true)
            cell(7, if (l.paid > 0) l.paid.fmtL() else "", y, true)
            val rest = l.total - l.paid
            cell(8, if (rest > 0) rest.fmtL() else "", y, true)
            y += rowH
        }
        c.drawLine(x0, y, x0 + sum, y, stroke(1.5f, GREEN))

        val total = lines.sumOf { it.total }
        val paid = lines.sumOf { it.paid }
        val rest = total - paid
        // Valeur total
        c.drawRect(x0, y, x0 + sum, y + 20f, fill(HEAD_FILL))
        c.drawRect(x0, y, x0 + sum, y + 20f, stroke(1.5f, GREEN))
        c.drawText("Valeur total:", x0 + 10f, y + 14f, tp(10f, GREEN, true))
        var xx = x0
        for (k in 0 until 5) xx += cw[k]
        c.drawText(lines.sumOf { it.qty }.toString(), xx + cw[5] - 6f, y + 14f, tp(9.5f, GREEN, true, Paint.Align.RIGHT))
        xx += cw[5]
        c.drawText(total.fmtL(), xx + cw[6] - 6f, y + 14f, tp(9.5f, GREEN, true, Paint.Align.RIGHT)); xx += cw[6]
        c.drawText(paid.fmtL(), xx + cw[7] - 6f, y + 14f, tp(9.5f, GREEN, true, Paint.Align.RIGHT)); xx += cw[7]
        c.drawText(rest.fmtL(), xx + cw[8] - 6f, y + 14f, tp(9.5f, GREEN, true, Paint.Align.RIGHT))
        y += 20f
        c.drawRect(x0, y, x0 + sum, y + 20f, stroke(1.5f, GREEN))
        c.drawText("Valeur en lettre", x0 + 10f, y + 14f, tp(10f, GREEN, true))
        c.drawText(enLettres(total), x0 + 160f, y + 14f, tp(10f, GREEN, true))
        y += 20f
        // Types de payment
        c.drawRect(x0, y, x0 + sum, y + 88f, stroke(1.5f, GREEN))
        val bx = x0 + 16f
        c.drawRect(bx, y + 8f, bx + 190f, y + 74f, stroke(1f, GREEN))
        c.drawText("Types de payment", bx + 95f, y + 20f, tp(9.5f, 0xFF000000.toInt(), true, Paint.Align.CENTER))
        c.drawText("Coût Total", bx + 6f, y + 34f, tp(9f))
        c.drawText(total.fmtL(), bx + 184f, y + 34f, tp(9f, align = Paint.Align.RIGHT))
        c.drawText("Avance perçu", bx + 6f, y + 47f, tp(9f))
        c.drawText(paid.fmtL(), bx + 184f, y + 47f, tp(9f, align = Paint.Align.RIGHT))
        c.drawText("A payer", bx + 6f, y + 60f, tp(9f))
        c.drawText(rest.fmtL(), bx + 184f, y + 60f, tp(9f, align = Paint.Align.RIGHT))
        c.drawText(p.name, x0 + sum - 14f, y + 22f, tp(10f, GREEN, true, Paint.Align.RIGHT))
        y += 88f
        c.drawRect(x0, y, x0 + sum, y + 18f, fill(HEAD_FILL))
        c.drawRect(x0, y, x0 + sum, y + 18f, stroke(1.5f, GREEN))
        c.drawText("Misaotra betsaka! Hitahy anao anie Andriamanitra.", x0 + sum / 2f, y + 13f, tp(9f, 0xFF000000.toInt(), true, Paint.Align.CENTER))
        doc.finishPage(page!!)
        val f = out(ctx, fileName)
        FileOutputStream(f).use { doc.writeTo(it) }
        doc.close()
        return f
    }

    /** Demande d'autorisation d'absence (congé / permission / autorisation d'absence). */
    fun absence(ctx: Context, p: Profile, d: Map<String, String>): File {
        val pw = 595
        val ph = 842
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, 1).create())
        val c = page.canvas
        val blue = 0xFF5B8DB8.toInt()
        val ink = 0xFF222222.toInt()
        logo(ctx)?.let { c.drawBitmap(it, null, RectF(50f, 42f, 112f, 100f), Paint(Paint.FILTER_BITMAP_FLAG)) }
        c.drawText("Eglise Adventiste", 122f, 64f, tp(20f, blue))
        c.drawText("du Septième Jour", 122f, 85f, tp(20f, blue))
        c.drawText(p.federation.uppercase(), 122f, 99f, tp(8f, blue))
        var ay = 52f
        p.fedAddress.split("\n").forEach { c.drawText(it, 392f, ay, tp(7.5f, blue)); ay += 10f }
        c.drawLine(386f, 40f, 386f, 40f + 12f + 10f * p.fedAddress.split("\n").size, stroke(0.8f, blue))
        val dateTxt = longDate(d["date_demande"].orEmpty().ifBlank { todayStr() }).substringAfter(' ')
        val city = d["fait_a"].orEmpty().ifBlank { p.city }
        c.drawText("$city, le $dateTxt", 56f, 150f, tp(11f, ink))
        c.drawText("Objet :", 56f, 182f, tp(11f, ink))
        c.drawLine(56f, 184f, 92f, 184f, stroke(0.8f, ink))
        c.drawText("DEMANDE D'AUTORISATION D'ABSENCE", 102f, 182f, tp(11.5f, ink, true))
        val type = d["evenement"].orEmpty()
        val opts = listOf("Congé" to 80f, "Permission" to 210f, "Autorisation d'absence" to 345f)
        opts.forEach { (label, x) ->
            c.drawRect(x, 202f, x + 10f, 212f, stroke(1f, ink))
            if (normKey(type) == normKey(label)) {
                c.drawLine(x + 1.5f, 207f, x + 4.5f, 210.5f, stroke(1.6f, ink))
                c.drawLine(x + 4.5f, 210.5f, x + 9f, 203f, stroke(1.6f, ink))
            }
            c.drawText(label, x + 16f, 211f, tp(10.5f, ink))
        }
        val rows = listOf(
            "Nom et Prénoms" to d["nom"].orEmpty(),
            "Fonction" to d["fonction"].orEmpty(),
            "Nombre de jours demandés" to (d["jours"].orEmpty()),
            "Date" to "du  ${d["date_debut"].orEmpty()}        au  ${d["date_fin"].orEmpty()}",
            "Lieu" to d["lieu"].orEmpty(),
            "Motif" to d["motif"].orEmpty()
        )
        var y = 250f
        val lp = tp(10.5f, ink)
        val vp = tp(10.5f, ink, true)
        rows.forEach { (l, v) ->
            c.drawText(l, 56f, y, lp)
            c.drawText(":", 210f, y, lp)
            if (l == "Motif") {
                val words = v.split(" ")
                var line = ""
                var yy = y
                for (w in words) {
                    val t = if (line.isEmpty()) w else "$line $w"
                    if (vp.measureText(t) > pw - 56f - 222f) { c.drawText(line, 222f, yy, vp); yy += 15f; line = w } else line = t
                }
                if (line.isNotEmpty()) c.drawText(line, 222f, yy, vp)
                y = yy + 30f
            } else {
                c.drawText(v, 222f, y, vp)
                y += 26f
            }
        }
        y += 24f
        c.drawText("Visa de l'Administrateur", 56f, y, lp)
        c.drawText("L'intéressé(e)", 380f, y, lp)
        c.drawText(d["nom"].orEmpty(), 380f, y + 56f, vp)
        doc.finishPage(page)
        val f = out(ctx, "Absence_${slug(d["nom"].orEmpty().ifBlank { "demande" })}.pdf")
        FileOutputStream(f).use { doc.writeTo(it) }
        doc.close()
        return f
    }
}
