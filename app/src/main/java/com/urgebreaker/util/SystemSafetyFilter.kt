package com.urgebreaker.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

object SystemSafetyFilter {

    private const val URGE_BREAKER_PACKAGE = "com.urgebreaker"

    private val CRITICAL_PACKAGES = setOf(
        "com.android.settings",
        "com.google.android.settings",
        "com.vivo.settings",
        "com.samsung.android.settings",
        "com.coloros.settings",
        "com.miui.securitycenter",
        "com.android.systemui",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.android.emergency",
        "com.google.android.apps.safetyhub",
        "com.android.phone",
        "com.android.server.telecom",
        "com.google.android.dialer",
        "com.android.dialer",
        "com.samsung.android.dialer",
        "com.vivo.dialer"
    )

    fun isUrgeBreaker(packageName: String): Boolean {
        return packageName.equals(URGE_BREAKER_PACKAGE, ignoreCase = true)
    }

    /**
     * Checks if a package is critical system infrastructure that must NEVER be intercepted
     * to avoid locking the user out of calls, emergency services, settings, or home launcher.
     */
    fun isCriticalSystemPackage(context: Context, packageName: String): Boolean {
        if (isUrgeBreaker(packageName)) return true

        val pkg = packageName.lowercase()

        // 1. Direct match with known critical system packages
        if (CRITICAL_PACKAGES.contains(pkg)) return true

        // 2. Telephony, emergency, dialer keywords
        if (pkg.contains("emergency") || pkg.contains("telecom") || pkg.contains("telephony") ||
            pkg.contains("incallui") || pkg.endsWith(".dialer")
        ) {
            return true
        }

        // 3. Permission controller and system package installer
        if (pkg.contains("permissioncontroller") || pkg.contains("packageinstaller")) {
            return true
        }

        // 4. Input Method Editors (Keyboards)
        if (pkg.contains("inputmethod") || pkg.contains("latin") || pkg.contains("keyboard") ||
            pkg == "com.google.android.inputmethod.latin"
        ) {
            return true
        }

        // 5. Default Home Launcher
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
            }
            val defaultLauncher = context.packageManager.resolveActivity(
                homeIntent,
                PackageManager.MATCH_DEFAULT_ONLY
            )?.activityInfo?.packageName

            if (defaultLauncher != null && defaultLauncher.equals(packageName, ignoreCase = true)) {
                return true
            }
        } catch (e: Exception) {
            // Ignore error
        }

        return false
    }

    /**
     * Returns true if the package is safe to display in the Distraction Manager and protect.
     */
    fun isSafeToProtect(context: Context, packageName: String): Boolean {
        return !isCriticalSystemPackage(context, packageName)
    }
}
