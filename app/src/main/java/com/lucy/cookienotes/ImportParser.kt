package com.lucy.cookienotes

/** Mengubah satu baris jadi (username, cookie). Username kosong kalau barisnya cookie saja. */
fun parseAccountLine(line: String): Pair<String, String>? {
    // Cookie Roblox mengandung ":" di dalamnya, jadi dikenali dari awalannya dulu.
    val start = line.indexOf("_|WARNING")
    if (start >= 0) {
        val cookie = line.substring(start).substringBefore(',').trim()
        val name = line.substring(0, start).split(':', ',').first().trim()
        return name to cookie
    }
    // username:cookie, atau format cadangan username,cookie,label
    val colon = line.indexOf(':')
    val comma = line.indexOf(',')
    val parts = if (comma >= 0 && (colon < 0 || comma < colon)) line.split(",") else line.split(":", limit = 2)
    if (parts.size < 2) return null
    val name = parts[0].trim()
    val cookie = parts[1].trim()
    return if (name.isEmpty() || cookie.isEmpty()) null else name to cookie
}
