package com.urgebreaker.model

enum class TargetApp(
    val primaryPackage: String,
    val displayName: String,
    val defaultEstimatedMinutesPerUrge: Int = 15
) {
    INSTAGRAM("com.instagram.android", "Instagram", 15),
    YOUTUBE("com.google.android.youtube", "YouTube", 20);

    companion object {
        fun fromPackageName(pkg: String): TargetApp? {
            return when {
                pkg == "com.instagram.android" || pkg == "com.instagram.basel" -> INSTAGRAM
                pkg == "com.google.android.youtube" -> YOUTUBE
                else -> null
            }
        }

        fun isMonitored(pkg: String): Boolean = fromPackageName(pkg) != null
    }
}
