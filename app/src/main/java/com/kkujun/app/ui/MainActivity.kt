package com.kkujun.app.ui

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kkujun.app.data.Habit
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KkujunTheme {
                KkujunApp()
            }
        }
    }
}

private data class HabitDialogState(val habit: Habit?)

private data class EditorTarget(val habit: Habit, val day: Long)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KkujunApp(vm: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val habitsOrNull by vm.habits.collectAsState()
    val checkIns by vm.checkIns.collectAsState()

    var today by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var detailId by rememberSaveable { mutableStateOf<Long?>(null) }
    var habitDialog by remember { mutableStateOf<HabitDialogState?>(null) }
    var editor by remember { mutableStateOf<EditorTarget?>(null) }
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    // 백업·복원·CSV는 파일 선택 화면을 거쳐요.
    val backupSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            vm.exportBackup(uri) { ok ->
                toast(if (ok) "백업 파일을 저장했어요" else "백업에 실패했어요")
            }
        }
    }
    val backupPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingRestore = uri
    }
    val csvSaver = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            vm.exportCsv(uri) { ok ->
                toast(if (ok) "CSV 파일을 저장했어요" else "CSV 저장에 실패했어요")
            }
        }
    }

    // 앱으로 돌아올 때마다 날짜를 새로 읽고 위젯·알림 예약도 맞춰요 (자정이 지났을 수 있으니까요).
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        today = LocalDate.now().toEpochDay()
        vm.refreshWidget()
    }

    val habits = habitsOrNull
    if (habits == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
        return
    }

    val detailHabit = detailId?.let { id -> habits.firstOrNull { it.id == id } }
    val categories = habits.map { it.category }.filter { it.isNotBlank() }.distinct()

    BackHandler(enabled = detailHabit != null) { detailId = null }

    if (detailHabit != null) {
        DetailScreen(
            habit = detailHabit,
            checkIns = checkIns.filter { it.habitId == detailHabit.id },
            today = today,
            onBack = { detailId = null },
            onEdit = { habitDialog = HabitDialogState(detailHabit) },
            onDay = { day -> editor = EditorTarget(detailHabit, day) }
        )
    } else {
        Scaffold(
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NavigationBarItem(
                        selected = tab == 0,
                        onClick = { tab = 0 },
                        icon = { Text("🏠", fontSize = 20.sp) },
                        label = { Text("오늘") }
                    )
                    NavigationBarItem(
                        selected = tab == 1,
                        onClick = { tab = 1 },
                        icon = { Text("📊", fontSize = 20.sp) },
                        label = { Text("통계") }
                    )
                    NavigationBarItem(
                        selected = tab == 2,
                        onClick = { tab = 2 },
                        icon = { Text("📝", fontSize = 20.sp) },
                        label = { Text("기록") }
                    )
                    NavigationBarItem(
                        selected = tab == 3,
                        onClick = { tab = 3 },
                        icon = { Text("⚙️", fontSize = 20.sp) },
                        label = { Text("설정") }
                    )
                }
            },
            floatingActionButton = {
                if (tab == 0) {
                    FloatingActionButton(
                        onClick = { habitDialog = HabitDialogState(null) },
                        shape = RoundedCornerShape(4.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Text("＋", fontSize = 26.sp)
                    }
                }
            }
        ) { padding ->
            when (tab) {
                0 -> HomeScreen(
                    habits = habits,
                    checkIns = checkIns,
                    today = today,
                    contentPadding = padding,
                    onOpen = { habit -> detailId = habit.id },
                    onToggle = { habit ->
                        vm.quickToggle(habit.id, today) {
                            editor = EditorTarget(habit, today)
                        }
                    }
                )
                1 -> StatsScreen(
                    habits = habits,
                    checkIns = checkIns,
                    today = today,
                    contentPadding = padding
                )
                2 -> JournalScreen(
                    habits = habits,
                    checkIns = checkIns,
                    contentPadding = padding,
                    onOpen = { habit, day -> editor = EditorTarget(habit, day) }
                )
                else -> SettingsScreen(
                    contentPadding = padding,
                    onExportBackup = { backupSaver.launch("kkujun-backup-${LocalDate.now()}.zip") },
                    onImportBackup = { backupPicker.launch(arrayOf("*/*")) },
                    onExportCsv = { csvSaver.launch("kkujun-checkins-${LocalDate.now()}.csv") }
                )
            }
        }
    }

    habitDialog?.let { state ->
        val target = state.habit
        HabitDialog(
            habit = target,
            categories = categories,
            onSave = { form ->
                if (target == null) {
                    vm.addHabit(form, today)
                } else {
                    vm.updateHabit(target, form)
                }
                habitDialog = null
            },
            onDelete = if (target == null) {
                null
            } else {
                {
                    vm.deleteHabit(target.id)
                    habitDialog = null
                    detailId = null
                }
            },
            onDismiss = { habitDialog = null }
        )
    }

    editor?.let { target ->
        val existing = checkIns.firstOrNull {
            it.habitId == target.habit.id && it.epochDay == target.day
        }
        CheckInDialog(
            habit = target.habit,
            day = target.day,
            existing = existing,
            onSave = { checkIn ->
                vm.saveCheckIn(checkIn)
                editor = null
            },
            onDelete = {
                vm.deleteCheckIn(target.habit.id, target.day)
                editor = null
            },
            onDismiss = { editor = null },
            savePhoto = { uri -> vm.savePhoto(uri) },
            discardPhoto = { path -> vm.discardPhoto(path) }
        )
    }

    pendingRestore?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("백업에서 복원할까요?") },
            text = { Text("지금 앱에 있는 모든 습관과 기록이 지워지고, 백업 파일의 내용으로 바뀌어요.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestore = null
                    detailId = null
                    vm.importBackup(uri) { ok ->
                        toast(if (ok) "복원했어요" else "복원에 실패했어요. 기존 기록은 그대로예요")
                    }
                }) { Text("복원") }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) { Text("취소") }
            }
        )
    }
}
