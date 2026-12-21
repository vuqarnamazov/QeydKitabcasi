package com.qeyd.kitabcasi.data

import com.qeyd.kitabcasi.domain.Repeat
import com.qeyd.kitabcasi.domain.nextAfter
import org.json.JSONObject
import kotlin.math.roundToLong

/*
 * JSON <-> obyekt çevrilməsi. Oxuyan funksiyalar həm yeni (2.x), həm də köhnə (1.x)
 * formatı başa düşür, ona görə köhnə ehtiyat nüsxələri də bərpa olunur.
 */

private fun parseRepeat(value: String): Repeat = when (value) {
    "gündəlik" -> Repeat.DAILY
    "həftəlik" -> Repeat.WEEKLY
    "aylıq" -> Repeat.MONTHLY
    "illik" -> Repeat.YEARLY
    else -> Repeat.entries.firstOrNull { it.name == value } ?: Repeat.NONE
}

fun Reminder.toJson(): JSONObject = JSONObject()
    .put("id", id).put("title", title).put("note", note).put("time", time)
    .put("repeat", repeat.name).put("sound", sound).put("soundName", soundName).put("enabled", enabled)

fun reminderFromJson(o: JSONObject, now: Long): Reminder {
    val time = o.optLong("time")
    val repeat = parseRepeat(o.optString("repeat"))
    return Reminder(
        id = o.optInt("id"),
        title = o.optString("title"),
        note = o.optString("note"),
        time = nextAfter(time, repeat, now) ?: time,
        repeat = repeat,
        sound = o.optString("sound"),
        soundName = o.optString("soundName"),
        // Vaxtı keçmiş birdəfəlik xəbərdarlıq yenidən çalmamalıdır
        enabled = o.optBoolean("enabled", true) && (repeat != Repeat.NONE || time > now),
    )
}

fun Note.toJson(): JSONObject = JSONObject()
    .put("id", id).put("title", title).put("text", text).put("time", time).put("updated", updated).put("voiceMs", voiceMs)

fun noteFromJson(o: JSONObject, now: Long): Note {
    val time = o.optLong("time", now)
    return Note(o.optLong("id"), o.optString("title"), o.optString("text"), time, o.optLong("updated", time), o.optLong("voiceMs"))
}

fun Txn.toJson(): JSONObject = JSONObject()
    .put("id", id).put("amountMinor", amount).put("type", type.name).put("category", category)
    .put("note", note).put("receipt", receipt).put("time", time).put("recurrence", repeat.name)
    .put("nextTime", nextTime ?: 0L).put("parentId", parentId ?: 0L)

fun txnFromJson(o: JSONObject, now: Long): Txn {
    val time = o.optLong("time", now)
    val repeat = when {
        o.has("recurrence") -> parseRepeat(o.optString("recurrence"))
        o.optBoolean("recurring") -> parseRepeat(o.optString("period"))
        else -> Repeat.NONE
    }
    val amount = if (o.has("amountMinor")) o.optLong("amountMinor")
    else (o.optDouble("amount", 0.0).takeIf { it.isFinite() } ?: 0.0).times(100).roundToLong()
    return Txn(
        id = o.optLong("id"),
        amount = amount.coerceAtLeast(0),
        type = if (o.optString("type") in setOf("gəlir", TxnType.INCOME.name)) TxnType.INCOME else TxnType.EXPENSE,
        category = Categories.fromLegacy(o.optString("category")),
        note = o.optString("note"),
        receipt = o.optString("receipt"),
        time = time,
        repeat = repeat,
        nextTime = if (repeat == Repeat.NONE) null
        else o.optLong("nextTime").takeIf { it > 0 } ?: nextAfter(time, repeat, now),
        parentId = o.optLong("parentId").takeIf { it > 0 },
    )
}
