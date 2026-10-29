package com.example.nullwave.utils

import android.content.Context
import android.content.Intent
import com.example.nullwave.R

class ShareHelper(private val context: Context) {
    fun shareApp() {
        try {
            val shareIntent = Intent(Intent.ACTION_SEND)
            shareIntent.type = "text/plain"
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.app_name))
            val shareMessage = "Check this app: https://play.google.com/store/apps/details?id=${context.packageName}"
            shareIntent.putExtra(Intent.EXTRA_TEXT, shareMessage)
            context.startActivity(Intent.createChooser(shareIntent, "Share app via"))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
