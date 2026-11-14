package com.example.nullwave

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.example.nullwave.ads.RewardedAdManager
import com.example.nullwave.data.LanguagePreferenceStore
import com.example.nullwave.utils.PreferenceUtils
import com.google.android.gms.ads.MobileAds
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MyApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        PreferenceUtils.init(this)
        LanguagePreferenceStore.selectedLanguage()?.let { lang ->
            val currentLocales = AppCompatDelegate.getApplicationLocales()
            if (currentLocales.isEmpty || currentLocales[0]?.language != lang) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
            }
        }
        MobileAds.initialize(this) {
            RewardedAdManager.preload(this)
        }
    }
}
