package com.lucy.cookienotes

import android.app.AlertDialog
import android.content.Intent
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast

internal val PAGES = listOf(
    "notes" to "📝  Catatan", "accounts" to "🔑  Akun & Cookie", "reminders" to "⏰  Pengingat",
    "labels" to "🏷  Label", "archive" to "🗄  Arsip", "trash" to "🗑  Sampah", "settings" to "⚙  Setelan"
)

internal fun MainActivity.openDrawer() {
    hideKeyboard()
    val scrim = FrameLayout(this).apply { setBackgroundColor(0x99000000.toInt()); setOnClickListener { closeDrawer() } }
    val menu = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setBackgroundColor(panel); isClickable = true
        setPadding(dp(14), dp(24), dp(14), dp(14))
    }
    menu.addView(text("Lucy Cookie Notes", 20f, white, true).apply { setPadding(dp(10), 0, 0, dp(16)) })
    PAGES.forEach { (id, name) ->
        val item = text(name, 15f, if (page == id) bg else white, true).apply {
            setPadding(dp(14), dp(13), dp(14), dp(13))
            if (page == id) background = rounded(purple, 14)
            setOnClickListener { closeDrawer(); page = id; if (id == "notes") noteLabel = ""; render() }
        }
        menu.addView(item, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(4) })
    }
    scrim.addView(ScrollView(this).apply { setBackgroundColor(panel); isFillViewport = true; addView(menu) },
        FrameLayout.LayoutParams(dp(270), -1))
    drawer = scrim
    frame.addView(scrim)
}

internal fun MainActivity.closeDrawer() {
    drawer?.let { frame.removeView(it) }
    drawer = null
}

internal fun MainActivity.menuButton(): View = button("☰", { openDrawer() })

/** Judul halaman dengan tombol menu samping. */
private fun MainActivity.pageHeader(title: String) {
    val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    header.addView(menuButton())
    header.addView(text(title, 22f, white, true).apply { setPadding(dp(14), 0, 0, 0) })
    content.addView(header)
}

private fun MainActivity.scrollBody(): LinearLayout {
    val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, dp(12), 0, dp(90)) }
    content.addView(ScrollView(this).apply { addView(body) }, LinearLayout.LayoutParams(-1, 0, 1f))
    return body
}

private fun MainActivity.emptyText(body: LinearLayout, value: String) {
    body.addView(text(value, 14f, muted).apply { gravity = Gravity.CENTER; setPadding(0, dp(60), 0, 0) })
}

private fun MainActivity.card(body: LinearLayout, title: String, subtitle: String, action: () -> Unit): LinearLayout {
    val card = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; background = rounded(panel)
        setPadding(dp(14), dp(12), dp(14), dp(12)); setOnClickListener { action() }
    }
    card.addView(text(title, 15f, white, true))
    if (subtitle.isNotBlank()) card.addView(text(subtitle, 12f, muted))
    body.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
    return card
}

// ---------- Daftar catatan (kartu 2 kolom) ----------

