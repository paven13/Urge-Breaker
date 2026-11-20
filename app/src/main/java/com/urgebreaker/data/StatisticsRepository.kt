package com.urgebreaker.data

import android.content.Context
import com.urgebreaker.model.InterruptionReason
import com.urgebreaker.model.TargetApp
import com.urgebreaker.model.UrgeEvent
import com.urgebreaker.model.UrgeOutcome
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class StatisticsSummary(
    val totalIntercepted: Int = 0,
    val resistedCount: Int = 0,
    val continuedCount: Int = 0,
    val estimatedMinutesSaved: Int = 0,
    val recentEvents: List<UrgeEvent> = emptyList()
)

class StatisticsRepository(private val context: Context) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val statsFile: File = File(context.filesDir, "urge_statistics.json")
    private val mutex = Mutex()

    private val _summaryFlow = MutableStateFlow(StatisticsSummary())
    val summaryFlow: StateFlow<StatisticsSummary> = _summaryFlow.asStateFlow()

    init {
        scope.launch {
            loadFromDisk()
        }
    }

    private suspend fun loadFromDisk() = mutex.withLock {
        if (!statsFile.exists()) {
            _summaryFlow.value = StatisticsSummary()
            return@withLock
        }

        try {
            val content = statsFile.readText()
            val json = JSONObject(content)
            val eventsArray = json.optJSONArray("events") ?: JSONArray()
            val events = mutableListOf<UrgeEvent>()

            for (i in 0 until eventsArray.length()) {
                val item = eventsArray.getJSONObject(i)
                val appStr = item.optString("targetApp")
                val legacyTargetApp = try {
                    if (appStr.isNotEmpty()) TargetApp.valueOf(appStr) else null
                } catch (e: Exception) {
                    null
                }

                val packageName = item.optString(
                    "packageName",
                    legacyTargetApp?.primaryPackage ?: "com.instagram.android"
                )
                val appName = item.optString(
                    "appName",
                    legacyTargetApp?.displayName ?: packageName
                )

                val outcomeStr = item.optString("outcome")
                val outcome = try {
                    UrgeOutcome.valueOf(outcomeStr)
                } catch (e: Exception) {
                    UrgeOutcome.RESISTED
                }

                val reasonStr = item.optString("reason", InterruptionReason.INITIAL_LAUNCH.name)
                val reason = try {
                    InterruptionReason.valueOf(reasonStr)
                } catch (e: Exception) {
                    InterruptionReason.INITIAL_LAUNCH
                }

                events.add(
                    UrgeEvent(
                        id = item.optString("id", UUID.randomUUID().toString()),
                        packageName = packageName,
                        appName = appName,
                        timestamp = item.optLong("timestamp", System.currentTimeMillis()),
                        durationSeconds = item.optInt("durationSeconds", 60),
                        outcome = outcome,
                        reason = reason
                    )
                )
            }

            val sortedEvents = events.sortedByDescending { it.timestamp }
            val resisted = sortedEvents.count { it.outcome == UrgeOutcome.RESISTED }
            val continued = sortedEvents.count { it.outcome == UrgeOutcome.CONTINUED }
            val total = sortedEvents.size

            var minutesSaved = 0
            for (ev in sortedEvents) {
                if (ev.outcome == UrgeOutcome.RESISTED) {
                    val defaultMinutes = ev.targetApp?.defaultEstimatedMinutesPerUrge ?: 15
                    minutesSaved += defaultMinutes
                }
            }

            _summaryFlow.value = StatisticsSummary(
                totalIntercepted = total,
                resistedCount = resisted,
                continuedCount = continued,
                estimatedMinutesSaved = minutesSaved,
                recentEvents = sortedEvents
            )
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    suspend fun recordEvent(
        packageName: String,
        appName: String,
        durationSeconds: Int,
        outcome: UrgeOutcome,
        reason: InterruptionReason = InterruptionReason.INITIAL_LAUNCH
    ): UrgeEvent = mutex.withLock {
        val event = UrgeEvent(
            id = UUID.randomUUID().toString(),
            packageName = packageName,
            appName = appName,
            timestamp = System.currentTimeMillis(),
            durationSeconds = durationSeconds,
            outcome = outcome,
            reason = reason
        )

        val currentEvents = _summaryFlow.value.recentEvents.toMutableList()
        currentEvents.add(0, event)
        if (currentEvents.size > 200) {
            currentEvents.subList(200, currentEvents.size).clear()
        }

        val resisted = currentEvents.count { it.outcome == UrgeOutcome.RESISTED }
        val continued = currentEvents.count { it.outcome == UrgeOutcome.CONTINUED }
        val total = currentEvents.size

        var minutesSaved = 0
        for (ev in currentEvents) {
            if (ev.outcome == UrgeOutcome.RESISTED) {
                val defaultMinutes = ev.targetApp?.defaultEstimatedMinutesPerUrge ?: 15
                minutesSaved += defaultMinutes
            }
        }

        val newSummary = StatisticsSummary(
            totalIntercepted = total,
            resistedCount = resisted,
            continuedCount = continued,
            estimatedMinutesSaved = minutesSaved,
            recentEvents = currentEvents
        )
        _summaryFlow.value = newSummary

        persistToDisk(newSummary)
        return@withLock event
    }

    suspend fun recordEvent(
        targetApp: TargetApp,
        durationSeconds: Int,
        outcome: UrgeOutcome,
        reason: InterruptionReason = InterruptionReason.INITIAL_LAUNCH
    ): UrgeEvent {
        return recordEvent(
            packageName = targetApp.primaryPackage,
            appName = targetApp.displayName,
            durationSeconds = durationSeconds,
            outcome = outcome,
            reason = reason
        )
    }

    private fun persistToDisk(summary: StatisticsSummary) {
        try {
            val json = JSONObject()
            val array = JSONArray()
            for (ev in summary.recentEvents) {
                val item = JSONObject()
                item.put("id", ev.id)
                item.put("packageName", ev.packageName)
                item.put("appName", ev.appName)
                if (ev.targetApp != null) {
                    item.put("targetApp", ev.targetApp.name)
                }
                item.put("timestamp", ev.timestamp)
                item.put("durationSeconds", ev.durationSeconds)
                item.put("outcome", ev.outcome.name)
                item.put("reason", ev.reason.name)
                array.put(item)
            }
            json.put("events", array)
            statsFile.writeText(json.toString())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
