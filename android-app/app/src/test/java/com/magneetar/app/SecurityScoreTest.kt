package com.magneetar.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SecurityScoreTest {

    private fun inputs(
        tracking: Boolean = true,
        admin: Boolean = true,
        location: Boolean = true,
        battery: Boolean = true,
    ) = SecurityScore.Inputs(tracking, admin, location, battery)

    @Test
    fun `all four checks pass gives 100`() {
        assertEquals(100, SecurityScore.of(inputs()))
    }

    @Test
    fun `no checks pass gives 0`() {
        assertEquals(
            0,
            SecurityScore.of(inputs(tracking = false, admin = false, location = false, battery = false)),
        )
    }

    @Test
    fun `each check is worth 25 points`() {
        assertEquals(75, SecurityScore.of(inputs(admin = false)))
        assertEquals(75, SecurityScore.of(inputs(battery = false)))
        assertEquals(75, SecurityScore.of(inputs(location = false)))
        assertEquals(75, SecurityScore.of(inputs(tracking = false)))
    }

    @Test
    fun `label follows the score bands`() {
        assertEquals("PROTECTED", SecurityScore.label(100))
        assertEquals("PROTECTED", SecurityScore.label(80))
        assertEquals("PARTIAL", SecurityScore.label(75))
        assertEquals("PARTIAL", SecurityScore.label(50))
        assertEquals("AT RISK", SecurityScore.label(25))
        assertEquals("AT RISK", SecurityScore.label(0))
    }
}
