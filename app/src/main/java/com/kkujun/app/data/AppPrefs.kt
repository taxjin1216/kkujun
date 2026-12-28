package com.kkujun.app.data

import android.content.Context
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 백업 안내에 쓰는 값들 (습관 데이터와 따로, 간단한 설정 저장소에 둬요) */
data class BackupInfo(
    /** 백업 파일 저장에 성공한 마지막 시각(밀리초). 0이면 한 번도 없음 */
    val lastBackupMillis: Long = 0L,
    /** 이 안내 기능이 처음 켜진 날 (백업한 적이 없을 때의 기준일) */
    val firstRunEpochDay: Long = 0L,
    /** 이 날짜가 되기 전까지는 안내 배너를 숨겨요 */
    val snoozeUntilEpochDay: Long = 0L
) {
    /** 기준일: 마지막 백업일, 없으면 처음 쓴 날 */
    fun baseEpochDay(): Long =
        if (lastBackupMillis > 0L) {
            Instant.ofEpochMilli(lastBackupMillis).atZone(ZoneId.systemDefault())
                .toLocalDate().toEpochDay()
        } else {
            firstRunEpochDay
        }

    fun daysSince(today: Long): Int =
        if (firstRunEpochDay == 0L && lastBackupMillis == 0L) 0
        else (today - baseEpochDay()).toInt().coerceAtLeast(0)

    /** 30일이 지났고, "나중에"로 미룬 기간도 끝났을 때만 true */
    fun shouldNag(today: Long): Boolean =
        daysSince(today) >= NAG_AFTER_DAYS && today >= snoozeUntilEpochDay

    companion object {
        const val NAG_AFTER_DAYS = 30
        const val SNOOZE_DAYS = 3
    }
}

private val backupTimeFormat = DateTimeFormatter.ofPattern("yyyy년 M월 d일 HH:mm", Locale.KOREAN)

fun formatBackupTime(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(backupTimeFormat)

class AppPrefs(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("kkujun_prefs", Context.MODE_PRIVATE)

    fun read(): BackupInfo = BackupInfo(
        lastBackupMillis = prefs.getLong(KEY_LAST_BACKUP, 0L),
        firstRunEpochDay = prefs.getLong(KEY_FIRST_RUN, 0L),
        snoozeUntilEpochDay = prefs.getLong(KEY_SNOOZE_UNTIL, 0L)
    )

    /** 처음 한 번만 오늘 날짜를 저장해요. */
    fun ensureFirstRun(today: Long) {
        if (prefs.getLong(KEY_FIRST_RUN, 0L) == 0L) {
            prefs.edit().putLong(KEY_FIRST_RUN, today).apply()
        }
    }

    /** 백업 파일 저장에 성공했을 때만 호출해요. 안내 미루기도 함께 풀어요. */
    fun setLastBackup(millis: Long) {
        prefs.edit().putLong(KEY_LAST_BACKUP, millis).putLong(KEY_SNOOZE_UNTIL, 0L).apply()
    }

    /** 마지막으로 실행했을 때의 빌드 번호 (업데이트 직후인지 알아보는 용도). 처음이면 0 */
    fun lastSeenBuild(): Int = prefs.getInt(KEY_LAST_BUILD, 0)

    fun setLastSeenBuild(code: Int) {
        prefs.edit().putInt(KEY_LAST_BUILD, code).apply()
    }

    fun setSnoozeUntil(epochDay: Long) {
        prefs.edit().putLong(KEY_SNOOZE_UNTIL, epochDay).apply()
    }

    private companion object {
        const val KEY_LAST_BACKUP = "lastBackupMillis"
        const val KEY_FIRST_RUN = "firstRunEpochDay"
        const val KEY_SNOOZE_UNTIL = "backupSnoozeUntil"
        const val KEY_LAST_BUILD = "lastSeenBuild"
    }
}
