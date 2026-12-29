package com.easatsara.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

object Reminders {
    const val CH = "agenda_alarme"
    private const val PREF = "easa_rappels"

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CH) == null) {
                val ch = NotificationChannel(CH, "Rappels de l'agenda (sonnerie)", NotificationManager.IMPORTANCE_HIGH)
                ch.description = "Sonnerie avant les activités de l'agenda"
                ch.enableVibration(true)
                ch.vibrationPattern = longArrayOf(0, 600, 300, 600, 300, 600)
                ch.lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                ch.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM), attrs)
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun offsetMinutes(label: String?): Long? = when (label) {
        "À l'heure" -> 0L
        "15 min avant" -> 15L
        "30 min avant" -> 30L
        "1 heure avant" -> 60L
        "2 heures avant" -> 120L
        "1 jour avant" -> 1440L
        else -> null
    }

    fun triggerAt(d: Map<String, String>): Long? {
        val off = offsetMinutes(d["rappel"]) ?: return null
        val day = parseDate(d["date"]) ?: return null
        val c = Calendar.getInstance().apply { timeInMillis = day }
        val parts = (d["heure"] ?: "").split(":")
        val h = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: 8
        val mi = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
        c.set(Calendar.HOUR_OF_DAY, h); c.set(Calendar.MINUTE, mi); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis - off * 60000L
    }

    private fun pending(ctx: Context, id: String, text: String?, flags: Int): PendingIntent? {
        val i = Intent(ctx, ReminderReceiver::class.java)
        i.action = "rappel_$id"
        if (text != null) i.putExtra("text", text)
        i.putExtra("nid", id.hashCode())
        return PendingIntent.getBroadcast(ctx, id.hashCode(), i, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    fun cancel(ctx: Context, id: String) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        pending(ctx, id, null, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it); it.cancel() }
        store(ctx) { it.remove(id) }
    }

    /** Programme une vraie « alarme » (setAlarmClock) : fiable même en mode économie d'énergie (Doze). */
    fun schedule(ctx: Context, id: String, t: Long, text: String) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pending(ctx, id, text, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        val show = PendingIntent.getActivity(
            ctx, 1, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        try {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(t, show), pi)
        } catch (e: Exception) {
            try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi) } catch (e2: Exception) { }
        }
    }

    private fun store(ctx: Context, change: (MutableMap<String, Pair<Long, String>>) -> Unit) {
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val map = LinkedHashMap<String, Pair<Long, String>>()
        try {
            val arr = JSONArray(sp.getString("list", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                map[o.getString("id")] = o.getLong("t") to o.getString("text")
            }
        } catch (e: Exception) { }
        change(map)
        val now = System.currentTimeMillis()
        val arr2 = JSONArray()
        map.forEach { (id, v) -> if (v.first > now) arr2.put(JSONObject().put("id", id).put("t", v.first).put("text", v.second)) }
        sp.edit().putString("list", arr2.toString()).apply()
    }

    fun sync(ctx: Context, recs: List<Rec>) {
        ensureChannel(ctx)
        val now = System.currentTimeMillis()
        recs.filter { it.module == "agenda" }.forEach { r ->
            val t = triggerAt(r.data)
            if (t == null || t <= now) {
                cancel(ctx, r.id)
            } else {
                val txt = buildString {
                    append(r.data["activite"].orEmpty().ifBlank { "Activité" })
                    val h = r.data["heure"].orEmpty()
                    if (h.isNotBlank()) append(" · ").append(h)
                    val e = r.data["endroit"].orEmpty()
                    if (e.isNotBlank()) append(" · ").append(e)
                }
                schedule(ctx, r.id, t, txt)
                store(ctx) { it[r.id] = t to txt }
            }
        }
    }

    /** Appelé après un redémarrage du téléphone. */
    fun rescheduleAll(ctx: Context) {
        ensureChannel(ctx)
        val sp = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        try {
            val arr = JSONArray(sp.getString("list", "[]"))
            val now = System.currentTimeMillis()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.getLong("t") > now) schedule(ctx, o.getString("id"), o.getLong("t"), o.getString("text"))
            }
        } catch (e: Exception) { }
    }

    fun testIn(ctx: Context, seconds: Int) {
        ensureChannel(ctx)
        schedule(ctx, "test_rappel", System.currentTimeMillis() + seconds * 1000L, "Test de la sonnerie e-asa Tsara ✓")
    }

    fun showNow(ctx: Context, text: String, nid: Int) {
        ensureChannel(ctx)
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val b = NotificationCompat.Builder(ctx, CH)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("⏰ Agenda")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(open)
        if (Build.VERSION.SDK_INT < 26) {
            b.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM))
            b.setVibrate(longArrayOf(0, 600, 300, 600, 300, 600))
        }
        try {
            (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(nid, b.build())
        } catch (e: Exception) { }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val text = intent.getStringExtra("text") ?: "Activité de l'agenda"
        Reminders.showNow(ctx, text, intent.getIntExtra("nid", 1))
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Reminders.rescheduleAll(ctx)
    }
}
