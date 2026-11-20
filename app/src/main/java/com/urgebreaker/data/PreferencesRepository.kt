package com.urgebreaker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "urge_breaker_prefs")

class PreferencesRepository(private val context: Context) {

    companion object {
        val DEFAULT_PROTECTED_PACKAGES = setOf(
            "com.instagram.android",
            "com.google.android.youtube",
            "com.instagram.basel"
        )

        val DEFAULT_PAYMENT_PACKAGES = setOf(
            "com.google.android.apps.nbu.paisa.user", // Google Pay
            "com.phonepe.app",                       // PhonePe
            "net.one97.paytm",                       // Paytm
            "in.org.npci.upiapp",                    // BHIM
            "com.dreamplug.androidapp",              // CRED
            "com.sbi.upi",                           // SBI BHIM Pay
            "com.sbi.lotusintouch",                  // YONO SBI
            "com.axis.mobile",                       // Axis Mobile
            "com.msf.kbank.mobile",                  // Kotak 811
            "com.csam.icici.bank.imobile",           // ICICI iMobile Pay
            "com.snapwork.hdfc",                     // HDFC MobileBanking
            "com.bankofbaroda.mconnect",             // bob World
            "com.canarabank.mobility",               // Canara ai1
            "com.unionbank.ecommerce.mobile.android",// Union Bank Vyom
            "com.fampay.in",                         // FamPay
            "money.jupiter",                         // Jupiter
            "com.fi.money",                          // Fi Money
            "com.freecharge.android",                // Freecharge
            "com.mobikwik_new",                      // MobiKwik
            "com.paypal.android.p2pmobile"           // PayPal
        )
    }

    private object PreferencesKeys {
        val PROTECTED_PACKAGES = stringSetPreferencesKey("protected_packages_set")
        val INSTAGRAM_PROTECTION = booleanPreferencesKey("instagram_protection")
        val YOUTUBE_PROTECTION = booleanPreferencesKey("youtube_protection")
        val COUNTDOWN_DURATION = intPreferencesKey("countdown_duration_seconds")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val MONITORING_ENABLED = booleanPreferencesKey("monitoring_enabled")
        val PAYMENT_SAFETY_MODE = booleanPreferencesKey("payment_safety_mode")
        val AUTO_PAYMENT_SAFETY_ENABLED = booleanPreferencesKey("auto_payment_safety_enabled")
        val PAYMENT_PACKAGES = stringSetPreferencesKey("payment_packages_set")
    }