internal fun MainActivity.showNotes(archived: Boolean) {
    pageHeader(if (archived) "Arsip" else "Catatan")
    lateinit var body: LinearLayout
    fun fill() {
        body.removeAllViews()
        timerViews.clear()
        val q = noteQuery.trim().lowercase()
        val shown = vault.notes.filter { n ->
            !n.trashed && n.archived == archived && (archived || noteLabel.isEmpty() || n.label == noteLabel) &&
                (q.isEmpty() || n.title.lowercase().contains(q) || n.label.lowercase().contains(q) ||
                    n.lines.any { it.text.lowercase().contains(q) })
        }.sortedByDescending { it.id }
        if (shown.isEmpty()) {
            emptyText(body, if (q.isNotEmpty()) "Tidak ditemukan." else if (archived) "Arsip kosong." else "Belum ada catatan. Tekan + untuk membuat.")
            return
        }
        val (pinned, others) = shown.partition { it.pinned }
        if (pinned.isNotEmpty()) {
            body.addView(text("DIPIN", 11f, muted, true).apply { setPadding(0, 0, 0, dp(8)) })
            noteGrid(body, pinned)
            if (others.isNotEmpty()) body.addView(text("LAINNYA", 11f, muted, true).apply { setPadding(0, dp(4), 0, dp(8)) })
        }
        noteGrid(body, others)
    }

    val search = EditText(this).apply {
        hint = "Cari catatan..."; setText(noteQuery); setHintTextColor(muted); setTextColor(white); textSize = 14f
        setSingleLine(true); setPadding(dp(14), 0, dp(14), 0); background = rounded(panel2, 14)
        addTextChangedListener(SimpleWatcher { noteQuery = text.toString(); fill() })
    }
    content.addView(search, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(12) })

    if (!archived) {
        val chips = LinearLayout(this)
        (listOf("") + vault.labels).forEach { l ->
            val on = noteLabel == l
            val chip = text(l.ifEmpty { "Semua" }, 13f, if (on) bg else white, true).apply {
                setPadding(dp(16), dp(8), dp(16), dp(8)); background = rounded(if (on) purple else panel2, 22)
                setOnClickListener { noteLabel = l; render() }
            }
            chips.addView(chip, LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(8) })
        }
        content.addView(HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(chips) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
    }

    body = scrollBody()
    fill()

    if (!archived) {
        val fab = text("+", 30f, bg, true).apply {
            gravity = Gravity.CENTER; background = rounded(purple, 30); elevation = dp(6).toFloat()
            setOnClickListener {
                val note = Note(System.currentTimeMillis(), label = noteLabel, lines = mutableListOf(Line()))
                vault.notes.add(note); openEditor(note)
            }
        }
        floating = fab
        frame.addView(fab, FrameLayout.LayoutParams(dp(60), dp(60), Gravity.BOTTOM or Gravity.END).apply {
            setMargins(0, 0, dp(20), dp(24))
        })
    }
}

private fun MainActivity.noteGrid(body: LinearLayout, notes: List<Note>) {
    val row = LinearLayout(this)
    val columns = List(2) { LinearLayout(this).apply { orientation = LinearLayout.VERTICAL } }
    row.addView(columns[0], LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(5) })
    row.addView(columns[1], LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(5) })
    val heights = intArrayOf(0, 0)
    notes.forEach { note ->
        val col = if (heights[0] <= heights[1]) 0 else 1
        columns[col].addView(noteCard(note), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(10) })
        // perkiraan tinggi kartu untuk menyeimbangkan kolom
        heights[col] += 2 + minOf(6, note.lines.size) + note.lines.count { it.timerEnd > 0 }
    }
    body.addView(row)
}

private fun MainActivity.noteCard(note: Note): View {
    val card = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; background = rounded(panel)
        setPadding(dp(12), dp(12), dp(12), dp(12))
        setOnClickListener { openEditor(note) }
        setOnLongClickListener { showNoteActions(note); true }
    }
    if (note.title.isNotBlank()) card.addView(text(note.title, 15f, white, true).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
    // Maksimal 6 baris, tetapi semua timer tetap tampil di kartu depan.
    note.lines.forEachIndexed { i, line ->
        if (i >= 6 && line.timerEnd == 0L) return@forEachIndexed
        if (line.text.isNotBlank()) card.addView(text(line.text, 12f, muted).apply { maxLines = 2; ellipsize = TextUtils.TruncateAt.END })
        if (line.timerEnd > 0) card.addView(timerLabel(line))
    }
    if (note.lines.size > 6) card.addView(text("…", 12f, muted))
    if (note.label.isNotBlank()) card.addView(text(note.label, 10f, purple, true).apply { setPadding(0, dp(6), 0, 0) })
    return card
}

