package com.lucy.cookienotes

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class VaultData(
    var labels: MutableList<String> = mutableListOf("A", "B", "C"),
    val accounts: MutableList<Account> = mutableListOf(),
    val notes: MutableList<Note> = mutableListOf()
)

/** Penyimpanan terenkripsi AES-256-GCM. Format lama (tanpa catatan/timer) tetap terbaca. */
object Vault {
    private fun prefs(context: Context) = context.getSharedPreferences("vault", Context.MODE_PRIVATE)

    /** null = data ada tetapi tidak bisa dibuka. Pemanggil tidak boleh menimpanya. */
    fun load(context: Context): VaultData? {
        return try {
            val encrypted = prefs(context).getString("data", null) ?: return VaultData()
            val buffer = ByteBuffer.wrap(Base64.decode(encrypted, Base64.DEFAULT))
            val iv = ByteArray(buffer.int).also { buffer.get(it) }
            val cipherText = ByteArray(buffer.remaining()).also { buffer.get(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getKey(), GCMParameterSpec(128, iv))
            parse(JSONObject(String(cipher.doFinal(cipherText), Charsets.UTF_8)))
        } catch (_: Exception) {
            null
        }
    }

    private fun parse(json: JSONObject): VaultData {
        val data = VaultData()
        val labels = json.optJSONArray("labels") ?: JSONArray()
        if (labels.length() > 0) data.labels = MutableList(labels.length()) { labels.getString(it) }
        val accounts = json.optJSONArray("accounts") ?: JSONArray()
        for (i in 0 until accounts.length()) {
            val o = accounts.getJSONObject(i)
            data.accounts.add(Account(o.getLong("id"), o.getString("username"), o.getString("cookie"),
                o.optString("label", "A"), o.optString("note", ""), o.optLong("timerEnd"), o.optLong("timerDur")))
        }
        val notes = json.optJSONArray("notes") ?: JSONArray()
        for (i in 0 until notes.length()) {
            val o = notes.getJSONObject(i)
            val note = Note(o.getLong("id"), o.optString("title"), mutableListOf(), o.optString("label"),
                o.optBoolean("pinned"), o.optBoolean("archived"), o.optBoolean("trashed"))
            val lines = o.optJSONArray("lines") ?: JSONArray()
            for (j in 0 until lines.length()) {
                val l = lines.getJSONObject(j)
                note.lines.add(Line(l.optString("text"), l.optLong("timerEnd"), l.optLong("timerDur")))
            }
            data.notes.add(note)
        }
        return data
    }

    fun save(context: Context, data: VaultData): Boolean = try {
        val json = JSONObject().put("labels", JSONArray(data.labels))
        val accounts = JSONArray()
        data.accounts.forEach { a ->
            accounts.put(JSONObject().put("id", a.id).put("username", a.username).put("cookie", a.cookie)
                .put("label", a.label).put("note", a.note).put("timerEnd", a.timerEnd).put("timerDur", a.timerDur))
        }
        val notes = JSONArray()
        data.notes.forEach { n ->
            val lines = JSONArray()
            n.lines.forEach { lines.put(JSONObject().put("text", it.text).put("timerEnd", it.timerEnd).put("timerDur", it.timerDur)) }
            notes.put(JSONObject().put("id", n.id).put("title", n.title).put("lines", lines).put("label", n.label)
                .put("pinned", n.pinned).put("archived", n.archived).put("trashed", n.trashed))
        }
        json.put("accounts", accounts).put("notes", notes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))
        val packed = ByteBuffer.allocate(4 + iv.size + encrypted.size).putInt(iv.size).put(iv).put(encrypted).array()
        prefs(context).edit().putString("data", Base64.encodeToString(packed, Base64.NO_WRAP)).apply()
        true
    } catch (_: Exception) {
        false
    }

    private fun getKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey("lucy_cookie_vault", null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(KeyGenParameterSpec.Builder("lucy_cookie_vault",
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true).build())
        return generator.generateKey()
    }
}
