package com.urgebreaker.data

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Calendar
import java.util.UUID

data class StatisticsSummary(
    val totalIntercepted: Int = 0,
    val resistedCount: Int = 0,
    val continuedCount: Int = 0,
    val mindfulPauseSeconds: Int = 0,
    val recentEvents: List<UrgeEvent> = emptyList()
) {
    // Deprecated compatibility property
    val estimatedMinutesSaved: Int
        get() = mindfulPauseSeconds / 60
}

class StatisticsRepository(private val context: Context) {

    companion object {
        private const val TAG = "StatisticsRepo"
        val EVENTS_KEY = stringPreferencesKey("urge_statistics_events_json")

        fun getStartOfToday(nowMillis: Long = System.currentTimeMillis()): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }

        fun getEndOfToday(nowMillis: Long = System.currentTimeMillis()): Long {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }
            return cal.timeInMillis
        }
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val statsFile: File = File(context.filesDir, "urge_statistics.json")
    private val mutex = Mutex()

    private val allEvents = mutableListOf<UrgeEvent>()
    private val _summaryFlow = MutableStateFlow(StatisticsSummary())
    val summaryFlow: StateFlow<StatisticsSummary> = _summaryFlow.asStateFlow()

    init {
        scope.launch {
            loadFromStorage()
        }
    }

    private suspend fun loadFromStorage() = mutex.withLock {
        try {
            var jsonString: String? = null

            // 1. Try reading from DataStore first
            try {
                jsonString = context.dataStore.data.first()[EVENTS_KEY]
            } catch (e: Exception) {
                Log.w(TAG, "Could not read events from DataStore, checking disk file", e)
            }

            // 2. Safe migration from existing files/urge_statistics.json
            if (jsonString.isNullOrEmpty() && statsFile.exists()) {
                try {
                    val fileContent = statsFile.readText()
                    if (fileContent.isNotEmpty()) {
                        jsonString = fileContent
                        // Immediately persist to DataStore to migrate existing history
                        context.dataStore.edit { prefs ->
                            prefs[EVENTS_KEY] = fileContent
                        }
                        Log.i(TAG, "Successfully migrated existing history from urge_statistics.json into DataStore.")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error reading legacy stats file", e)
                }
            }

            allEvents.clear()
            allEvents.addAll(parseEventsFromJson(jsonString))
            val summary = computeTodaySummary(allEvents)
            _summaryFlow.value = summary
            Log.i(TAG, "Loaded ${allEvents.size} total events. Today: ${summary.totalIntercepted} intercepted, ${summary.resistedCount} resisted, ${summary.continuedCount} continued, ${summary.mindfulPauseSeconds}s pause.")
        } catch (e: Exception) {
            Log.e(TAG, "Error in loadFromStorage", e)
            _summaryFlow.value = StatisticsSummary()
        }
    }

    private fun computeTodaySummary(events: List<UrgeEvent>): StatisticsSummary {
        val startOfToday = getStartOfToday()
        val endOfToday = getEndOfToday()

        val todayEvents = events.filter { it.timestamp in startOfToday..endOfToday }
        val resisted = todayEvents.count { it.outcome == UrgeOutcome.RESISTED }
        val continued = todayEvents.count { it.outcome == UrgeOutcome.CONTINUED }
        val total = todayEvents.size
        val pauseSeconds = todayEvents.sumOf { it.durationSeconds }

        return StatisticsSummary(
            totalIntercepted = total,
            resistedCount = resisted,
            continuedCount = continued,
            mindfulPauseSeconds = pauseSeconds,
            recentEvents = events.sortedByDescending { it.timestamp }
        )
    }

    fun refreshTodayStats() {
        scope.launch {
            refreshTodayStatsAsync()
        }
    }

    suspend fun refreshTodayStatsAsync() = mutex.withLock {
        val summary = computeTodaySummary(allEvents)
        _summaryFlow.value = summary
    }

    /**
     * Records an interception event immediately when the overlay is successfully displayed on screen.
     * Guaranteed to only be called if WindowManager successfully added the view.
     */
    suspend fun recordInterceptionDisplayed(
        id: String,
        packageName: String,
        appName: String,
        reason: InterruptionReason = InterruptionReason.INITIAL_LAUNCH,
        timestamp: Long = System.currentTimeMillis()
    ): UrgeEvent = mutex.withLock {
        // Prevent duplicate creation
        val existingIndex = allEvents.indexOfFirst { it.id == id }
        val event = if (existingIndex >= 0) {
            allEvents[existingIndex]
        } else {
            val newEvent = UrgeEvent(
                id = id,
                packageName = packageName,
                appName = appName,
                timestamp = timestamp,
                durationSeconds = 0,
                outcome = null,
                reason = reason
            )
            allEvents.add(0, newEvent)
            if (allEvents.size > 500) {
                allEvents.subList(500, allEvents.size).clear()
            }
            newEvent
        }

        val summary = computeTodaySummary(allEvents)
        _summaryFlow.value = summary
        persistToStorage(allEvents)
        Log.i(TAG, "[Stats] Recorded overlay displayed: id=$id, pkg=$packageName, today intercepted=${summary.totalIntercepted}")
        return@withLock event
    }

    /**
     * Records or updates the final outcome (RESISTED or CONTINUED) and actual completed pause duration.
     */
    suspend fun recordInterceptionOutcome(
        id: String,
        packageName: String,
        appName: String,
        actualDurationSeconds: Int,
        outcome: UrgeOutcome,
        reason: InterruptionReason = InterruptionReason.INITIAL_LAUNCH
    ): UrgeEvent = mutex.withLock {
        val existingIndex = allEvents.indexOfFirst { it.id == id }
        val event = if (existingIndex >= 0) {
            val existing = allEvents[existingIndex]
            val updated = existing.copy(
                outcome = outcome,
                durationSeconds = actualDurationSeconds
            )
            allEvents[existingIndex] = updated
            updated
        } else {
            val newEvent = UrgeEvent(
                id = id,
                packageName = packageName,
                appName = appName,
                timestamp = System.currentTimeMillis(),
                durationSeconds = actualDurationSeconds,
                outcome = outcome,
                reason = reason
            )
            allEvents.add(0, newEvent)
            if (allEvents.size > 500) {
                allEvents.subList(500, allEvents.size).clear()
            }
            newEvent
        }

        val summary = computeTodaySummary(allEvents)
        _summaryFlow.value = summary
        persistToStorage(allEvents)
        Log.i(TAG, "[Stats] Recorded outcome: id=$id, outcome=$outcome, duration=${actualDurationSeconds}s. Today resisted=${summary.resistedCount}, continued=${summary.continuedCount}, pause=${summary.mindfulPauseSeconds}s")
        return@withLock event
    }

    /**
     * Legacy recordEvent helper for standard callers.
     */
    suspend fun recordEvent(
        packageName: String,
        appName: String,
        durationSeconds: Int,
        outcome: UrgeOutcome,
        reason: InterruptionReason = InterruptionReason.INITIAL_LAUNCH
    ): UrgeEvent {
        val id = UUID.randomUUID().toString()
        return recordInterceptionOutcome(
            id = id,
            packageName = packageName,
            appName = appName,
            actualDurationSeconds = durationSeconds,
            outcome = outcome,
            reason = reason
        )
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

    private suspend fun persistToStorage(events: List<UrgeEvent>) {
        try {
            val jsonString = serializeEventsToJson(events)
            // 1. Primary persistence in DataStore
            context.dataStore.edit { prefs ->
                prefs[EVENTS_KEY] = jsonString
            }
            // 2. Local file sync for redundancy
            statsFile.writeText(jsonString)
        } catch (e: Exception) {
            Log.e(TAG, "Error persisting events", e)
        }
    }

    private fun serializeEventsToJson(events: List<UrgeEvent>): String {
        val json = JSONObject()
        val array = JSONArray()
        for (ev in events) {
            val item = JSONObject().apply {
                put("id", ev.id)
                put("packageName", ev.packageName)
                put("appName", ev.appName)
                if (ev.targetApp != null) {
                    put("targetApp", ev.targetApp.name)
                }
                put("timestamp", ev.timestamp)
                put("durationSeconds", ev.durationSeconds)
                if (ev.outcome != null) {
                    put("outcome", ev.outcome.name)
                }
                put("reason", ev.reason.name)
            }
            array.put(item)
        }
        json.put("events", array)
        return json.toString()
    }

    private fun parseEventsFromJson(jsonString: String?): List<UrgeEvent> {
        if (jsonString.isNullOrEmpty()) return emptyList()
        val result = mutableListOf<UrgeEvent>()
        try {
            val json = JSONObject(jsonString)
            val eventsArray = json.optJSONArray("events") ?: JSONArray()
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

                val outcome = if (item.has("outcome") && !item.isNull("outcome")) {
                    try {
                        UrgeOutcome.valueOf(item.getString("outcome"))
                    } catch (e: Exception) {
                        null
                    }
                } else {
                    null
                }

                val reasonStr = item.optString("reason", InterruptionReason.INITIAL_LAUNCH.name)
                val reason = try {
                    InterruptionReason.valueOf(reasonStr)
                } catch (e: Exception) {
                    InterruptionReason.INITIAL_LAUNCH
                }

                result.add(
                    UrgeEvent(
                        id = item.optString("id", UUID.randomUUID().toString()),
                        packageName = packageName,
                        appName = appName,
                        timestamp = item.optLong("timestamp", System.currentTimeMillis()),
                        durationSeconds = item.optInt("durationSeconds", 0),
                        outcome = outcome,
                        reason = reason
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing events JSON", e)
        }
        return result
    }
}
