package com.urgebreaker

import android.app.Application
import com.urgebreaker.data.AppDiscoveryRepository
import com.urgebreaker.data.PreferencesRepository
import com.urgebreaker.data.StatisticsRepository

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
    }

    companion object {
        lateinit var instance: UrgeApplication
            private set
    }
}