private fun MainActivity.showNoteActions(note: Note) {
    val items = arrayOf(if (note.pinned) "Lepas pin" else "Pin ke atas",
        if (note.archived) "Keluarkan dari arsip" else "Arsipkan", "Label", "Pindahkan ke sampah")
    AlertDialog.Builder(this).setTitle(note.title.ifBlank { "Catatan" }).setItems(items) { _, which ->
        when (which) {
            0 -> { note.pinned = !note.pinned; saveVault(); render() }
            1 -> { note.archived = !note.archived; saveVault(); render() }
            2 -> pickNoteLabel(note) { render() }
            3 -> { note.trashed = true; saveVault(); render() }
        }
    }.show()
}

private fun MainActivity.pickNoteLabel(note: Note, done: () -> Unit) {
    val choices = (listOf("Tanpa label") + vault.labels + "➕ Label baru").toTypedArray()
    AlertDialog.Builder(this).setTitle("Label catatan").setItems(choices) { _, which ->
        fun set(value: String) { note.label = value; saveVault(); done() }
        when (which) {
            0 -> set("")
            choices.size - 1 -> askLabelName("Label baru", "") { name -> addLabel(name); set(name) }
            else -> set(choices[which])
        }
    }.show()
}

// ---------- Editor catatan ----------

internal fun MainActivity.openEditor(note: Note) {
    editing = note
    render()
}

internal fun MainActivity.closeEditor() {
    hideKeyboard()
    editing?.let { if (it.isEmpty()) vault.notes.remove(it) }
    editing = null
    saveVault()
    render()
}

internal fun MainActivity.showEditor(note: Note) {
    if (note.lines.isEmpty()) note.lines.add(Line())
    val bar = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    bar.addView(button("←", { closeEditor() }))
    bar.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
    fun tool(name: String, action: () -> Unit) =
        bar.addView(button(name, action), LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6) })
    tool(if (note.pinned) "📌 Dipin" else "Pin") { note.pinned = !note.pinned; saveVault(); render() }
    tool("Label") { pickNoteLabel(note) { render() } }
    tool(if (note.archived) "Buka arsip" else "Arsip") { note.archived = !note.archived; closeEditor() }
    tool("🗑") { if (!note.isEmpty()) note.trashed = true; closeEditor() }
    content.addView(bar)

    val body = scrollBody()
    val title = EditText(this).apply {
        hint = "Judul"; setText(note.title); textSize = 21f; setTextColor(white); setHintTextColor(muted); background = null
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        addTextChangedListener(SimpleWatcher { note.title = text.toString(); scheduleSave() })
    }
    body.addView(title)
    if (note.label.isNotBlank()) body.addView(text(note.label, 11f, purple, true).apply { setPadding(dp(4), 0, 0, dp(6)) })
    val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    body.addView(rows)
    fillLines(note, rows, -1, 0)
    body.addView(button("+ Baris", { note.lines.add(Line()); fillLines(note, rows, note.lines.size - 1, 0) }),
        LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(10) })
    body.addView(text("Tersimpan otomatis. Tekan ⏱ di sebuah baris untuk memasang timer.", 11f, muted).apply { setPadding(0, dp(12), 0, 0) })
}

