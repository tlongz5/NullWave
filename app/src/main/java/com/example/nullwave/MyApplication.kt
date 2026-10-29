package com.example.nullwave

import android.app.Application
import com.airbnb.lottie.LottieCompositionFactory
import com.example.nullwave.utils.PreferenceUtils
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MyApplication : Application(){
    override fun onCreate() {
        super.onCreate()
        PreferenceUtils.init(this)
        LottieCompositionFactory.fromRawRes(this, R.raw.splash)
    }
}
