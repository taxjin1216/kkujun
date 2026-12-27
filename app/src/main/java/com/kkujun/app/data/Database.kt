package com.kkujun.app.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/** 습관 하나. 날짜는 모두 epochDay(1970-01-01부터 며칠째인지)로 저장해요. */
@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String = "✅",
    val colorIndex: Int = 0,
    val createdEpochDay: Long,
    val archived: Boolean = false,
    val sortOrder: Int = 0,
    /** 0 = 매일, 1 = 주 N회, 2 = N일마다 */
    @ColumnInfo(defaultValue = "0") val goalType: Int = 0,
    @ColumnInfo(defaultValue = "1") val goalValue: Int = 1,
    /** true면 "끊고 싶은 습관": 참은 날을 체크해요 */
    @ColumnInfo(defaultValue = "0") val negative: Boolean = false,
    /** 비어 있으면 카테고리 없음 */
    @ColumnInfo(defaultValue = "''") val category: String = "",
    /** 알림 시각(자정부터 몇 분째인지). -1이면 알림 없음 */
    @ColumnInfo(defaultValue = "-1") val reminderMinutes: Int = -1
)

/** 하루치 체크인 기록. 습관 + 날짜 조합은 하나만 존재해요. */
@Entity(
    tableName = "check_ins",
    indices = [Index(value = ["habitId", "epochDay"], unique = true)],
    foreignKeys = [
        ForeignKey(
            entity = Habit::class,
            parentColumns = ["id"],
            childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class CheckIn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val epochDay: Long,
    /** true면 "건너뛰기": 연속일수를 끊지 않고, 달성률 계산에서도 빠져요. */
    val skipped: Boolean = false,
    val note: String = "",
    /** 0 = 기록 안 함, 1~5 = 기분 */
    val mood: Int = 0,
    val photoPath: String? = null
)

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits WHERE archived = 0 ORDER BY sortOrder, id")
    fun observeHabits(): Flow<List<Habit>>

    @Query("SELECT * FROM habits WHERE archived = 0 ORDER BY sortOrder, id")
    suspend fun getHabits(): List<Habit>

    @Insert
    suspend fun insertHabit(habit: Habit): Long

    @Update
    suspend fun updateHabit(habit: Habit)

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun deleteHabit(id: Long)

    @Query("DELETE FROM habits")
    suspend fun deleteAllHabits()

    @Query("SELECT * FROM check_ins")
    fun observeCheckIns(): Flow<List<CheckIn>>

    @Query("SELECT * FROM check_ins")
    suspend fun getAllCheckIns(): List<CheckIn>

    @Query("SELECT * FROM check_ins WHERE habitId = :habitId AND epochDay = :day LIMIT 1")
    suspend fun getCheckIn(habitId: Long, day: Long): CheckIn?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckIn(checkIn: CheckIn): Long

    @Query("DELETE FROM check_ins WHERE habitId = :habitId AND epochDay = :day")
    suspend fun deleteCheckIn(habitId: Long, day: Long)
}

private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE habits ADD COLUMN goalType INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE habits ADD COLUMN goalValue INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE habits ADD COLUMN negative INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE habits ADD COLUMN category TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE habits ADD COLUMN reminderMinutes INTEGER NOT NULL DEFAULT -1")
    }
}

@Database(entities = [Habit::class, CheckIn::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun dao(): HabitDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "kkujun.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