private fun MainActivity.fillLines(note: Note, rows: LinearLayout, focus: Int, cursor: Int) {
    rows.removeAllViews()
    timerViews.clear()
    fun removeLine(index: Int) {
        note.lines.removeAt(index)
        saveVault()
        val previous = maxOf(0, index - 1)
        fillLines(note, rows, previous, note.lines[previous].text.length)
    }
    note.lines.forEachIndexed { index, line ->
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val input = EditText(this).apply {
            setText(line.text); textSize = 15f; setTextColor(white); setHintTextColor(muted); background = null
            hint = if (index == 0) "Isi catatan" else ""
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            setOnKeyListener { _, code, event ->
                if (code == KeyEvent.KEYCODE_DEL && event.action == KeyEvent.ACTION_DOWN &&
                    text.isEmpty() && note.lines.size > 1 && line.timerEnd == 0L) { removeLine(index); true } else false
            }
        }
        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable) {
                val value = s.toString()
                if ('\n' !in value) { line.text = value; scheduleSave(); return }
                // Enter atau tempel banyak baris: pecah menjadi baris terpisah.
                val parts = value.split("\n")
                val at = note.lines.indexOf(line)
                if (at < 0 || line.text.contains('\n')) return
                if (parts.size == 2 && parts[0].isEmpty() && parts[1].isNotEmpty()) {
                    line.text = parts[1]
                    note.lines.add(at, Line())
                } else {
                    line.text = parts[0]
                    note.lines.addAll(at + 1, parts.drop(1).map { Line(it) })
                }
                scheduleSave()
                val target = at + parts.size - 1
                val position = if (parts.size == 2) 0 else note.lines[target].text.length
                input.removeTextChangedListener(this)
                rows.post { fillLines(note, rows, target, position) }
            }
        })
        row.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(button("⏱", {
            showTimerDialog(line) { saveVault(); fillLines(note, rows, -1, 0) }
        }))
        if (note.lines.size > 1) row.addView(button("✕", {
            if (line.text.isBlank() && line.timerEnd == 0L) removeLine(note.lines.indexOf(line))
            else AlertDialog.Builder(this).setMessage("Hapus baris ini beserta timernya?")
                .setNegativeButton("Batal", null)
                .setPositiveButton("Hapus") { _, _ -> removeLine(note.lines.indexOf(line)) }.show()
        }), LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(4) })
        rows.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
        if (line.timerEnd > 0) rows.addView(timerLabel(line, 13f).apply {
            setPadding(dp(4), 0, 0, dp(4))
            setOnClickListener { showTimerDialog(line) { saveVault(); fillLines(note, rows, -1, 0) } }
        })
        if (index == focus) {
            input.requestFocus()
            input.setSelection(minOf(cursor, input.text.length))
        }
    }
}

// ---------- Pengingat, Label, Sampah, Setelan ----------

internal fun MainActivity.showReminders() {
    pageHeader("Pengingat")
    val body = scrollBody()
    class Item(val target: Timed, val title: String, val subtitle: String, val open: () -> Unit)
    val items = mutableListOf<Item>()
    vault.notes.filter { !it.trashed }.forEach { note ->
        note.lines.filter { it.timerEnd > 0 }.forEach { line ->
            items.add(Item(line, note.title.ifBlank { "Catatan" }, line.text) { openEditor(note) })
        }
    }
    vault.accounts.filter { it.timerEnd > 0 }.forEach { a ->
        items.add(Item(a, a.username, "Akun • ${a.label}") {
            showTimerDialog(a) { saveVault(); render() }
        })
    }
    if (items.isEmpty()) emptyText(body, "Belum ada timer.")
    items.sortedBy { it.target.timerEnd }.forEach { item ->
        val card = card(body, item.title, item.subtitle.take(80), item.open)
        card.addView(timerLabel(item.target, 14f))
        card.addView(text("Berakhir ${endText(item.target.timerEnd)}", 11f, muted))
    }
}

