package com.example.nullwave.receive

//import android.content.BroadcastReceiver
//import android.content.Context
//import android.content.Intent
//import android.os.Build
//import com.example.nullwave.utils.logd
//import kotlin.jvm.java
//
//class BootReceiver: BroadcastReceiver() {
//    override fun onReceive(context: Context, intent: Intent) {
//        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
//            intent.action == Intent.ACTION_LOCKED_BOOT_COMPLETED
//        ) {
//            logd("Phone Started")
//            if(Build.VERSION.SDK_INT >= Build.VERSION_CODES.O){
//                context.startForegroundService()
//            }else context.startService()
//        }
//    }
//}
