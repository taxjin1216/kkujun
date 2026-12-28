package com.kkujun.app.ui

import android.app.Application
import android.net.Uri
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.core.app.NotificationManagerCompat
import com.kkujun.app.data.AppDatabase
import com.kkujun.app.data.AppPrefs
import com.kkujun.app.data.BackupInfo
import com.kkujun.app.data.BackupPreview
import com.kkujun.app.data.readAppVersion
import com.kkujun.app.data.BackupManager
import com.kkujun.app.data.CheckIn
import com.kkujun.app.data.Habit
import com.kkujun.app.data.HabitForm
import com.kkujun.app.data.HabitRepository
import com.kkujun.app.data.withForm
import com.kkujun.app.notify.ReminderScheduler
import com.kkujun.app.widget.HabitWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val appContext = app.applicationContext
    private val db = AppDatabase.get(appContext)
    private val repo = HabitRepository(db)
    private val backup = BackupManager(db)
    private val prefs = AppPrefs(appContext)

    private val _backupInfo = MutableStateFlow(BackupInfo())
    /** 마지막 백업 날짜 등 (설정 화면 표시와 홈 안내 배너에 써요) */
    val backupInfo: StateFlow<BackupInfo> = _backupInfo

    private val _updateNotice = MutableStateFlow<String?>(null)
    /** 앱이 업데이트된 직후 한 번 보여줄 안내 문구 */
    val updateNotice: StateFlow<String?> = _updateNotice

    init {
        prefs.ensureFirstRun(LocalDate.now().toEpochDay())
        _backupInfo.value = prefs.read()

        val version = readAppVersion(appContext)
        val seen = prefs.lastSeenBuild()
        if (seen != 0 && seen != version.code) {
            _updateNotice.value = "꾸준 v${version.name} (빌드 ${version.code})로 업데이트됐어요"
        }
        prefs.setLastSeenBuild(version.code)
    }

    fun clearUpdateNotice() {
        _updateNotice.value = null
    }

    /** 아직 DB를 읽지 못했으면 null */
    val habits: StateFlow<List<Habit>?> =
        repo.observeHabits().stateIn<List<Habit>?>(viewModelScope, SharingStarted.Eagerly, null)

    val checkIns: StateFlow<List<CheckIn>> =
        repo.observeCheckIns().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** 보관한 습관들 (보관함 화면용) */
    val archivedHabits: StateFlow<List<Habit>> =
        repo.observeArchivedHabits().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** 데이터를 바꾼 뒤 위젯과 알림 예약을 함께 갱신해요. */
    private fun launchAndRefresh(block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            HabitWidget().updateAll(appContext)
            ReminderScheduler.scheduleAll(appContext)
        }
    }

    /** 앱을 열 때마다 호출: 날짜가 바뀐 위젯과 알림 예약을 맞춰 둬요. */
    fun refreshWidget() {
        viewModelScope.launch {
            HabitWidget().updateAll(appContext)
            ReminderScheduler.ensureChannel(appContext)
            ReminderScheduler.scheduleAll(appContext)
        }
    }

    fun addHabit(form: HabitForm, today: Long) =
        launchAndRefresh { repo.addHabit(form, today) }

    fun updateHabit(habit: Habit, form: HabitForm) =
        launchAndRefresh { repo.updateHabit(habit.withForm(form)) }

    fun deleteHabit(id: Long) = launchAndRefresh {
        ReminderScheduler.cancel(appContext, id)
        repo.deleteHabit(id)
    }

    /** 보관: 이미 예약된 알림과 떠 있는 알림을 끄고, 기록은 그대로 둬요. */
    fun archiveHabit(id: Long) = launchAndRefresh {
        ReminderScheduler.cancel(appContext, id)
        NotificationManagerCompat.from(appContext).cancel(id.toInt())
        repo.archiveHabit(id)
    }

    /** 보관 해제: 알림은 launchAndRefresh의 scheduleAll이 다시 예약해요. */
    fun restoreHabit(id: Long) = launchAndRefresh { repo.restoreHabit(id) }

    fun moveHabit(id: Long, up: Boolean, sameTimeOfDay: Boolean) =
        launchAndRefresh { repo.moveHabit(id, up, sameTimeOfDay) }

    fun saveCheckIn(checkIn: CheckIn) = launchAndRefresh { repo.saveCheckIn(checkIn) }

    fun deleteCheckIn(habitId: Long, day: Long) =
        launchAndRefresh { repo.deleteCheckIn(habitId, day) }

    /** 한 번 눌러 체크. 편집 창이 필요한 경우(메모·건너뜀 등)에는 onNeedEditor를 호출해요. */
    fun quickToggle(habitId: Long, day: Long, onNeedEditor: () -> Unit) {
        viewModelScope.launch {
            if (repo.quickToggle(habitId, day)) {
                HabitWidget().updateAll(appContext)
            } else {
                onNeedEditor()
            }
        }
    }

    suspend fun savePhoto(uri: Uri): String? = repo.savePhoto(appContext, uri)

    fun discardPhoto(path: String) = repo.deleteFile(path)

    // ---------- 백업 ----------

    /** 파일 저장에 성공했을 때만 "마지막 백업" 날짜를 바꿔요. */
    fun exportBackup(uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = backup.exportBackup(appContext, uri)
            if (ok) {
                prefs.setLastBackup(System.currentTimeMillis())
                _backupInfo.value = prefs.read()
            }
            onResult(ok)
        }
    }

    /** 홈 안내 배너의 "나중에" */
    fun snoozeBackupBanner(today: Long) {
        prefs.setSnoozeUntil(today + BackupInfo.SNOOZE_DAYS)
        _backupInfo.value = prefs.read()
    }

    fun previewBackup(uri: Uri, onResult: (BackupPreview?) -> Unit) {
        viewModelScope.launch { onResult(backup.preview(appContext, uri)) }
    }

    fun importBackup(uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = backup.importBackup(appContext, uri)
            if (ok) {
                HabitWidget().updateAll(appContext)
                ReminderScheduler.scheduleAll(appContext)
            }
            onResult(ok)
        }
    }

    fun exportCsv(uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(backup.exportCsv(appContext, uri)) }
    }
}