internal fun MainActivity.showLabels() {
    pageHeader("Label")
    val body = scrollBody()
    body.addView(button("+ Label baru", { askLabelName("Label baru", "") { addLabel(it); render() } }, true),
        LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
    vault.labels.forEach { label ->
        val notes = vault.notes.count { !it.trashed && it.label == label }
        val accounts = vault.accounts.count { it.label == label }
        val card = card(body, label, "$notes catatan • $accounts akun") { noteLabel = label; page = "notes"; render() }
        val actions = LinearLayout(this).apply { gravity = Gravity.END }
        actions.addView(button("Ubah", {
            askLabelName("Ubah label", label) { renameLabel(label, it); render() }
        }))
        actions.addView(button("Hapus", { confirmDeleteLabel(label) }),
            LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
        card.addView(actions)
    }
}

internal fun MainActivity.askLabelName(title: String, current: String, done: (String) -> Unit) {
    val input = EditText(this).apply { setText(current); hint = "Nama label"; setTextColor(white); setHintTextColor(muted); setSingleLine(true) }
    AlertDialog.Builder(this).setTitle(title).setView(input).setNegativeButton("Batal", null)
        .setPositiveButton("Simpan") { _, _ ->
            val name = input.text.toString().trim()
            if (name.isEmpty() || name == current) return@setPositiveButton
            if (name in vault.labels) Toast.makeText(this, "Label sudah ada.", Toast.LENGTH_SHORT).show() else done(name)
        }.show()
}

internal fun MainActivity.addLabel(name: String) {
    if (name !in vault.labels) vault.labels.add(name)
    saveVault()
}

internal fun MainActivity.renameLabel(old: String, new: String) {
    val index = vault.labels.indexOf(old)
    if (index < 0) return
    vault.labels[index] = new
    vault.accounts.filter { it.label == old }.forEach { it.label = new }
    vault.notes.filter { it.label == old }.forEach { it.label = new }
    if (noteLabel == old) noteLabel = new
    saveVault()
}

internal fun MainActivity.confirmDeleteLabel(label: String) {
    AlertDialog.Builder(this).setTitle("Hapus label $label?")
        .setMessage("Akun pada label ini dipindahkan ke 'Lainnya'. Catatan tetap ada, tanpa label.")
        .setNegativeButton("Batal", null).setPositiveButton("Hapus") { _, _ ->
            vault.labels.remove(label)
            vault.accounts.filter { it.label == label }.forEach { it.label = "Lainnya" }
            vault.notes.filter { it.label == label }.forEach { it.label = "" }
            if (noteLabel == label) noteLabel = ""
            saveVault(); refreshLabels()
        }.show()
}

internal fun MainActivity.showTrash() {
    pageHeader("Sampah")
    val body = scrollBody()
    val trashed = vault.notes.filter { it.trashed }.sortedByDescending { it.id }
    if (trashed.isEmpty()) { emptyText(body, "Sampah kosong."); return }
    body.addView(button("Kosongkan sampah", {
        AlertDialog.Builder(this).setMessage("Hapus permanen ${trashed.size} catatan?")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ -> vault.notes.removeAll { it.trashed }; saveVault(); render() }.show()
    }), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
    trashed.forEach { note ->
        val preview = note.lines.firstOrNull { it.text.isNotBlank() }?.text.orEmpty()
        card(body, note.title.ifBlank { "Catatan" }, preview.take(80)) {
            AlertDialog.Builder(this).setTitle(note.title.ifBlank { "Catatan" })
                .setItems(arrayOf("Pulihkan", "Hapus permanen")) { _, which ->
                    if (which == 0) note.trashed = false else vault.notes.remove(note)
                    saveVault(); render()
                }.show()
        }
    }
}

internal fun MainActivity.showSettings() {
    pageHeader("Setelan")
    val body = scrollBody()
    val startName = if (settings.getString("start", "notes") == "accounts") "Akun & Cookie" else "Catatan"
    card(body, "Halaman awal", "$startName (ketuk untuk ganti)") {
        val next = if (settings.getString("start", "notes") == "notes") "accounts" else "notes"
        settings.edit().putString("start", next).apply(); render()
    }
    card(body, "Notifikasi", "Buka setelan notifikasi HP untuk aplikasi ini") {
        askNotificationPermission()
        val intent = if (android.os.Build.VERSION.SDK_INT >= 26)
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        else Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:$packageName"))
        startActivity(intent)
    }
    card(body, "Penyimpanan", "Offline di HP ini, terenkripsi AES-256. Aplikasi tidak punya izin internet.") {}
}
