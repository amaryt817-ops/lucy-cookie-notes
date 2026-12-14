package com.lucy.cookienotes

/** Apa pun yang bisa dipasangi hitung mundur: akun atau satu baris catatan. */
interface Timed {
    var timerEnd: Long   // waktu berakhir (epoch ms), 0 = tidak ada timer
    var timerDur: Long   // durasi awal (ms), dipakai untuk reset
}

data class Account(
    val id: Long, var username: String, var cookie: String, var label: String, var note: String,
    override var timerEnd: Long = 0L, override var timerDur: Long = 0L
) : Timed

class Line(
    var text: String = "", override var timerEnd: Long = 0L, override var timerDur: Long = 0L
) : Timed

class Note(
    val id: Long, var title: String = "", val lines: MutableList<Line> = mutableListOf(),
    var label: String = "", var pinned: Boolean = false,
    var archived: Boolean = false, var trashed: Boolean = false
) {
    fun isEmpty() = title.isBlank() && lines.all { it.text.isBlank() && it.timerEnd == 0L }
}
