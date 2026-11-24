package com.urgebreaker.ui.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.urgebreaker.UrgeApplication
import com.urgebreaker.data.AppDiscoveryRepository
import com.urgebreaker.data.PreferencesRepository
import com.urgebreaker.data.StatisticsRepository
import com.urgebreaker.data.StatisticsSummary
import com.urgebreaker.model.AppCategory
import com.urgebreaker.model.InstalledAppInfo
import com.urgebreaker.monitor.UrgeMonitorService
import com.urgebreaker.util.PermissionHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

data class DashboardUiState(
    val isOverlayGranted: Boolean = false,
    val isUsageAccessGranted: Boolean = false,
    val isNotificationGranted: Boolean = false,
    val isMonitorServiceRunning: Boolean = false,
    val isMonitoringEnabled: Boolean = false,
    val lastDetectedLatencyMs: Long = 0L,
    val avgDetectedLatencyMs: Long = 0L,
    val minDetectedLatencyMs: Long = 0L,
    val maxDetectedLatencyMs: Long = 0L,
    val totalEventsDetectedCount: Long = 0L,
    val lastQueryDurationUs: Long = 0L,
    val isInstagramProtected: Boolean = true,
    val isYouTubeProtected: Boolean = true,
    val isPaymentSafetyMode: Boolean = false,
    val isAutoPaymentSafetyEnabled: Boolean = true,
    val configuredPaymentPackages: Set<String> = emptySet(),
    val installedPaymentApps: List<InstalledAppInfo> = emptyList(),
    val allInstalledApps: List<InstalledAppInfo> = emptyList(),
    val protectedAppsCount: Int = 2,
    val installedAppsCount: Int = 0,
    val countdownDuration: Int = 60,
    val statistics: StatisticsSummary = StatisticsSummary()
) {
    val isFullyProtected: Boolean
        get() = isMonitorServiceRunning &&
                isUsageAccessGranted &&
                isOverlayGranted &&
                !isPaymentSafetyMode
}

