package com.example.nullwave.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.nullwave.repo.AppScannerRepo
import com.example.nullwave.ui.screen.wellbeing.SelectableApp
import com.example.nullwave.ui.theme.OnboardingColors
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstalledAppsUiState(
    val apps: List<SelectableApp> = emptyList(),
    val isLoading: Boolean = false,
    val loadFailed: Boolean = false
)

@HiltViewModel
class WellbeingViewModel @Inject constructor(
    private val appScannerRepo: AppScannerRepo
) : ViewModel() {
    private val _appsState = MutableStateFlow(InstalledAppsUiState())
    val appsState = _appsState.asStateFlow()
    private var loadJob: Job? = null

    fun loadApps() {
        if (loadJob?.isActive == true) return
        loadJob = viewModelScope.launch {
            _appsState.value = _appsState.value.copy(isLoading = true, loadFailed = false)
            try {
                val installed = appScannerRepo.getAllApps()
                val apps = withContext(Dispatchers.Default) {
                    installed.map { app ->
                        ensureActive()
                        val icon = try {
                            app.icon.toBitmap(width = 96, height = 96).asImageBitmap()
                        } catch (_: Exception) {
                            null
                        }
                        SelectableApp(
                            packageName = app.packageName,
                            name = app.appName,
                            letter = app.appName.take(1),
                            color = OnboardingColors.Blue,
                            icon = icon
                        )
                    }
                }
                _appsState.value = InstalledAppsUiState(apps = apps)
            } catch (_: Exception) {
                _appsState.value = InstalledAppsUiState(loadFailed = true)
            }
        }
    }
}
