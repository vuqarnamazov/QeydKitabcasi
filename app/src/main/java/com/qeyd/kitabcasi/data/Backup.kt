package com.qeyd.kitabcasi.data

import android.util.Base64
import android.util.JsonReader
import android.util.JsonToken
import android.util.JsonWriter
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream

/** Ehtiyat nüsxəsinin məzmunu. */
class BackupData(
    val reminders: List<Reminder>,
    val txns: List<Txn>,
    /** null = köhnə nüsxədə qeydlər yoxdur, mövcud qeydlərə toxunulmur */
    val notes: List<Note>?,
    val budget: Long?,
    val currency: String?,
)

/**
 * JSON ehtiyat nüsxəsi. Fayl hissə-hissə yazılır və oxunur, ona görə çoxlu qəbz şəkli
 * olanda da yaddaş dolmur. Səs faylları nüsxəyə daxil deyil (yerinə standart səs çalınır).
 */
object Backup {
    fun write(out: OutputStream, data: BackupData, files: FileStore) {
        JsonWriter(out.bufferedWriter()).use { w ->
            w.setIndent(" ")
            w.beginObject()
            w.name("app").value("QeydKitabcasi")
            w.name("version").value(2)
            w.name("budget").value(data.budget ?: 0)
            w.name("currency").value(data.currency)
            w.name("notifications").beginArray()
            data.reminders.forEach { w.write(it.copy(sound = "", soundName = "").toJson()) }
            w.endArray()
            w.name("finance").beginArray()
            data.txns.forEach { w.write(it.toJson()) }
            w.endArray()
            w.name("notes").beginArray()
            data.notes.orEmpty().forEach { w.write(it.toJson()) }
            w.endArray()
            w.name("files").beginArray()
            data.txns.map { it.receipt }.filter { it.isNotBlank() }.distinct().forEach { name ->
                val file = files.receiptFile(name)
                if (file.isFile) {
                    w.beginObject()
                    w.name("name").value(file.name)
                    w.name("data").value(Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
                    w.endObject()
                }
            }
            w.endArray()
            w.endObject()
        }
    }

    /** Faylı tam oxuyur; format səhvdirsə xəta atır və mövcud məlumata toxunulmur. */
    fun read(input: InputStream, files: FileStore, now: Long): BackupData {
        var reminders: List<Reminder>? = null
        var txns: List<Txn>? = null
        var notes: List<Note>? = null
        var budget: Long? = null
        var currency: String? = null
        JsonReader(input.bufferedReader()).use { r ->
            r.beginObject()
            while (r.hasNext()) when (r.nextName()) {
                "notifications" -> reminders = r.list { reminderFromJson(it, now) }
                "finance" -> txns = r.list { txnFromJson(it, now) }
                "notes" -> notes = r.list { noteFromJson(it, now) }
                "budget" -> budget = r.nextLong()
                "currency" -> currency = r.nextString()
                "files" -> r.list { o ->
                    val name = o.optString("name")
                    if (name.isNotBlank()) {
                        files.receiptFile(name).writeBytes(Base64.decode(o.optString("data"), Base64.NO_WRAP))
                    }
                }
                else -> r.skipValue()
            }
            r.endObject()
        }
        require(reminders != null || txns != null) { "Bu, QeydKitabcasi ehtiyat nüsxəsi deyil" }
        return BackupData(reminders.orEmpty(), txns.orEmpty(), notes, budget, currency)
    }

    private fun JsonWriter.write(o: JSONObject) {
        beginObject()
        for (key in o.keys()) {
            name(key)
            when (val v = o.get(key)) {
                is Boolean -> value(v)
                is Number -> value(v)
                else -> value(v.toString())
            }
        }
        endObject()
    }

    private fun <T> JsonReader.list(map: (JSONObject) -> T): List<T> = buildList {
        beginArray()
        while (hasNext()) add(map(readObject()))
        endArray()
    }

    private fun JsonReader.readObject(): JSONObject {
        val o = JSONObject()
        beginObject()
        while (hasNext()) {
            val key = nextName()
            when (peek()) {
                JsonToken.BOOLEAN -> o.put(key, nextBoolean())
                JsonToken.NUMBER, JsonToken.STRING -> o.put(key, nextString())
                else -> skipValue()
            }
        }
        endObject()
        return o
    }
}
