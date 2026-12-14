package com.dwyanelin.dwyanebot.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.dwyanelin.dwyanebot.domain.update.AppUpdateChecker
import com.dwyanelin.dwyanebot.domain.update.AppUpdateInfo
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object AppUpdateManager {

    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/dwyanelin/dwyane-bot/releases/latest"
    private const val LATEST_RELEASE_WEB =
        "https://github.com/dwyanelin/dwyane-bot/releases/latest"

    suspend fun checkLatestRelease(currentVersion: String): AppUpdateInfo? = withContext(Dispatchers.IO) {
        checkViaGitHubApi(currentVersion) ?: checkViaRedirectFallback(currentVersion)
    }

    private fun checkViaGitHubApi(currentVersion: String): AppUpdateInfo? {
        return runCatching {
            val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 6_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "DwyaneBot-Android/$currentVersion")
            }
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            AppUpdateChecker.parseGitHubReleaseJson(body, currentVersion)
        }.getOrNull()
    }

    private fun checkViaRedirectFallback(currentVersion: String): AppUpdateInfo? {
        return runCatching {
            val conn = (URL(LATEST_RELEASE_WEB).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                instanceFollowRedirects = false
                connectTimeout = 6_000
                readTimeout = 6_000
                setRequestProperty("User-Agent", "DwyaneBot-Android/$currentVersion")
            }
            val location = conn.getHeaderField("Location").orEmpty()
            AppUpdateChecker.parseRedirectLocationUrl(location, currentVersion)
        }.getOrNull()
    }

    suspend fun downloadApkToCache(context: Context, downloadUrl: String, onProgress: (Int) -> Unit): File? = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val targetFile = File(updatesDir, "dwyane-bot-update.apk")
            if (targetFile.exists()) {
                targetFile.delete()
            }

            val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", "DwyaneBot-Android")
            }
            if (conn.responseCode !in 200..299) return@withContext null

            val totalBytes = conn.contentLengthLong
            var downloadedBytes = 0L
            conn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(8_192)
                    var read = input.read(buffer)
                    while (read != -1) {
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0L) {
                            val pct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(
                                0,
                                100
                            )
                            onProgress(pct)
                        }
                        read = input.read(buffer)
                    }
                }
            }
            onProgress(100)
            targetFile
        }.getOrNull()
    }

    fun installDownloadedApk(context: Context, apkFile: File): Boolean {
        val appContext = context.applicationContext
        if (!appContext.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${appContext.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { appContext.startActivity(permIntent) }
            return false
        }

        val uri = FileProvider.getUriForFile(
            appContext,
            "${appContext.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(installIntent)
            true
        }.getOrDefault(false)
    }
}
