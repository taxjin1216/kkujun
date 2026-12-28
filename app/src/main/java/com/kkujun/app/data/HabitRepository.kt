package com.kkujun.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/** 습관 추가·편집 창에서 입력한 값 */
data class HabitForm(
    val name: String,
    val emoji: String,
    val colorIndex: Int,
    val goalType: Int,
    val goalValue: Int,
    val negative: Boolean,
    val category: String,
    val reminderMinutes: Int,
    val unit: String = "",
    val timeOfDay: Int = 0,
    val startEpochDay: Long = 0,
    val endEpochDay: Long = 0,
    val targetValue: Double = 0.0,
    val targetAtMost: Int = 0
)

fun Habit.withForm(form: HabitForm): Habit = copy(
    name = form.name,
    emoji = form.emoji,
    colorIndex = form.colorIndex,
    goalType = form.goalType,
    goalValue = form.goalValue,
    negative = form.negative,
    category = form.category,
    reminderMinutes = form.reminderMinutes,
    unit = form.unit,
    timeOfDay = form.timeOfDay,
    startEpochDay = form.startEpochDay,
    endEpochDay = form.endEpochDay,
    targetValue = form.targetValue,
    targetAtMost = form.targetAtMost
)

class HabitRepository(private val db: AppDatabase) {
    private val dao = db.dao()

    fun observeHabits(): Flow<List<Habit>> = dao.observeHabits()

    fun observeCheckIns(): Flow<List<CheckIn>> = dao.observeCheckIns()

    fun observeArchivedHabits(): Flow<List<Habit>> = dao.observeArchivedHabits()

    /** 보관: 기록은 그대로 두고 홈·위젯·알림·통계에서만 빠져요. */
    suspend fun archiveHabit(id: Long) = dao.archiveHabit(id)

    /** 보관 해제: 홈 목록의 맨 아래로 돌아와요. */
    suspend fun restoreHabit(id: Long) {
        val nextOrder = (dao.getHabits().maxOfOrNull { it.sortOrder } ?: -1) + 1
        dao.restoreHabit(id, nextOrder)
    }

    /**
     * 습관을 한 칸 위/아래로 옮겨요.
     * sameTimeOfDay가 true면 같은 시간대(아침·점심·저녁·언제든) 습관과만 자리를 바꿔요.
     * 순서 값이 겹쳐 있어도 안전하도록 옮긴 뒤 0, 1, 2... 로 다시 매겨요.
     */
    suspend fun moveHabit(id: Long, up: Boolean, sameTimeOfDay: Boolean) {
        val all = dao.getHabits().toMutableList()
        val index = all.indexOfFirst { it.id == id }
        if (index < 0) return
        val me = all[index]
        val candidates = if (up) (index - 1 downTo 0) else (index + 1 until all.size)
        val neighbor = candidates.firstOrNull {
            !sameTimeOfDay || all[it].timeOfDay == me.timeOfDay
        } ?: return
        val tmp = all[index]
        all[index] = all[neighbor]
        all[neighbor] = tmp
        db.withTransaction {
            all.forEachIndexed { order, habit ->
                if (habit.sortOrder != order) dao.setSortOrder(habit.id, order)
            }
        }
    }

    suspend fun addHabit(form: HabitForm, today: Long): Long {
        val nextOrder = (dao.getHabits().maxOfOrNull { it.sortOrder } ?: -1) + 1
        return dao.insertHabit(
            Habit(
                name = form.name,
                emoji = form.emoji,
                colorIndex = form.colorIndex,
                createdEpochDay = today,
                sortOrder = nextOrder,
                goalType = form.goalType,
                goalValue = form.goalValue,
                negative = form.negative,
                category = form.category,
                reminderMinutes = form.reminderMinutes,
                unit = form.unit,
                timeOfDay = form.timeOfDay,
                startEpochDay = form.startEpochDay,
                endEpochDay = form.endEpochDay,
                targetValue = form.targetValue,
                targetAtMost = form.targetAtMost
            )
        )
    }

    suspend fun updateHabit(habit: Habit) = dao.updateHabit(habit)

    suspend fun deleteHabit(id: Long) {
        dao.getAllCheckIns()
            .filter { it.habitId == id }
            .forEach { c -> c.photoPath?.let { deleteFile(it) } }
        dao.deleteHabit(id)
    }

    suspend fun saveCheckIn(checkIn: CheckIn) {
        dao.upsertCheckIn(checkIn)
    }

    suspend fun deleteCheckIn(habitId: Long, day: Long) {
        dao.getCheckIn(habitId, day)?.photoPath?.let { deleteFile(it) }
        dao.deleteCheckIn(habitId, day)
    }

    /** 알림의 "완료" 버튼용: 아직 기록이 없으면 완료로 기록해요. */
    suspend fun markDone(habitId: Long, day: Long) {
        if (dao.getCheckIn(habitId, day) == null) {
            dao.upsertCheckIn(CheckIn(habitId = habitId, epochDay = day))
        }
    }

    /**
     * 한 번 눌러서 완료 / 완료 취소.
     * 메모·기분·사진이 붙어 있거나 건너뛴 날이면 실수로 지우지 않도록 false를 돌려줘요
     * (이때는 편집 창을 열어야 해요).
     */
    suspend fun quickToggle(habitId: Long, day: Long): Boolean {
        val habit = dao.getHabits().firstOrNull { it.id == habitId }
        // 수치 기록 습관은 값을 입력해야 하니 항상 편집 창을 열어요.
        if (habit != null && habit.unit.isNotEmpty()) return false
        val existing = dao.getCheckIn(habitId, day)
        return when {
            existing == null -> {
                dao.upsertCheckIn(CheckIn(habitId = habitId, epochDay = day))
                true
            }
            existing.skipped || existing.note.isNotBlank() ||
                existing.mood != 0 || existing.photoPath != null ||
                existing.amount != null -> false
            else -> {
                dao.deleteCheckIn(habitId, day)
                true
            }
        }
    }

    /** 선택한 사진을 앱 전용 저장소로 줄여서 복사해요. 실패하면 null. */
    suspend fun savePhoto(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val longSide = maxOf(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (longSide / sample > 2048) sample *= 2

            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return@withContext null

            val orientation = resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            val bitmap = if (degrees != 0f) {
                val matrix = Matrix().apply { postRotate(degrees) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
            } else {
                decoded
            }

            val dir = File(context.filesDir, "photos").apply { mkdirs() }
            val file = File(dir, "${UUID.randomUUID()}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            file.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    fun deleteFile(path: String) {
        try {
            File(path).delete()
        } catch (e: Exception) {
            // 무시
        }
    }
}
