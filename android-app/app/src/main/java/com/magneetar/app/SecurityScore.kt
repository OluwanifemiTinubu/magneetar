package com.magneetar.app

/**
 * The one security score the app shows, on Home and on Security.
 *
 * The basis is four checks, 25 points each, so the number can be explained:
 *
 *  1. The phone reports to the server (tracking works).
 *  2. Device Admin is active (remote lock and anti-uninstall can act).
 *  3. The phone has a location fix stored (someone can find it).
 *  4. The battery is above 20% (the phone can still send).
 *
 * Before this file, Home and Security each had their own formula, so the two
 * screens showed different numbers for the same phone. IMEI is not part of the
 * score: Android 10+ hides it from normal apps, so it would punish every user
 * for something they cannot change.
 */
object SecurityScore {

    const val POINTS_PER_CHECK = 25
    const val MAX = 100

    data class Inputs(
        val tracking: Boolean,
        val adminActive: Boolean,
        val hasLocation: Boolean,
        val batteryOk: Boolean,
    )

    /** 0..100 in steps of 25. */
    fun of(inputs: Inputs): Int {
        val passed = listOf(inputs.tracking, inputs.adminActive, inputs.hasLocation, inputs.batteryOk)
        return passed.count { it } * POINTS_PER_CHECK
    }

    /** Short label for the score ring: what the number means. */
    fun label(score: Int): String = when {
        score >= 80 -> "PROTECTED"
        score >= 50 -> "PARTIAL"
        else -> "AT RISK"
    }
}
