package com.urgebreaker.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.ui.graphics.asImageBitmap
import com.urgebreaker.model.AppCategory
import com.urgebreaker.model.InstalledAppInfo
import com.urgebreaker.util.SystemSafetyFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.Locale

class AppDiscoveryRepository(
    private val context: Context,
    private val preferencesRepository: PreferencesRepository
) {

    private val packageManager: PackageManager = context.packageManager
    private val _installedAppsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedAppsFlow: StateFlow<List<InstalledAppInfo>> = _installedAppsFlow.asStateFlow()

    private val _isLoadingFlow = MutableStateFlow(false)
    val isLoadingFlow: StateFlow<Boolean> = _isLoadingFlow.asStateFlow()

    // Cache of converted icons to avoid reallocating bitmaps
    private val iconCache = mutableMapOf<String, Bitmap?>()

    suspend fun loadInstalledApps(forceRefresh: Boolean = false) = withContext(Dispatchers.IO) {
        if (!forceRefresh && _installedAppsFlow.value.isNotEmpty()) {
            // Update protection status only
            val protectedPackages = preferencesRepository.getProtectedPackages()
            _installedAppsFlow.value = _installedAppsFlow.value.map { app ->
                app.copy(isProtected = protectedPackages.contains(app.packageName))
            }
            return@withContext
        }

        _isLoadingFlow.value = true

        try {
            val launcherIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }

            val resolveInfoList = packageManager.queryIntentActivities(
                launcherIntent,
                PackageManager.MATCH_ALL
            )

            val protectedPackages = preferencesRepository.getProtectedPackages()
            val appsList = mutableListOf<InstalledAppInfo>()
            val seenPackages = mutableSetOf<String>()

            for (resolveInfo in resolveInfoList) {
                val pkgName = resolveInfo.activityInfo?.packageName ?: continue

                // Avoid duplicates if app has multiple launcher activities
                if (seenPackages.contains(pkgName)) continue

                // Safety checks: exclude Urge Breaker and critical system infrastructure
                if (SystemSafetyFilter.isUrgeBreaker(pkgName)) continue
                if (!SystemSafetyFilter.isSafeToProtect(context, pkgName)) continue

                seenPackages.add(pkgName)

                var appLabel = try {
                    resolveInfo.loadLabel(packageManager).toString()
                } catch (e: Exception) {
                    pkgName
                }
                if (appLabel.isBlank()) appLabel = pkgName

                var appInfo: ApplicationInfo? = null
                try {
                    appInfo = packageManager.getApplicationInfo(pkgName, 0)
                } catch (e: Exception) {
                    // ApplicationInfo might not be retrieved, continue gracefully
                }

                val category = AppCategory.classify(pkgName, appLabel, appInfo)

                // Get or convert icon safely
                val iconBitmap = iconCache.getOrPut(pkgName) {
                    try {
                        val drawable = resolveInfo.loadIcon(packageManager)
                        drawableToBitmap(drawable)
                    } catch (e: Exception) {
                        null
                    }
                }

                val isSystem = appInfo?.let {
                    (it.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                } ?: false

                appsList.add(
                    InstalledAppInfo(
                        packageName = pkgName,
                        appName = appLabel,
                        category = category,
                        iconBitmap = iconBitmap?.asImageBitmap(),
                        isProtected = protectedPackages.contains(pkgName),
                        isSystemApp = isSystem
                    )
                )
            }

            // Sort alphabetically by app name
            appsList.sortBy { it.appName.lowercase(Locale.ROOT) }

            _installedAppsFlow.value = appsList
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            _isLoadingFlow.value = false
        }
    }

    private fun drawableToBitmap(drawable: Drawable, targetSize: Int = 96): Bitmap? {
        return try {
            if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
                return Bitmap.createScaledBitmap(drawable.bitmap, targetSize, targetSize, true)
            }

            val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else targetSize
            val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else targetSize

            val bitmap = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bitmap
        } catch (e: Exception) {
            null
        }
    }

    fun getAppDisplayName(packageName: String): String {
        val cached = _installedAppsFlow.value.find { it.packageName == packageName }
        if (cached != null) return cached.appName

        return try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (e: Exception) {
            when (packageName) {
                "com.instagram.android", "com.instagram.basel" -> "Instagram"
                "com.google.android.youtube" -> "YouTube"
                else -> packageName
            }
        }
    }
}
