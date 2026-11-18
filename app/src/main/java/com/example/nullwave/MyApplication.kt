package com.example.nullwave

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.example.nullwave.data.LanguagePreferenceStore
import com.example.nullwave.utils.PreferenceUtils
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MyApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        PreferenceUtils.init(this)
        com.example.nullwave.data.ReelsQuotaStore.ensureDaySynced()
        LanguagePreferenceStore.selectedLanguage()?.let { lang ->
            val currentLocales = AppCompatDelegate.getApplicationLocales()
            if (currentLocales.isEmpty || currentLocales[0]?.language != lang) {
                AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(lang))
            }
        }
    }
}
