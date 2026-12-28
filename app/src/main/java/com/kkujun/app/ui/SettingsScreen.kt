package com.kkujun.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kkujun.app.data.BackupInfo
import com.kkujun.app.data.VersionHistory
import com.kkujun.app.data.formatBackupTime
import com.kkujun.app.data.readAppVersion

@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    backupInfo: BackupInfo,
    archivedCount: Int,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onExportCsv: () -> Unit,
    onOpenReorder: () -> Unit,
    onOpenArchive: () -> Unit
) {
    val context = LocalContext.current
    val version = remember { readAppVersion(context) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                "설정",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp)
            )
        }

        item {
            PixelCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("백업", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (backupInfo.lastBackupMillis > 0L) {
                            "마지막 백업: ${formatBackupTime(backupInfo.lastBackupMillis)}"
                        } else {
                            "마지막 백업: 아직 백업 기록이 없어요"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "습관, 기록, 사진을 파일 하나(zip)로 저장해요. 폰을 바꾸거나 앱을 지우기 전에 꼭 저장해 두세요. " +
                            "저장한 파일은 구글 드라이브나 카카오톡 '나와의 채팅'에 보관하면 안전해요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(onClick = onExportBackup, modifier = Modifier.fillMaxWidth()) {
                        Text("백업 파일 저장")
                    }
                    OutlinedButton(onClick = onImportBackup, modifier = Modifier.fillMaxWidth()) {
                        Text("백업 파일에서 복원")
                    }
                }
            }
        }

        item {
            PixelCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("습관 관리", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = onOpenReorder, modifier = Modifier.fillMaxWidth()) {
                        Text("순서 바꾸기")
                    }
                    OutlinedButton(onClick = onOpenArchive, modifier = Modifier.fillMaxWidth()) {
                        Text(if (archivedCount > 0) "보관함 (${archivedCount}개)" else "보관함")
                    }
                    Text(
                        "보관한 습관은 홈·위젯·알림·통계에서 빠지고 기록은 그대로 남아요. 언제든 되돌릴 수 있어요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            PixelCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("CSV로 내보내기", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "모든 체크인 기록을 엑셀에서 열 수 있는 표로 저장해요. (보기용이라 다시 불러오지 못하고, 백업으로 치지 않아요)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = onExportCsv, modifier = Modifier.fillMaxWidth()) {
                        Text("CSV 저장")
                    }
                }
            }
        }

        item {
            PixelCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("알림 안내", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "알림은 습관을 편집해서 시간을 정하면 켜져요. 이미 체크한 날에는 울리지 않고, " +
                            "알림에서 바로 '완료'를 누를 수도 있어요. 절전 모드에서는 몇 분 늦게 울릴 수 있어요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            PixelCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("버전 정보", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "꾸준 v${version.name} (빌드 ${version.code})",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (version.updatedAtMillis > 0L) {
                        Text(
                            "설치·업데이트: ${formatBackupTime(version.updatedAtMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    VersionHistory.forEach { note ->
                        Text(
                            "v${note.version} · ${note.date}",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                        note.notes.forEach { line ->
                            Text(
                                "· $line",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
