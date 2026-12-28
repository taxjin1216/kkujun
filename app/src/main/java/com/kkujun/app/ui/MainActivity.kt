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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.LaunchedEffect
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
import com.kkujun.app.data.BackupPreview
import com.kkujun.app.data.Habit
import com.kkujun.app.data.formatBackupTime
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
    val archived by vm.archivedHabits.collectAsState()
    val backupInfo by vm.backupInfo.collectAsState()

    var today by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var detailId by rememberSaveable { mutableStateOf<Long?>(null) }
    var habitDialog by remember { mutableStateOf<HabitDialogState?>(null) }
    var editor by remember { mutableStateOf<EditorTarget?>(null) }
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }
    var restorePreview by remember { mutableStateOf<BackupPreview?>(null) }
    var restoreChecked by remember { mutableStateOf(false) }
    // 0 = 없음, 1 = 순서 바꾸기, 2 = 보관함
    var subScreen by rememberSaveable { mutableIntStateOf(0) }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    }

    // 업데이트 직후 한 번만 버전을 알려줘요.
    val updateNotice by vm.updateNotice.collectAsState()
    LaunchedEffect(updateNotice) {
        updateNotice?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG).show()
            vm.clearUpdateNotice()
        }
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
        if (uri != null) {
            pendingRestore = uri
            restorePreview = null
            restoreChecked = false
            // 복원하기 전에 파일 안을 먼저 살펴봐요 (아무것도 바꾸지 않아요)
            vm.previewBackup(uri) { preview ->
                if (pendingRestore == uri) {
                    restorePreview = preview
                    restoreChecked = true
                }
            }
        }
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

    // 보관한 습관의 기록은 통계·기록 모아보기에서 빠져요 (삭제되는 건 아니에요)
    val activeCheckIns = remember(habits, checkIns) {
        val ids = habits.map { it.id }.toSet()
        checkIns.filter { it.habitId in ids }
    }
    val backupNag = if (backupInfo.shouldNag(today)) {
        BackupNag(
            days = backupInfo.daysSince(today),
            never = backupInfo.lastBackupMillis == 0L
        )
    } else {
        null
    }

    val detailHabit = detailId?.let { id -> habits.firstOrNull { it.id == id } }
    val categories = habits.map { it.category }.filter { it.isNotBlank() }.distinct()

    BackHandler(enabled = detailHabit != null) { detailId = null }
    BackHandler(enabled = detailHabit == null && subScreen != 0) { subScreen = 0 }

    if (detailHabit != null) {
        DetailScreen(
            habit = detailHabit,
            checkIns = checkIns.filter { it.habitId == detailHabit.id },
            today = today,
            onBack = { detailId = null },
            onEdit = { habitDialog = HabitDialogState(detailHabit) },
            onDay = { day -> editor = EditorTarget(detailHabit, day) }
        )
    } else if (subScreen == 1) {
        ReorderScreen(
            habits = habits,
            onBack = { subScreen = 0 },
            onMove = { id, up, sameTime -> vm.moveHabit(id, up, sameTime) }
        )
    } else if (subScreen == 2) {
        ArchiveScreen(
            archived = archived,
            onBack = { subScreen = 0 },
            onRestore = { habit ->
                vm.restoreHabit(habit.id)
                toast("'${habit.name}' 습관을 복원했어요")
            },
            onDelete = { habit -> vm.deleteHabit(habit.id) }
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
                    checkIns = activeCheckIns,
                    today = today,
                    contentPadding = padding,
                    backupNag = backupNag,
                    onOpen = { habit -> detailId = habit.id },
                    onToggle = { habit ->
                        vm.quickToggle(habit.id, today) {
                            editor = EditorTarget(habit, today)
                        }
                    },
                    onBackupOpen = { tab = 3 },
                    onBackupLater = { vm.snoozeBackupBanner(today) },
                    onReorder = { subScreen = 1 }
                )
                1 -> StatsScreen(
                    habits = habits,
                    checkIns = activeCheckIns,
                    today = today,
                    contentPadding = padding
                )
                2 -> JournalScreen(
                    habits = habits,
                    checkIns = activeCheckIns,
                    contentPadding = padding,
                    onOpen = { habit, day -> editor = EditorTarget(habit, day) }
                )
                else -> SettingsScreen(
                    contentPadding = padding,
                    backupInfo = backupInfo,
                    archivedCount = archived.size,
                    onOpenReorder = { subScreen = 1 },
                    onOpenArchive = { subScreen = 2 },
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
            onArchive = if (target == null) {
                null
            } else {
                {
                    vm.archiveHabit(target.id)
                    habitDialog = null
                    detailId = null
                    toast("보관했어요. 설정 > 보관함에서 되돌릴 수 있어요")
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
        val preview = restorePreview
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = {
                Text(
                    if (restoreChecked && preview == null) "복원할 수 없는 파일이에요"
                    else "백업에서 복원할까요?"
                )
            },
            text = {
                if (!restoreChecked) {
                    Text("백업 파일을 확인하는 중이에요…")
                } else if (preview == null) {
                    Text("꾸준에서 저장한 백업 파일(zip)이 아니거나 파일이 손상됐어요. 지금 기록은 그대로예요.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("백업 파일에 들어 있는 내용", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "· 습관 ${preview.habitCount}개" +
                                if (preview.archivedCount > 0) " (보관 중 ${preview.archivedCount}개 포함)" else ""
                        )
                        Text("· 체크인 기록 ${preview.checkInCount}개")
                        Text("· 사진 ${preview.photoCount}장")
                        if (preview.exportedAtMillis > 0L) {
                            Text("· 저장한 날짜: ${formatBackupTime(preview.exportedAtMillis)}")
                        }
                        Text(
                            "지금 앱에는 습관 ${preview.currentHabitCount}개, 체크인 기록 " +
                                "${preview.currentCheckInCount}개가 있어요. 복원하면 지금 내용은 모두 지워지고 " +
                                "위 내용으로 바뀌어요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                if (preview != null) {
                    TextButton(onClick = {
                        pendingRestore = null
                        detailId = null
                        subScreen = 0
                        vm.importBackup(uri) { ok ->
                            toast(if (ok) "복원했어요" else "복원에 실패했어요. 기존 기록은 그대로예요")
                        }
                    }) { Text("복원") }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestore = null }) {
                    Text(if (restoreChecked && preview == null) "닫기" else "취소")
                }
            }
        )
    }
}
