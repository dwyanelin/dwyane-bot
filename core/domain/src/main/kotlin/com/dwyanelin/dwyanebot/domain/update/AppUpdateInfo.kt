package com.dwyanelin.dwyanebot.domain.update

data class AppUpdateInfo(
    val latestVersion: String,
    val releaseNotes: String = "",
    val apkDownloadUrl: String = "",
    val isNewerThanCurrent: Boolean = true
)
