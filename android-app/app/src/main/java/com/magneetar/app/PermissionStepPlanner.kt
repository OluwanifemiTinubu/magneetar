package com.magneetar.app

data class PermissionStepInfo(
    val title: String,
    val permission: String?,
    val isCritical: Boolean
)

object PermissionStepPlanner {
    const val PERM_FINE_LOCATION = "android.permission.ACCESS_FINE_LOCATION"
    const val PERM_POST_NOTIFICATIONS = "android.permission.POST_NOTIFICATIONS"
    const val PERM_CAMERA = "android.permission.CAMERA"
    const val PERM_RECORD_AUDIO = "android.permission.RECORD_AUDIO"

    const val SDK_TIRAMISU = 33

    fun build(
        sdkInt: Int,
        locationGranted: Boolean,
        notificationsGranted: Boolean,
        deviceAdminGranted: Boolean,
        batteryGranted: Boolean,
        cameraGranted: Boolean,
        micGranted: Boolean
    ): List<PermissionStepInfo> {
        val all = mutableListOf<PermissionStepInfo>()
        if (!locationGranted) all.add(PermissionStepInfo("Location Access", PERM_FINE_LOCATION, true))
        if (sdkInt >= SDK_TIRAMISU && !notificationsGranted) {
            all.add(PermissionStepInfo("Notifications", PERM_POST_NOTIFICATIONS, true))
        }
        if (!deviceAdminGranted) all.add(PermissionStepInfo("Device Admin", null, true))
        if (!batteryGranted) all.add(PermissionStepInfo("Background Protection", null, false))
        if (!cameraGranted) all.add(PermissionStepInfo("Camera Access", PERM_CAMERA, false))
        if (!micGranted) all.add(PermissionStepInfo("Microphone Access", PERM_RECORD_AUDIO, false))
        return all
    }
}
