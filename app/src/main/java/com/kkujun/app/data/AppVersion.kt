package com.kkujun.app.data

import android.content.Context

/** 지금 설치된 앱의 버전 정보 */
data class AppVersion(
    /** 사람이 보는 버전 (예: 1.5) */
    val name: String,
    /** 빌드 번호. 새로 빌드할 때마다 커져요 */
    val code: Int,
    /** 마지막으로 설치·업데이트한 시각(밀리초) */
    val updatedAtMillis: Long
)

@Suppress("DEPRECATION")
fun readAppVersion(context: Context): AppVersion =
    try {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        AppVersion(
            name = info.versionName ?: "?",
            code = info.versionCode,
            updatedAtMillis = info.lastUpdateTime
        )
    } catch (e: Exception) {
        AppVersion("?", 0, 0L)
    }

/** 버전별 바뀐 점 (설정 화면에 최근 것만 보여줘요) */
data class VersionNote(val version: String, val date: String, val notes: List<String>)

val VersionHistory = listOf(
    VersionNote(
        "1.6", "2026-12-28",
        listOf("위젯 디자인을 앱과 같은 도트 스타일로 변경 (아이콘 타일, 두꺼운 테두리, 연속일수 표시)")
    ),
    VersionNote(
        "1.5", "2026-12-28",
        listOf(
            "마지막 백업 날짜 표시, 30일이 지나면 홈에 백업 안내",
            "습관 보관함, 순서 바꾸기, 편집창 '고급 설정' 접기",
            "백업 복원 전에 파일 내용 미리보기",
            "위젯과 앱이 바로 맞춰지도록 개선",
            "설정에 버전 표시, 업데이트 직후 알림"
        )
    ),
    VersionNote(
        "1.4", "2026-12-27",
        listOf("습관 점수, 수치 목표값(이상·이하), 긴 기간 흐름 그래프")
    ),
    VersionNote(
        "1.3", "2026-12-27",
        listOf("수치 기록, 기록 모아보기·검색, 시간대별 묶기, 기간 습관, 서명 고정")
    )
)
