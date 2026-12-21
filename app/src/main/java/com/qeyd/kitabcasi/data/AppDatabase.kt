package com.qeyd.kitabcasi.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY enabled DESC, time")
    fun observe(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders")
    suspend fun all(): List<Reminder>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun get(id: Int): Reminder?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(item: Reminder): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAll(items: List<Reminder>)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Int)

    @Query("DELETE FROM reminders")
    suspend fun clear()
}

@Dao
interface TxnDao {
    @Query("SELECT * FROM transactions ORDER BY time DESC, id DESC")
    fun observe(): Flow<List<Txn>>

    @Query("SELECT * FROM transactions")
    suspend fun all(): List<Txn>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun get(id: Long): Txn?

    @Query("SELECT * FROM transactions WHERE nextTime IS NOT NULL AND nextTime <= :now")
    suspend fun due(now: Long): List<Txn>

    @Query("SELECT MIN(nextTime) FROM transactions")
    suspend fun earliestNext(): Long?

    @Query("SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE type = 'EXPENSE' AND time >= :start AND time < :end")
    suspend fun expenseBetween(start: Long, end: Long): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(item: Txn): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAll(items: List<Txn>)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun clear()
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes ORDER BY updated DESC, id DESC")
    fun observe(): Flow<List<Note>>

    @Query("SELECT * FROM notes")
    suspend fun all(): List<Note>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(item: Note): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAll(items: List<Note>)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM notes")
    suspend fun clear()
}

/** 2.0 -> 2.1: qeydlər cədvəli əlavə olunur, köhnə məlumata toxunulmur. */
private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `notes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`title` TEXT NOT NULL, `text` TEXT NOT NULL, `time` INTEGER NOT NULL, `updated` INTEGER NOT NULL)",
        )
    }
}

/** 2.1 -> 2.2: səsli qeydin müddəti. */
private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `notes` ADD COLUMN `voiceMs` INTEGER NOT NULL DEFAULT 0")
    }
}

@Database(entities = [Reminder::class, Txn::class, Note::class], version = 3)
abstract class AppDatabase : RoomDatabase() {
    abstract fun reminders(): ReminderDao
    abstract fun txns(): TxnDao
    abstract fun notes(): NoteDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "qeyd.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
    }
}
