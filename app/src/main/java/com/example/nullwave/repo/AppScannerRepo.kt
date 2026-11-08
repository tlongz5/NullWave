package com.example.nullwave.repo

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.example.nullwave.model.InstalledApp
import com.example.nullwave.receive.PackageChangeReceiver
import com.example.nullwave.utils.logd
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.Collator
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class AppCacheState(
    val apps: List<InstalledApp> = emptyList(),
    val isLoading: Boolean = false,
    val isLoaded: Boolean = false,
    val loadFailed: Boolean = false
)

@Singleton
class AppScannerRepo @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cacheMutex = Mutex()
    private var activeScanDeferred: Deferred<List<InstalledApp>>? = null

    private val _cacheState = MutableStateFlow(AppCacheState())
    val cacheState: StateFlow<AppCacheState> = _cacheState.asStateFlow()

    private val packageReceiver = PackageChangeReceiver(
        onPackageAddedOrUpdated = { pkg ->
            repoScope.launch { upsertPackageInCache(pkg) }
        },
        onPackageRemoved = { pkg ->
            repoScope.launch { removePackageFromCache(pkg) }
        }
    )

    private val localeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_LOCALE_CHANGED) {
                repoScope.launch { getAllApps(forceRefresh = true) }
            }
        }
    }

    init {
        registerReceivers()
    }

    private fun registerReceivers() {
        ContextCompat.registerReceiver(
            context,
            packageReceiver,
            PackageChangeReceiver.createIntentFilter(),
            ContextCompat.RECEIVER_EXPORTED
        )
        ContextCompat.registerReceiver(
            context,
            localeReceiver,
            IntentFilter(Intent.ACTION_LOCALE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    fun preload() {
        val current = _cacheState.value
        if (current.isLoaded || current.isLoading) return
        repoScope.launch {
            runCatching { getAllApps(forceRefresh = false) }
        }
    }

    // save cache when start app
    suspend fun getAllApps(forceRefresh: Boolean = false): List<InstalledApp> {
        val current = _cacheState.value
        if (current.isLoaded && !forceRefresh) {
            return current.apps
        }

        val deferred = cacheMutex.withLock {
            val latest = _cacheState.value
            if (latest.isLoaded && !forceRefresh) {
                return@withLock null
            }
            activeScanDeferred?.takeIf { it.isActive && !forceRefresh }
                ?: repoScope.async {
                    _cacheState.value = _cacheState.value.copy(
                        isLoading = true,
                        loadFailed = false
                    )
                    try {
                        val scanned = scanAllLauncherApps()
                        _cacheState.value = AppCacheState(
                            apps = scanned,
                            isLoading = false,
                            isLoaded = true,
                            loadFailed = false
                        )
                        logd("AppScannerRepo: cached ${scanned.size} apps in memory")
                        scanned
                    } catch (e: Exception) {
                        _cacheState.value = _cacheState.value.copy(
                            isLoading = false,
                            loadFailed = _cacheState.value.apps.isEmpty()
                        )
                        throw e
                    }
                }.also { activeScanDeferred = it }
        }

        return deferred?.await() ?: _cacheState.value.apps
    }

    private suspend fun scanAllLauncherApps(): List<InstalledApp> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolverInfos = pm.queryIntentActivities(mainIntent, 0)
        val myPackageName = context.packageName
        val collator = Collator.getInstance()

        resolverInfos
            .asSequence()
            .filter { it.activityInfo.packageName != myPackageName }
            .distinctBy { it.activityInfo.packageName }
            .mapNotNull { resolverInfo ->
                coroutineContext.ensureActive()
                try {
                    val appInfo = resolverInfo.activityInfo.applicationInfo
                    val pkg = appInfo.packageName
                    val label = pm.getApplicationLabel(appInfo).toString().ifBlank { pkg }
                    val drawable = pm.getApplicationIcon(appInfo)
                    val bitmap = runCatching {
                        drawable.toBitmap(width = ICON_SIZE_PX, height = ICON_SIZE_PX).asImageBitmap()
                    }.getOrNull()

                    InstalledApp(
                        appName = label,
                        packageName = pkg,
                        icon = drawable,
                        iconBitmap = bitmap
                    )
                } catch (_: Exception) {
                    null
                }
            }
            .sortedWith { first, second -> collator.compare(first.appName, second.appName) }
            .toList()
    }

    private suspend fun upsertPackageInCache(packageName: String) {
        if (!_cacheState.value.isLoaded) return
        cacheMutex.withLock {
            val currentState = _cacheState.value
            if (!currentState.isLoaded) return@withLock

            val updatedApp = loadSingleLauncherApp(packageName)
            val filtered = currentState.apps.filterNot { it.packageName == packageName }
            val newApps = if (updatedApp != null) {
                val collator = Collator.getInstance()
                (filtered + updatedApp).sortedWith { a, b ->
                    collator.compare(a.appName, b.appName)
                }
            } else {
                filtered
            }
            _cacheState.value = currentState.copy(apps = newApps)
        }
    }

    private suspend fun removePackageFromCache(packageName: String) {
        if (!_cacheState.value.isLoaded) return
        cacheMutex.withLock {
            val currentState = _cacheState.value
            if (!currentState.isLoaded) return@withLock

            val newApps = currentState.apps.filterNot { it.packageName == packageName }
            if (newApps.size != currentState.apps.size) {
                _cacheState.value = currentState.copy(apps = newApps)
            }
        }
    }

    private fun loadSingleLauncherApp(packageName: String): InstalledApp? {
        if (packageName == context.packageName) return null
        return try {
            val pm = context.packageManager
            val launchIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                setPackage(packageName)
            }
            val resolveInfo = pm.queryIntentActivities(launchIntent, 0).firstOrNull() ?: return null
            val appInfo = resolveInfo.activityInfo.applicationInfo
            val label = pm.getApplicationLabel(appInfo).toString().ifBlank { packageName }
            val drawable = pm.getApplicationIcon(appInfo)
            val bitmap = runCatching {
                drawable.toBitmap(width = ICON_SIZE_PX, height = ICON_SIZE_PX).asImageBitmap()
            }.getOrNull()

            InstalledApp(
                appName = label,
                packageName = packageName,
                icon = drawable,
                iconBitmap = bitmap
            )
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val ICON_SIZE_PX = 96
    }
}
