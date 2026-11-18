package com.example.nullwave.data

import com.example.nullwave.utils.PreferenceUtils

object PermissionSetupStore {
    fun hasReviewed(): Boolean = PreferenceUtils.getValue("reviewed", false)
    fun markReviewed() = PreferenceUtils.setValue("reviewed", true)
}
