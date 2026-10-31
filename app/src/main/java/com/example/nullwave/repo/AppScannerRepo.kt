package com.example.nullwave.repo

import android.content.Context
import android.content.Intent
import com.example.nullwave.model.InstalledApp
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import java.text.Collator
import javax.inject.Inject

class AppScannerRepo @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    suspend fun getAllApps() : List<InstalledApp> = withContext(Dispatchers.IO){
        val pm = context.packageManager

        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        // Apps with launcher activities
        val resolverInfos = pm.queryIntentActivities(mainIntent, 0)
        val myPackageName = context.packageName

        //compare language according to country
        val collator = Collator.getInstance()
        resolverInfos.filter { it.activityInfo.packageName != myPackageName }
            .distinctBy { it.activityInfo.packageName }
            .mapNotNull { resolverInfo ->

                // check coroutine cancellation
                coroutineContext.ensureActive()
                try {
                    val pkg = resolverInfo.activityInfo.packageName
                    val info = pm.getApplicationInfo(pkg, 0)
                    InstalledApp(
                        appName = pm.getApplicationLabel(info).toString().ifBlank { pkg },
                        packageName = pkg,
                        icon = pm.getApplicationIcon(info)
                    )
                } catch (_: Exception) {
                    null
                }
            }.sortedWith { first, second -> collator.compare(first.appName, second.appName) }
    }
}
