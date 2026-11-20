package com.urgebreaker.ui.distraction

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.urgebreaker.UrgeApplication
import com.urgebreaker.data.AppDiscoveryRepository
import com.urgebreaker.data.PreferencesRepository
import com.urgebreaker.model.AppCategory
import com.urgebreaker.model.InstalledAppInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DistractionManagerUiState(
    val apps: List<InstalledAppInfo> = emptyList(),
    val totalInstalledCount: Int = 0,
    val protectedCount: Int = 0,
    val searchQuery: String = "",
    val selectedCategory: AppCategory = AppCategory.ALL,
    val onlyShowProtected: Boolean = false,
    val isLoading: Boolean = false
)

private data class FilterState(
    val query: String = "",
    val category: AppCategory = AppCategory.ALL,
    val onlyProtected: Boolean = false
)

class DistractionManagerViewModel(
    private val appDiscoveryRepository: AppDiscoveryRepository = UrgeApplication.instance.appDiscoveryRepository,
    private val preferencesRepository: PreferencesRepository = UrgeApplication.instance.preferencesRepository
) : ViewModel() {

    private val _filterState = MutableStateFlow(FilterState())

    val uiState: StateFlow<DistractionManagerUiState> = combine(
        appDiscoveryRepository.installedAppsFlow,
        preferencesRepository.protectedPackagesFlow,
        _filterState,
        appDiscoveryRepository.isLoadingFlow
    ) { rawApps, protectedSet, filter, loading ->

        // Update protection status with the latest preference set
        val appsWithProtection = rawApps.map { app ->
            app.copy(isProtected = protectedSet.contains(app.packageName))
        }

        val totalInstalled = appsWithProtection.size
        val protectedTotal = appsWithProtection.count { it.isProtected }

        val filtered = appsWithProtection.filter { app ->
            val matchesCategory = (filter.category == AppCategory.ALL || app.category == filter.category)
            val matchesSearch = filter.query.isBlank() ||
                    app.appName.contains(filter.query, ignoreCase = true) ||
                    app.packageName.contains(filter.query, ignoreCase = true)
            val matchesProtected = !filter.onlyProtected || app.isProtected

            matchesCategory && matchesSearch && matchesProtected
        }

        DistractionManagerUiState(
            apps = filtered,
            totalInstalledCount = totalInstalled,
            protectedCount = protectedTotal,
            searchQuery = filter.query,
            selectedCategory = filter.category,
            onlyShowProtected = filter.onlyProtected,
            isLoading = loading
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DistractionManagerUiState(isLoading = true)
    )

    init {
        loadApps()
    }

    fun loadApps(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            appDiscoveryRepository.loadInstalledApps(forceRefresh)
        }
    }

    fun onSearchQueryChange(query: String) {
        _filterState.value = _filterState.value.copy(query = query)
    }

    fun onSelectCategory(category: AppCategory) {
        _filterState.value = _filterState.value.copy(category = category)
    }

    fun toggleOnlyShowProtected() {
        _filterState.value = _filterState.value.copy(onlyProtected = !_filterState.value.onlyProtected)
    }

    fun toggleProtection(packageName: String, isProtected: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setPackageProtected(packageName, isProtected)
        }
    }

    fun selectAllCurrentFiltered() {
        viewModelScope.launch {
            val currentVisible = uiState.value.apps.map { it.packageName }
            preferencesRepository.setPackagesProtected(currentVisible, true)
        }
    }

    fun deselectAllCurrentFiltered() {
        viewModelScope.launch {
            val currentVisible = uiState.value.apps.map { it.packageName }
            preferencesRepository.setPackagesProtected(currentVisible, false)
        }
    }
}
