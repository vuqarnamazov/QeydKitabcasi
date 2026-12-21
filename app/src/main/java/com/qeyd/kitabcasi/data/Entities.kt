package com.qeyd.kitabcasi.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.qeyd.kitabcasi.domain.Repeat

/** Xəbərdarlıq. [time] növbəti çalma vaxtıdır, [sound] boşdursa standart səs çalınır. */
@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val note: String = "",
    val time: Long,
    val repeat: Repeat = Repeat.NONE,
    val sound: String = "",
    val soundName: String = "",
    val enabled: Boolean = true,
)

/** Gündəlik qeyd. [updated] siyahıda sıralama üçündür. */
@Entity(tableName = "notes")
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val text: String,
    val time: Long,
    val updated: Long = time,
    /** Səslə deyilibsə, danışığın təxmini müddəti (ms); 0 = yazılıb. */
    @ColumnInfo(defaultValue = "0") val voiceMs: Long = 0,
)

enum class TxnType { INCOME, EXPENSE }

/**
 * Maliyyə əməliyyatı. [amount] qəpiklədir.
 * [repeat] NONE deyilsə, bu sətir "şablon"dur və [nextTime] gələndə ondan yeni əməliyyat yaranır.
 */
@Entity(tableName = "transactions")
data class Txn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Long,
    val type: TxnType,
    val category: String,
    val note: String = "",
    val receipt: String = "",
    val time: Long,
    val repeat: Repeat = Repeat.NONE,
    val nextTime: Long? = null,
    val parentId: Long? = null,
)
