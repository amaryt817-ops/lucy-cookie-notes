package com.lucy.cookienotes

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Notifikasi waktu habis. Hanya satu alarm yang dipasang (timer terdekat); setiap kali jalan,
 * semua yang sudah jatuh tempo diberi notifikasi lalu alarm berikutnya dipasang.
 */
object Reminders {
    private const val CHANNEL = "timer"

    private class Entry(val key: String, val end: Long, val title: String)

    private fun entries(data: VaultData): List<Entry> {
        val out = mutableListOf<Entry>()
        data.accounts.filter { it.timerEnd > 0 }.forEach { out.add(Entry("a${it.id}:${it.timerEnd}", it.timerEnd, it.username)) }
        data.notes.filter { !it.trashed }.forEach { note ->
            note.lines.forEachIndexed { i, line ->
                if (line.timerEnd > 0) out.add(Entry("n${note.id}:${line.timerEnd}", line.timerEnd,
                    // Isi baris sengaja tidak ditampilkan di notifikasi karena bisa berisi cookie.
                    note.title.ifBlank { "Catatan" } + " (baris ${i + 1})"))
            }
        }
        return out
    }

    fun sync(context: Context, data: VaultData) {
        val prefs = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
        val done = prefs.getStringSet("done", emptySet()).orEmpty()
        val now = System.currentTimeMillis()
        val all = entries(data)
        // Dikelompokkan per akun/catatan + waktu berakhir, supaya baris yang bergeser tidak dinotifikasi dua kali.
        val due = all.filter { it.end <= now }.groupBy { it.key }
        due.filterKeys { it !in done }.forEach { (key, group) ->
            show(context, key.hashCode(), group.joinToString(", ") { it.title })
        }
        prefs.edit().putStringSet("done", due.keys.toSet()).apply()

        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(context, 0, Intent(context, TimerReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val next = all.filter { it.end > now }.minOfOrNull { it.end }
        if (next == null) { alarms.cancel(pending); return }
        try {
            if (Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms())
                alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending)
        } catch (_: SecurityException) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending)
        }
    }

    private fun show(context: Context, id: Int, title: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val builder = if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Waktu habis", NotificationManager.IMPORTANCE_HIGH))
            Notification.Builder(context, CHANNEL)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(context).setPriority(Notification.PRIORITY_HIGH).setDefaults(Notification.DEFAULT_ALL)
        }
        val open = PendingIntent.getActivity(context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        manager.notify(id, builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Waktu habis ✅").setContentText(title)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(open).setAutoCancel(true).build())
    }
}

/** Dipanggil alarm, setelah HP restart, dan setelah aplikasi diperbarui. */
class TimerReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Vault.load(context)?.let { Reminders.sync(context, it) }
    }
}
