package com.easatsara.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.util.Calendar

object Reminders {
    const val CH = "agenda_rappels"

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CH) == null) {
                val ch = NotificationChannel(CH, "Rappels de l'agenda", NotificationManager.IMPORTANCE_HIGH)
                ch.description = "Sonnerie avant les activités de l'agenda"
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

    private fun pending(ctx: Context, id: String, title: String?, flags: Int): PendingIntent? {
        val i = Intent(ctx, ReminderReceiver::class.java)
        i.action = "rappel_$id"
        if (title != null) i.putExtra("text", title)
        i.putExtra("nid", id.hashCode())
        return PendingIntent.getBroadcast(ctx, id.hashCode(), i, flags or PendingIntent.FLAG_IMMUTABLE)
    }

    fun cancel(ctx: Context, id: String) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        pending(ctx, id, null, PendingIntent.FLAG_NO_CREATE)?.let { am.cancel(it); it.cancel() }
    }

    fun sync(ctx: Context, recs: List<Rec>) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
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
                val pi = pending(ctx, r.id, txt, PendingIntent.FLAG_UPDATE_CURRENT) ?: return@forEach
                try {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
                } catch (e: SecurityException) {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
                }
            }
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Reminders.ensureChannel(ctx)
        val text = intent.getStringExtra("text") ?: "Activité de l'agenda"
        val nid = intent.getIntExtra("nid", 1)
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(ctx, Reminders.CH)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("⏰ Agenda")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        try {
            (ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(nid, n)
        } catch (e: Exception) {
        }
    }
}
