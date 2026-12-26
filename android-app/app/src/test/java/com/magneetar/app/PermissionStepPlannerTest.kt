package com.magneetar.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PermissionStepPlannerTest {

    private fun build(sdk: Int, granted: Set<String> = emptySet()) = PermissionStepPlanner.build(
        sdkInt = sdk,
        locationGranted = "loc" in granted,
        notificationsGranted = "notif" in granted,
        deviceAdminGranted = "admin" in granted,
        batteryGranted = "battery" in granted,
        cameraGranted = "camera" in granted,
        micGranted = "mic" in granted
    )

    @Test
    fun belowAndroid13_hasNoNotificationStep() {
        val steps = build(32)
        assertEquals(5, steps.size) // loc, admin, battery, camera, mic
        assertEquals(false, steps.any { it.title == "Notifications" })
    }

    @Test
    fun android13_includesNotificationStep() {
        val steps = build(33)
        assertEquals(6, steps.size)
        assertEquals("Notifications", steps[1].title)
        assertEquals(PermissionStepPlanner.PERM_POST_NOTIFICATIONS, steps[1].permission)
    }

    @Test
    fun preGrantedStepsAreOmitted() {
        val steps = build(33, granted = setOf("loc", "camera"))
        assertEquals(4, steps.size)
        assertEquals(false, steps.any { it.title == "Location Access" })
        assertEquals(false, steps.any { it.title == "Camera Access" })
    }

    @Test
    fun allGranted_yieldsEmptyList() {
        val steps = build(33, granted = setOf("loc", "notif", "admin", "battery", "camera", "mic"))
        assertEquals(0, steps.size)
    }

    @Test
    fun stepPermissionMappingIsStableAfterSkips() {
        // On Android 13, skip location+notifications; camera must still map to CAMERA.
        val steps = build(33, granted = setOf("loc", "notif"))
        val camera = steps.first { it.title == "Camera Access" }
        assertEquals(PermissionStepPlanner.PERM_CAMERA, camera.permission)
        // Permission stored on the step, not derived from index.
        steps.forEachIndexed { index, step ->
            // re-check: each step's permission is non-null only for runtime-permission steps
            if (step.title in listOf("Device Admin", "Background Protection")) {
                assertNull(step.permission)
            }
        }
    }

    @Test
    fun deniedPermissionStepStillPresent() {
        // A denied (but not permanently) step remains in the list.
        val steps = build(33) // nothing granted
        assertEquals(6, steps.size)
    }
}