    val protectedPackagesFlow: Flow<Set<String>> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.PROTECTED_PACKAGES] ?: DEFAULT_PROTECTED_PACKAGES
        }

    val instagramProtectionFlow: Flow<Boolean> = protectedPackagesFlow.map { packages ->
        packages.contains("com.instagram.android") || packages.contains("com.instagram.basel")
    }

    val youtubeProtectionFlow: Flow<Boolean> = protectedPackagesFlow.map { packages ->
        packages.contains("com.google.android.youtube")
    }

    val countdownDurationFlow: Flow<Int> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            preferences[PreferencesKeys.COUNTDOWN_DURATION] ?: 60
        }

    val onboardingCompletedFlow: Flow<Boolean> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            val completed = preferences[PreferencesKeys.ONBOARDING_COMPLETED] ?: false
            if (completed) {
                setOnboardingCompletedSync(true)
            }
            completed
        }

    val monitoringEnabledFlow: Flow<Boolean> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            val enabled = preferences[PreferencesKeys.MONITORING_ENABLED] ?: false
            setMonitoringEnabledSync(enabled)
            enabled
        }

    val paymentSafetyModeFlow: Flow<Boolean> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            val enabled = preferences[PreferencesKeys.PAYMENT_SAFETY_MODE] ?: false
            setPaymentSafetyModeSync(enabled)
            enabled
        }

    val autoPaymentSafetyEnabledFlow: Flow<Boolean> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            val enabled = preferences[PreferencesKeys.AUTO_PAYMENT_SAFETY_ENABLED] ?: true
            setAutoPaymentSafetyEnabledSync(enabled)
            enabled
        }

    val paymentPackagesFlow: Flow<Set<String>> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { preferences ->
            val packages = preferences[PreferencesKeys.PAYMENT_PACKAGES] ?: DEFAULT_PAYMENT_PACKAGES
            setPaymentPackagesSync(packages)
            packages
        }

    fun isPaymentSafetyModeSync(): Boolean {
        val sp = context.getSharedPreferences("urge_fast_prefs", Context.MODE_PRIVATE)
        return sp.getBoolean("payment_safety_mode", false)
    }

    fun setPaymentSafetyModeSync(enabled: Boolean) {
        context.getSharedPreferences("urge_fast_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("payment_safety_mode", enabled)
            .apply()
    }

    suspend fun setPaymentSafetyMode(enabled: Boolean) {
        setPaymentSafetyModeSync(enabled)
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.PAYMENT_SAFETY_MODE] = enabled
        }
    }

    fun isAutoPaymentSafetyEnabledSync(): Boolean {
        val sp = context.getSharedPreferences("urge_fast_prefs", Context.MODE_PRIVATE)
        return sp.getBoolean("auto_payment_safety_enabled", true)
    }

    fun setAutoPaymentSafetyEnabledSync(enabled: Boolean) {
        context.getSharedPreferences("urge_fast_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("auto_payment_safety_enabled", enabled)
            .apply()
    }

    suspend fun setAutoPaymentSafetyEnabled(enabled: Boolean) {
        setAutoPaymentSafetyEnabledSync(enabled)
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.AUTO_PAYMENT_SAFETY_ENABLED] = enabled
        }
    }

    fun getPaymentPackagesSync(): Set<String> {
        val sp = context.getSharedPreferences("urge_fast_prefs", Context.MODE_PRIVATE)
        return sp.getStringSet("payment_packages_set", null) ?: DEFAULT_PAYMENT_PACKAGES
    }

    fun setPaymentPackagesSync(packages: Set<String>) {
        context.getSharedPreferences("urge_fast_prefs", Context.MODE_PRIVATE)
            .edit()
            .putStringSet("payment_packages_set", packages)
            .apply()
    }

    suspend fun setPaymentPackageEnabled(packageName: String, isEnabled: Boolean) {
        context.dataStore.edit { preferences ->
            val current = (preferences[PreferencesKeys.PAYMENT_PACKAGES] ?: DEFAULT_PAYMENT_PACKAGES).toMutableSet()
            if (isEnabled) {
                current.add(packageName)
            } else {
                current.remove(packageName)
            }
            preferences[PreferencesKeys.PAYMENT_PACKAGES] = current
            setPaymentPackagesSync(current)
        }
    }

    suspend fun getPaymentPackages(): Set<String> {
        val prefs = context.dataStore.data.first()
        return prefs[PreferencesKeys.PAYMENT_PACKAGES] ?: DEFAULT_PAYMENT_PACKAGES
    }

    fun isOnboardingCompletedSync(): Boolean {
        val sp = context.getSharedPreferences("urge_fast_prefs", Context.MODE_PRIVATE)
        return sp.getBoolean("onboarding_completed", false)
    }

    fun setOnboardingCompletedSync(completed: Boolean) {
        context.getSharedPreferences("urge_fast_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("onboarding_completed", completed)
            .apply()
    }

    fun isMonitoringEnabledSync(): Boolean {
        val sp = context.getSharedPreferences("urge_fast_prefs", Context.MODE_PRIVATE)
        return sp.getBoolean("monitoring_enabled", false)
    }

    fun setMonitoringEnabledSync(enabled: Boolean) {
        context.getSharedPreferences("urge_fast_prefs", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("monitoring_enabled", enabled)
            .apply()
    }

    suspend fun setMonitoringEnabled(enabled: Boolean) {
        setMonitoringEnabledSync(enabled)
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.MONITORING_ENABLED] = enabled
        }
    }

    suspend fun setPackageProtected(packageName: String, isProtected: Boolean) {
        context.dataStore.edit { preferences ->
            val current = (preferences[PreferencesKeys.PROTECTED_PACKAGES] ?: DEFAULT_PROTECTED_PACKAGES).toMutableSet()
            if (isProtected) {
                current.add(packageName)
                if (packageName == "com.instagram.android") current.add("com.instagram.basel")
            } else {
                current.remove(packageName)
                if (packageName == "com.instagram.android") current.remove("com.instagram.basel")
            }
            preferences[PreferencesKeys.PROTECTED_PACKAGES] = current

            // Keep legacy flags synced
            if (packageName == "com.instagram.android" || packageName == "com.instagram.basel") {
                preferences[PreferencesKeys.INSTAGRAM_PROTECTION] = isProtected
            }
            if (packageName == "com.google.android.youtube") {
                preferences[PreferencesKeys.YOUTUBE_PROTECTION] = isProtected
            }
        }
    }

    suspend fun setPackagesProtected(packageNames: Collection<String>, isProtected: Boolean) {
        context.dataStore.edit { preferences ->
            val current = (preferences[PreferencesKeys.PROTECTED_PACKAGES] ?: DEFAULT_PROTECTED_PACKAGES).toMutableSet()
            if (isProtected) {
                current.addAll(packageNames)
            } else {
                current.removeAll(packageNames.toSet())
            }
            preferences[PreferencesKeys.PROTECTED_PACKAGES] = current

            preferences[PreferencesKeys.INSTAGRAM_PROTECTION] = current.contains("com.instagram.android")
            preferences[PreferencesKeys.YOUTUBE_PROTECTION] = current.contains("com.google.android.youtube")
        }
    }

    suspend fun setInstagramProtection(enabled: Boolean) {
        setPackageProtected("com.instagram.android", enabled)
    }

    suspend fun setYoutubeProtection(enabled: Boolean) {
        setPackageProtected("com.google.android.youtube", enabled)
    }

    suspend fun setCountdownDuration(seconds: Int) {
        val validSeconds = seconds.coerceIn(5, 300)
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.COUNTDOWN_DURATION] = validSeconds
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        setOnboardingCompletedSync(completed)
        context.dataStore.edit { preferences ->
            preferences[PreferencesKeys.ONBOARDING_COMPLETED] = completed
        }
    }

    suspend fun isAppProtected(packageName: String): Boolean {
        val prefs = context.dataStore.data.first()
        val protectedSet = prefs[PreferencesKeys.PROTECTED_PACKAGES] ?: DEFAULT_PROTECTED_PACKAGES
        return protectedSet.contains(packageName)
    }

    suspend fun getProtectedPackages(): Set<String> {
        val prefs = context.dataStore.data.first()
        return prefs[PreferencesKeys.PROTECTED_PACKAGES] ?: DEFAULT_PROTECTED_PACKAGES
    }

    suspend fun getCountdownDuration(): Int {
        val prefs = context.dataStore.data.first()
        return prefs[PreferencesKeys.COUNTDOWN_DURATION] ?: 60
    }
}
