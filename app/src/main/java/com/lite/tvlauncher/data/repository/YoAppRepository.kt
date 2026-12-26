package com.lite.tvlauncher.data.repository

import android.content.Context
import android.content.Intent
import com.lite.tvlauncher.data.model.AppItem

class AppRepository(private val context: Context) {

    private val pm = context.packageManager

    fun getAllApps(
        favoritePackages: Set<String> = emptySet(),
        hiddenPackages: Set<String> = emptySet(),
        includeHidden: Boolean = false
    ): List<AppItem> {
        val result = linkedMapOf<String, AppItem>()

        // 1. Aplikasi TV (Leanback)
        val tvIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
        }
        pm.queryIntentActivities(tvIntent, 0).forEach { info ->
            val pkg = info.activityInfo.packageName
            if (pkg == context.packageName) return@forEach
            val hidden = pkg in hiddenPackages
            if (hidden && !includeHidden) return@forEach
            val fav = pkg in favoritePackages
            result[pkg] = AppItem(
                packageName = pkg,
                label = info.loadLabel(pm).toString(),
                category = if (fav) "Favorit • TV" else "Aplikasi TV",
                icon = runCatching { info.loadIcon(pm) }.getOrNull(),
                banner = runCatching {
                    info.activityInfo.loadBanner(pm) ?: pm.getApplicationBanner(pkg)
                }.getOrNull(),
                isFavorite = fav,
                isHidden = hidden,
                isLeanback = true
            )
        }

        // 2. Aplikasi sideloaded (non-Leanback)
        val mobileIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        pm.queryIntentActivities(mobileIntent, 0).forEach { info ->
            val pkg = info.activityInfo.packageName
            if (pkg == context.packageName || pkg in result) return@forEach
            val hidden = pkg in hiddenPackages
            if (hidden && !includeHidden) return@forEach
            val fav = pkg in favoritePackages
            result[pkg] = AppItem(
                packageName = pkg,
                label = info.loadLabel(pm).toString(),
                category = if (fav) "Favorit • Sideload" else "Sideloaded",
                icon = runCatching { info.loadIcon(pm) }.getOrNull(),
                banner = null,
                isFavorite = fav,
                isHidden = hidden,
                isLeanback = false
            )
        }

        return result.values.sortedWith(
            compareByDescending<AppItem> { it.isFavorite }
                .thenBy { it.label.lowercase() }
        )
    }

    fun getLaunchIntent(packageName: String): Intent? {
        return pm.getLeanbackLaunchIntentForPackage(packageName)
            ?: pm.getLaunchIntentForPackage(packageName)
    }
}
