package com.kkujun.app.data

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** 복원 전 보여주는 백업 파일 요약 (exportedAtMillis가 0이면 저장한 날짜를 모르는 예전 백업) */
data class BackupPreview(
    val habitCount: Int,
    val archivedCount: Int,
    val checkInCount: Int,
    val photoCount: Int,
    val exportedAtMillis: Long,
    val currentHabitCount: Int,
    val currentCheckInCount: Int
)

/**
 * 백업 파일(zip) 저장·복원과 CSV 내보내기.
 * 백업 zip 안에는 data.json(습관·기록)과 photos 폴더(첨부 사진)가 들어 있어요.
 */
class BackupManager(private val db: AppDatabase) {
    private val dao = db.dao()

    suspend fun exportBackup(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val habits = dao.getAllHabits() // 보관한 습관도 포함
            val checkIns = dao.getAllCheckIns()

            val habitArray = JSONArray()
            habits.forEach { h ->
                habitArray.put(
                    JSONObject()
                        .put("id", h.id)
                        .put("name", h.name)
                        .put("emoji", h.emoji)
                        .put("colorIndex", h.colorIndex)
                        .put("createdEpochDay", h.createdEpochDay)
                        .put("sortOrder", h.sortOrder)
                        .put("archived", h.archived)
                        .put("goalType", h.goalType)
                        .put("goalValue", h.goalValue)
                        .put("negative", h.negative)
                        .put("category", h.category)
                        .put("reminderMinutes", h.reminderMinutes)
                        .put("unit", h.unit)
                        .put("timeOfDay", h.timeOfDay)
                        .put("startEpochDay", h.startEpochDay)
                        .put("endEpochDay", h.endEpochDay)
                        .put("targetValue", h.targetValue)
                        .put("targetAtMost", h.targetAtMost)
                )
            }

            val checkArray = JSONArray()
            checkIns.forEach { c ->
                val obj = JSONObject()
                    .put("habitId", c.habitId)
                    .put("epochDay", c.epochDay)
                    .put("skipped", c.skipped)
                    .put("note", c.note)
                    .put("mood", c.mood)
                if (c.amount != null) obj.put("amount", c.amount)
                val path = c.photoPath
                if (path != null && File(path).exists()) {
                    obj.put("photo", "photos/${File(path).name}")
                }
                checkArray.put(obj)
            }

            val root = JSONObject()
                .put("app", "kkujun")
                .put("version", 5)
                .put("exportedAt", System.currentTimeMillis())
                .put("habits", habitArray)
                .put("checkIns", checkArray)

            val out = context.contentResolver.openOutputStream(uri)
                ?: return@withContext false
            ZipOutputStream(BufferedOutputStream(out)).use { zip ->
                zip.putNextEntry(ZipEntry("data.json"))
                zip.write(root.toString().toByteArray(Charsets.UTF_8))
                zip.closeEntry()

                val written = HashSet<String>()
                checkIns.forEach { c ->
                    val path = c.photoPath ?: return@forEach
                    val file = File(path)
                    if (file.exists() && written.add(file.name)) {
                        zip.putNextEntry(ZipEntry("photos/${file.name}"))
                        file.inputStream().use { input -> input.copyTo(zip) }
                        zip.closeEntry()
                    }
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    /**
     * 복원하기 전에 백업 파일 안을 훑어봐요. 아무것도 바꾸지 않아요.
     * 꾸준 백업 파일이 아니거나 읽을 수 없으면 null.
     */
    suspend fun preview(context: Context, uri: Uri): BackupPreview? = withContext(Dispatchers.IO) {
        try {
            var jsonText: String? = null
            var photoCount = 0
            val input = context.contentResolver.openInputStream(uri)
                ?: return@withContext null
            ZipInputStream(BufferedInputStream(input)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    if (entry.name == "data.json") {
                        jsonText = zip.readBytes().toString(Charsets.UTF_8)
                    } else if (entry.name.startsWith("photos/") && !entry.isDirectory) {
                        photoCount++
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
            val root = JSONObject(jsonText ?: return@withContext null)
            if (root.optString("app") != "kkujun") return@withContext null
            val habitArray = root.getJSONArray("habits")
            var archived = 0
            for (i in 0 until habitArray.length()) {
                if (habitArray.getJSONObject(i).optBoolean("archived", false)) archived++
            }
            BackupPreview(
                habitCount = habitArray.length(),
                archivedCount = archived,
                checkInCount = root.getJSONArray("checkIns").length(),
                photoCount = photoCount,
                exportedAtMillis = root.optLong("exportedAt", 0L),
                currentHabitCount = dao.getAllHabits().size,
                currentCheckInCount = dao.getAllCheckIns().size
            )
        } catch (e: Exception) {
            null
        }
    }

    /** 현재 기록을 모두 지우고 백업 파일의 내용으로 바꿔요. 실패하면 기존 기록은 그대로예요. */
    suspend fun importBackup(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val photosDir = File(context.filesDir, "photos").apply { mkdirs() }
            var jsonText: String? = null
            val extracted = HashMap<String, String>() // zip 안의 이름 -> 저장한 경로

            val input = context.contentResolver.openInputStream(uri)
                ?: return@withContext false
            ZipInputStream(BufferedInputStream(input)).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (name == "data.json") {
                        jsonText = zip.readBytes().toString(Charsets.UTF_8)
                    } else if (name.startsWith("photos/") && !entry.isDirectory) {
                        val target = File(photosDir, "${UUID.randomUUID()}.jpg")
                        FileOutputStream(target).use { output -> zip.copyTo(output) }
                        extracted[name] = target.absolutePath
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }

            val text = jsonText ?: return@withContext false
            val root = JSONObject(text)
            if (root.optString("app") != "kkujun") return@withContext false
            val habitArray = root.getJSONArray("habits")
            val checkArray = root.getJSONArray("checkIns")

            db.withTransaction {
                dao.getAllCheckIns().forEach { c ->
                    c.photoPath?.let { p -> File(p).delete() }
                }
                dao.deleteAllHabits()

                val idMap = HashMap<Long, Long>()
                for (i in 0 until habitArray.length()) {
                    val o = habitArray.getJSONObject(i)
                    val newId = dao.insertHabit(
                        Habit(
                            name = o.getString("name"),
                            emoji = o.optString("emoji", "✅"),
                            colorIndex = o.optInt("colorIndex", 0),
                            createdEpochDay = o.optLong("createdEpochDay", LocalDate.now().toEpochDay()),
                            archived = o.optBoolean("archived", false),
                            sortOrder = o.optInt("sortOrder", i),
                            goalType = o.optInt("goalType", 0),
                            goalValue = o.optInt("goalValue", 1),
                            negative = o.optBoolean("negative", false),
                            category = o.optString("category", ""),
                            reminderMinutes = o.optInt("reminderMinutes", -1),
                            unit = o.optString("unit", ""),
                            timeOfDay = o.optInt("timeOfDay", 0),
                            startEpochDay = o.optLong("startEpochDay", 0L),
                            endEpochDay = o.optLong("endEpochDay", 0L),
                            targetValue = o.optDouble("targetValue", 0.0),
                            targetAtMost = o.optInt("targetAtMost", 0)
                        )
                    )
                    idMap[o.getLong("id")] = newId
                }

                for (i in 0 until checkArray.length()) {
                    val o = checkArray.getJSONObject(i)
                    val newHabitId = idMap[o.getLong("habitId")] ?: continue
                    val photoName = o.optString("photo", "")
                    dao.upsertCheckIn(
                        CheckIn(
                            habitId = newHabitId,
                            epochDay = o.getLong("epochDay"),
                            skipped = o.optBoolean("skipped", false),
                            note = o.optString("note", ""),
                            mood = o.optInt("mood", 0),
                            photoPath = if (photoName.isNotEmpty()) extracted[photoName] else null,
                            amount = if (o.has("amount") && !o.isNull("amount")) o.getDouble("amount") else null
                        )
                    )
                }
            }
            true
        } catch (e: Exception) {
            false
        }
    }

    /** 엑셀에서 바로 열 수 있는 CSV (한글이 깨지지 않도록 UTF-8 BOM 포함) */
    suspend fun exportCsv(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val habits = dao.getAllHabits().associateBy { it.id }
            val checks = dao.getAllCheckIns().sortedWith(compareBy({ it.epochDay }, { it.habitId }))

            val sb = StringBuilder()
            sb.append('\uFEFF')
            sb.append("습관,날짜,상태,기분(1-5),수치,단위,메모,사진\n")
            for (c in checks) {
                val h = habits[c.habitId] ?: continue
                val status = when {
                    c.skipped -> "건너뜀"
                    h.negative -> "참음"
                    else -> "완료"
                }
                sb.append(quote(h.name)).append(',')
                    .append(LocalDate.ofEpochDay(c.epochDay).toString()).append(',')
                    .append(status).append(',')
                    .append(if (c.mood > 0) c.mood.toString() else "").append(',')
                    .append(c.amount?.toString() ?: "").append(',')
                    .append(quote(if (c.amount != null) h.unit else "")).append(',')
                    .append(quote(c.note)).append(',')
                    .append(if (c.photoPath != null) "있음" else "")
                    .append('\n')
            }

            val out = context.contentResolver.openOutputStream(uri)
                ?: return@withContext false
            out.use { it.write(sb.toString().toByteArray(Charsets.UTF_8)) }
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun quote(text: String): String {
        val cleaned = text.replace("\r", " ").replace("\n", " ")
        return "\"" + cleaned.replace("\"", "\"\"") + "\""
    }
}
