package com.papershield.eyecare.engine

import com.papershield.eyecare.model.EyeCareSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class CircadianCalculatorTest {

    private fun timeAt(hour: Int, minute: Int = 0): Calendar {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    @Test
    fun daytimeReturnsBaselineZero() {
        val settings = EyeCareSettings(rampStartHour = 18, rampPeakHour = 23, morningResetHour = 7)
        assertEquals(0f, CircadianCalculator.computeCircadianFactor(settings, timeAt(12, 0)), 0.001f)
    }

    @Test
    fun eveningMidpointRampsSmoothlyToHalf() {
        val settings = EyeCareSettings(rampStartHour = 18, rampPeakHour = 22, morningResetHour = 7)
        val factor = CircadianCalculator.computeCircadianFactor(settings, timeAt(20, 0))
        assertEquals(0.5f, factor, 0.01f)
    }

    @Test
    fun lateNightStaysAtPeakOne() {
        val settings = EyeCareSettings(rampStartHour = 18, rampPeakHour = 23, morningResetHour = 7)
        assertEquals(1f, CircadianCalculator.computeCircadianFactor(settings, timeAt(23, 30)), 0.001f)
        assertEquals(1f, CircadianCalculator.computeCircadianFactor(settings, timeAt(2, 0)), 0.001f)
    }

    @Test
    fun morningEaseOutInterpolatesAcrossMidnightReset() {
        val settings = EyeCareSettings(rampStartHour = 18, rampPeakHour = 23, morningResetHour = 1)
        // Ease starts at 23:30 (1.5h before 01:00); at 00:15 we are halfway through
        val factor = CircadianCalculator.computeCircadianFactor(settings, timeAt(0, 15))
        assertEquals(0.5f, factor, 0.05f)
    }

    @Test
    fun rampStartAtOrAfterPeakDoesNotSnapInstantly() {
        val settings = EyeCareSettings(rampStartHour = 21, rampPeakHour = 20, morningResetHour = 7)
        // Clamped peak is 22:00, so 21:30 must be halfway instead of snapping to 1f
        val factor = CircadianCalculator.computeCircadianFactor(settings, timeAt(21, 30))
        assertEquals(0.5f, factor, 0.05f)
    }

    @Test
    fun kelvinToWarmFilterColorProducesRedderOutputWithHighBias() {
        val lowBias = CircadianCalculator.kelvinToWarmFilterColor(2700, 0f)
        val highBias = CircadianCalculator.kelvinToWarmFilterColor(2700, 1f)
        val lowGreen = (lowBias shr 8) and 0xFF
        val highGreen = (highBias shr 8) and 0xFF
        assertTrue("Higher rednessBias should reduce green channel", highGreen < lowGreen)
    }
}
