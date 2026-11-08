package com.example.nullwave.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.nullwave.repo.AppScannerRepo
import com.example.nullwave.ui.screen.wellbeing.SelectableApp
import com.example.nullwave.ui.theme.OnboardingColors
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class InstalledAppsUiState(
    val apps: List<SelectableApp> = emptyList(),
    val isLoading: Boolean = false,
    val loadFailed: Boolean = false
)

@HiltViewModel
class WellbeingViewModel @Inject constructor(
    private val appScannerRepo: AppScannerRepo
) : ViewModel() {

    val appsState: StateFlow<InstalledAppsUiState> = appScannerRepo.cacheState
        .map { cache ->
            InstalledAppsUiState(
                apps = cache.apps.map { app ->
                    SelectableApp(
                        packageName = app.packageName,
                        name = app.appName,
                        letter = app.appName.take(1),
                        color = OnboardingColors.Blue,
                        icon = app.iconBitmap
                    )
                },
                isLoading = cache.isLoading && cache.apps.isEmpty(),
                loadFailed = cache.loadFailed
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = appScannerRepo.cacheState.value.let { cache ->
                InstalledAppsUiState(
                    apps = cache.apps.map { app ->
                        SelectableApp(
                            packageName = app.packageName,
                            name = app.appName,
                            letter = app.appName.take(1),
                            color = OnboardingColors.Blue,
                            icon = app.iconBitmap
                        )
                    },
                    isLoading = cache.isLoading && cache.apps.isEmpty(),
                    loadFailed = cache.loadFailed
                )
            }
        )

    init {
        appScannerRepo.preload()
    }

    fun loadApps() {
        appScannerRepo.preload()
    }

    fun retryLoadApps() {
        viewModelScope.launch {
            runCatching { appScannerRepo.getAllApps(forceRefresh = true) }
        }
    }
}
