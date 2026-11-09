package com.example.nullwave

import android.app.Application
import com.example.nullwave.ads.RewardedAdManager
import com.example.nullwave.repo.AppScannerRepo
import com.example.nullwave.utils.PreferenceUtils
import com.google.android.gms.ads.MobileAds
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class MyApplication : Application() {

    @Inject
    lateinit var appScannerRepo: AppScannerRepo

    override fun onCreate() {
        super.onCreate()
        PreferenceUtils.init(this)
        appScannerRepo.preload()
        MobileAds.initialize(this) {
            RewardedAdManager.preload(this)
        }
    }
}
