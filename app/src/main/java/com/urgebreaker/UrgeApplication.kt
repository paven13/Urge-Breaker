package com.urgebreaker

import android.app.Application
import com.urgebreaker.data.AppDiscoveryRepository
import com.urgebreaker.data.PreferencesRepository
import com.urgebreaker.data.StatisticsRepository
import com.urgebreaker.monitor.UrgeMonitorService
import com.urgebreaker.receiver.UrgeWatchdogJobService
import com.urgebreaker.util.PermissionHelper

class UrgeApplication : Application() {

    lateinit var preferencesRepository: PreferencesRepository
        private set

    lateinit var statisticsRepository: StatisticsRepository
        private set

    lateinit var appDiscoveryRepository: AppDiscoveryRepository
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        preferencesRepository = PreferencesRepository(this)
        statisticsRepository = StatisticsRepository(this)
        appDiscoveryRepository = AppDiscoveryRepository(this, preferencesRepository)

        // Self-healing startup check
        val isOnboarded = preferencesRepository.isOnboardingCompletedSync()
        val isMonitoringEnabled = preferencesRepository.isMonitoringEnabledSync()
        if (isOnboarded && isMonitoringEnabled && PermissionHelper.isFullyProtected(this)) {
            if (!UrgeMonitorService.isRunning) {
                UrgeMonitorService.startService(this)
            }
            UrgeWatchdogJobService.scheduleWatchdog(this)
        }
    }

    companion object {
        lateinit var instance: UrgeApplication
            private set
    }
}
