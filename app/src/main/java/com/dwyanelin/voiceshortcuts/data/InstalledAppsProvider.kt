package com.dwyanelin.voiceshortcuts.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.dwyanelin.voiceshortcuts.domain.model.InstalledAppInfo
import com.dwyanelin.voiceshortcuts.domain.nlu.AppAliasCatalog

class InstalledAppsProvider(context: Context) {

    private val appContext: Context = context.applicationContext

    fun queryInstalledApps(): List<InstalledAppInfo> {
        return runCatching {
            val pm = appContext.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    mainIntent,
                    PackageManager.ResolveInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }

            val discovered = resolveInfos.mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == appContext.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.isEmpty()) return@mapNotNull null
                InstalledAppInfo(appName = label, packageName = pkg)
            }.distinctBy { it.packageName }

            AppAliasCatalog.mergeCatalogWithInstalled(discovered)
                .sortedBy { it.appName.lowercase() }
        }.getOrElse {
            AppAliasCatalog.builtInApps
        }
    }
}
