package com.lucy.cookienotes

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.graphics.Color
import android.os.Build
import android.text.InputType
import android.text.format.DateFormat
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal fun MainActivity.paintTimer(view: TextView, target: Timed) {
    val remaining = target.timerEnd - System.currentTimeMillis()
    view.text = "⏱ " + Countdown.text(remaining)
    view.setTextColor(when (Countdown.level(remaining)) {
        Countdown.Level.GREEN -> Color.rgb(74, 222, 128)
        Countdown.Level.YELLOW -> Color.rgb(250, 204, 21)
        Countdown.Level.RED -> Color.rgb(248, 113, 113)
        Countdown.Level.DONE -> white
    })
}

/** Label timer yang ikut diperbarui otomatis selama layar tampil. */
internal fun MainActivity.timerLabel(target: Timed, size: Float = 12f): TextView =
    text("", size, white, true).also { paintTimer(it, target); timerViews.add(it to target) }

internal fun MainActivity.endText(end: Long): String =
    SimpleDateFormat("d MMM yyyy, HH:mm", Locale("in", "ID")).format(Date(end))

internal fun MainActivity.showTimerDialog(target: Timed, changed: () -> Unit) {
    fun apply(end: Long, duration: Long) {
        target.timerEnd = end; target.timerDur = duration
        if (end > 0) askNotificationPermission()
        changed()
    }
    fun start(duration: Long) = apply(System.currentTimeMillis() + duration, duration)

    val presets = listOf(1, 3, 7, 30)
    val items = mutableListOf<Pair<String, () -> Unit>>()
    presets.forEach { days -> items.add("$days day" to { start(days * Countdown.DAY) }) }
    items.add("Durasi lain…" to { showDurationDialog { start(it) } })
    items.add("Pilih tanggal & jam berakhir…" to { showDateDialog(target.timerEnd) { apply(it, it - System.currentTimeMillis()) } })
    if (target.timerEnd > 0) {
        if (target.timerDur > 0) items.add("Reset (mulai ulang dari awal)" to { start(target.timerDur) })
        items.add("Hapus timer" to { apply(0L, 0L) })
    }
    val title = if (target.timerEnd > 0) "Berakhir ${endText(target.timerEnd)}" else "Pasang timer"
    AlertDialog.Builder(this).setTitle(title)
        .setItems(items.map { it.first }.toTypedArray()) { _, which -> items[which].second() }
        .show()
}

private fun MainActivity.showDurationDialog(done: (Long) -> Unit) {
    val box = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(20), dp(8), dp(20), 0) }
    val fields = listOf("Hari", "Jam", "Menit").map { name ->
        EditText(this).apply {
            hint = name; inputType = InputType.TYPE_CLASS_NUMBER; setTextColor(white); setHintTextColor(muted)
            box.addView(this, LinearLayout.LayoutParams(0, -2, 1f))
        }
    }
    AlertDialog.Builder(this).setTitle("Durasi").setView(box).setNegativeButton("Batal", null)
        .setPositiveButton("Pasang") { _, _ ->
            val (d, h, m) = fields.map { (it.text.toString().toLongOrNull() ?: 0L).coerceIn(0L, 100_000L) }
            val total = d * Countdown.DAY + h * Countdown.HOUR + m * Countdown.MINUTE
            if (total > 0) done(total) else Toast.makeText(this, "Durasi masih kosong.", Toast.LENGTH_SHORT).show()
        }.show()
}

private fun MainActivity.showDateDialog(current: Long, done: (Long) -> Unit) {
    val cal = Calendar.getInstance()
    cal.timeInMillis = if (current > System.currentTimeMillis()) current else System.currentTimeMillis() + Countdown.DAY
    DatePickerDialog(this, { _, year, month, day ->
        TimePickerDialog(this, { _, hour, minute ->
            cal.set(year, month, day, hour, minute, 0)
            cal.set(Calendar.MILLISECOND, 0)
            if (cal.timeInMillis > System.currentTimeMillis()) done(cal.timeInMillis)
            else Toast.makeText(this, "Waktunya sudah lewat.", Toast.LENGTH_SHORT).show()
        }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), DateFormat.is24HourFormat(this)).show()
    }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
}

internal fun MainActivity.askNotificationPermission() {
    if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != android.content.pm.PackageManager.PERMISSION_GRANTED)
        requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 7)
}
