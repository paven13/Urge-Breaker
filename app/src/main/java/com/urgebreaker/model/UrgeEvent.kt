package com.urgebreaker.model

enum class UrgeOutcome {
    RESISTED,
    CONTINUED
}

enum class InterruptionReason {
    INITIAL_LAUNCH,
    PERIODIC_USAGE
}

data class UrgeEvent(
    val id: String,
    val packageName: String,
    val appName: String,
    val timestamp: Long,
    val durationSeconds: Int = 0,
    val outcome: UrgeOutcome? = null,
    val reason: InterruptionReason = InterruptionReason.INITIAL_LAUNCH,
    val targetApp: TargetApp? = TargetApp.fromPackageName(packageName)
) {
    // Secondary constructor for backward compatibility with existing V1 call sites
    constructor(
        id: String,
        targetApp: TargetApp,
        timestamp: Long,
        durationSeconds: Int,
        outcome: UrgeOutcome?,
        reason: InterruptionReason = InterruptionReason.INITIAL_LAUNCH
    ) : this(
        id = id,
        packageName = targetApp.primaryPackage,
        appName = targetApp.displayName,
        timestamp = timestamp,
        durationSeconds = durationSeconds,
        outcome = outcome,
        reason = reason,
        targetApp = targetApp
    )
}
