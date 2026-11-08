package com.example.nullwave.receive

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import com.example.nullwave.utils.logd

class PackageChangeReceiver(
    private val onPackageAddedOrUpdated: (String) -> Unit,
    private val onPackageRemoved: (String) -> Unit
) : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val packageName = intent.data?.schemeSpecificPart ?: return
        if (packageName == context.packageName) return

        val isReplacing = intent.getBooleanExtra(Intent.EXTRA_REPLACING, false)
        when (intent.action) {
            Intent.ACTION_PACKAGE_ADDED,
            Intent.ACTION_PACKAGE_REPLACED,
            Intent.ACTION_PACKAGE_CHANGED -> {
                logd("PackageChangeReceiver: added/updated/changed -> $packageName")
                onPackageAddedOrUpdated(packageName)
            }
            Intent.ACTION_PACKAGE_REMOVED -> {
                if (!isReplacing) {
                    logd("PackageChangeReceiver: removed -> $packageName")
                    onPackageRemoved(packageName)
                }
            }
        }
    }

    companion object {
        fun createIntentFilter(): IntentFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
    }
}
