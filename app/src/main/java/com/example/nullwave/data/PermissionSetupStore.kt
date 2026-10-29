package com.example.nullwave.data

import com.example.nullwave.utils.PreferenceUtils

object PermissionSetupStore {
    fun hasReviewed(): Boolean = PreferenceUtils.getValue("reviewed", false)
    fun markReviewed() = PreferenceUtils.setValue("reviewed", true)
    fun hasRequestedNotifications(): Boolean = PreferenceUtils.getValue("notifications_requested", false)
    fun markNotificationsRequested() = PreferenceUtils.setValue("notifications_requested", true)
}
