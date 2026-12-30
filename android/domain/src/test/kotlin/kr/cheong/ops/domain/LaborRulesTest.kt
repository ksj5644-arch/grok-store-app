package kr.cheong.ops.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LaborRulesTest {
    private val config = LaborConfig(mapOf(2026 to 10_000L))

    @Test fun minimumWageFromConfig() {
        assertEquals(10_000L, LaborRules.minimumWage(2026, config))
        assertNull(LaborRules.minimumWage(2024, config))
    }

    @Test fun weeklyHolidayNeedsFifteenHours() {
        assertFalse(LaborRules.weeklyHolidayEligible(14.9, config))
        assertTrue(LaborRules.weeklyHolidayEligible(15.0, config))
    }

    @Test fun breakRules() {
        assertEquals(0, LaborRules.requiredBreakMinutes(3 * 60))
        assertEquals(30, LaborRules.requiredBreakMinutes(4 * 60))
        assertEquals(60, LaborRules.requiredBreakMinutes(8 * 60))
        assertNotNull(LaborRules.breakWarning(5 * 60, 0))
        assertNull(LaborRules.breakWarning(5 * 60, 30))
    }

    @Test fun nightAndOvertime() {
        assertTrue(LaborRules.isNight("21:00", "23:00", config))
        assertFalse(LaborRules.isNight("09:00", "13:00", config))
        assertTrue(LaborRules.isOvertime(9 * 60, 20.0))
        assertFalse(LaborRules.isOvertime(6 * 60, 30.0))
    }

    @Test fun weeklyLimitWarning() {
        val shifts = (1..6).map { ShiftSlice("2026-12-0$it", "09:00", "19:00", 60) }
        val estimate = LaborRules.estimate(shifts, 2026, config)
        assertTrue(estimate.weeklyHours > 52.0)
        assertNotNull(estimate.weeklyLimitWarning)
        assertEquals("추정치 · 실제 급여와 다를 수 있습니다", estimate.label)
    }
}
