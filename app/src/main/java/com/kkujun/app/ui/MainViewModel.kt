package com.kkujun.app.ui

import android.app.Application
import android.net.Uri
import androidx.glance.appwidget.updateAll
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kkujun.app.data.AppDatabase
import com.kkujun.app.data.BackupManager
import com.kkujun.app.data.CheckIn
import com.kkujun.app.data.Habit
import com.kkujun.app.data.HabitForm
import com.kkujun.app.data.HabitRepository
import com.kkujun.app.data.withForm
import com.kkujun.app.notify.ReminderScheduler
import com.kkujun.app.widget.HabitWidget
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val appContext = app.applicationContext
    private val db = AppDatabase.get(appContext)
    private val repo = HabitRepository(db)
    private val backup = BackupManager(db)

    /** 아직 DB를 읽지 못했으면 null */
    val habits: StateFlow<List<Habit>?> =
        repo.observeHabits().stateIn<List<Habit>?>(viewModelScope, SharingStarted.Eagerly, null)

    val checkIns: StateFlow<List<CheckIn>> =
        repo.observeCheckIns().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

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

    fun exportBackup(uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(backup.exportBackup(appContext, uri)) }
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