class DashboardViewModel(
    private val preferencesRepository: PreferencesRepository = UrgeApplication.instance.preferencesRepository,
    private val statisticsRepository: StatisticsRepository = UrgeApplication.instance.statisticsRepository,
    private val appDiscoveryRepository: AppDiscoveryRepository = UrgeApplication.instance.appDiscoveryRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        // Trigger initial app discovery in background
        viewModelScope.launch {
            appDiscoveryRepository.loadInstalledApps()
        }

        viewModelScope.launch {
            UrgeMonitorService.metricsFlow.collect { metrics ->
                _uiState.value = _uiState.value.copy(
                    isMonitorServiceRunning = metrics.isRunning,
                    lastDetectedLatencyMs = metrics.lastLatencyMs,
                    avgDetectedLatencyMs = metrics.avgLatencyMs,
                    minDetectedLatencyMs = metrics.minLatencyMs,
                    maxDetectedLatencyMs = metrics.maxLatencyMs,
                    totalEventsDetectedCount = metrics.totalEvents,
                    lastQueryDurationUs = metrics.queryDurationUs
                )
            }
        }

        viewModelScope.launch {
            combine(
                preferencesRepository.protectedPackagesFlow,
                preferencesRepository.countdownDurationFlow,
                statisticsRepository.summaryFlow,
                appDiscoveryRepository.installedAppsFlow,
                preferencesRepository.paymentSafetyModeFlow,
                preferencesRepository.autoPaymentSafetyEnabledFlow,
                preferencesRepository.paymentPackagesFlow,
                preferencesRepository.monitoringEnabledFlow
            ) { args: Array<Any> ->
                @Suppress("UNCHECKED_CAST")
                val protectedPackages = args[0] as Set<String>
                val countdown = args[1] as Int
                val stats = args[2] as StatisticsSummary
                @Suppress("UNCHECKED_CAST")
                val installedApps = args[3] as List<InstalledAppInfo>
                val paymentSafety = args[4] as Boolean
                val autoPaymentSafety = args[5] as Boolean
                @Suppress("UNCHECKED_CAST")
                val paymentPackages = args[6] as Set<String>
                val monitoringEnabled = args[7] as Boolean

                val igProtected = protectedPackages.contains("com.instagram.android") || protectedPackages.contains("com.instagram.basel")
                val ytProtected = protectedPackages.contains("com.google.android.youtube")

                val installedPaymentApps = installedApps.filter { app ->
                    paymentPackages.contains(app.packageName) ||
                    PreferencesRepository.DEFAULT_PAYMENT_PACKAGES.contains(app.packageName) ||
                    app.category == AppCategory.FINANCE
                }.sortedBy { it.appName }

                _uiState.value.copy(
                    isInstagramProtected = igProtected,
                    isYouTubeProtected = ytProtected,
                    isPaymentSafetyMode = paymentSafety,
                    isAutoPaymentSafetyEnabled = autoPaymentSafety,
                    isMonitoringEnabled = monitoringEnabled,
                    configuredPaymentPackages = paymentPackages,
                    installedPaymentApps = installedPaymentApps,
                    allInstalledApps = installedApps,
                    protectedAppsCount = protectedPackages.size,
                    installedAppsCount = installedApps.size,
                    countdownDuration = countdown,
                    statistics = stats
                )
            }.collect { newState ->
                _uiState.value = newState
            }
        }
    }

    fun setPaymentSafetyMode(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setPaymentSafetyMode(enabled)
        }
    }

    fun setAutoPaymentSafetyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoPaymentSafetyEnabled(enabled)
        }
    }

    fun togglePaymentPackage(packageName: String, isEnabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setPaymentPackageEnabled(packageName, isEnabled)
        }
    }

    fun refreshStatistics() {
        statisticsRepository.refreshTodayStats()
    }

    fun refreshPermissions(context: Context) {
        val overlay = PermissionHelper.canDrawOverlays(context)
        val usage = PermissionHelper.hasUsageStatsPermission(context)
        val notif = PermissionHelper.hasNotificationPermission(context)
        val running = UrgeMonitorService.isRunning
        val monitoringEnabled = preferencesRepository.isMonitoringEnabledSync()

        // Auto-restore service if user explicitly enabled protection and permissions exist
        if (monitoringEnabled && usage && overlay && !running) {
            UrgeMonitorService.startService(context)
        }

        _uiState.value = _uiState.value.copy(
            isOverlayGranted = overlay,
            isUsageAccessGranted = usage,
            isNotificationGranted = notif,
            isMonitorServiceRunning = running || UrgeMonitorService.isRunning,
            isMonitoringEnabled = monitoringEnabled,
            lastDetectedLatencyMs = UrgeMonitorService.lastDetectedLatencyMs,
            avgDetectedLatencyMs = UrgeMonitorService.averageLatencyMs,
            minDetectedLatencyMs = if (UrgeMonitorService.minLatencyMs == Long.MAX_VALUE) 0L else UrgeMonitorService.minLatencyMs,
            maxDetectedLatencyMs = UrgeMonitorService.maxLatencyMs,
            totalEventsDetectedCount = UrgeMonitorService.totalEventsCount,
            lastQueryDurationUs = UrgeMonitorService.lastQueryDurationUs
        )
    }

    fun startProtection(context: Context) {
        viewModelScope.launch {
            preferencesRepository.setMonitoringEnabled(true)
            UrgeMonitorService.startService(context)
            refreshPermissions(context)
        }
    }

    fun stopProtection(context: Context) {
        viewModelScope.launch {
            preferencesRepository.setMonitoringEnabled(false)
            UrgeMonitorService.stopService(context)
            refreshPermissions(context)
        }
    }

    fun startPrototypeService(context: Context) {
        startProtection(context)
    }

    fun stopPrototypeService(context: Context) {
        stopProtection(context)
    }

    fun toggleInstagramProtection(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setInstagramProtection(enabled)
        }
    }

    fun toggleYouTubeProtection(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setYoutubeProtection(enabled)
        }
    }

    fun setCountdownDuration(seconds: Int) {
        viewModelScope.launch {
            preferencesRepository.setCountdownDuration(seconds)
        }
    }
}
