package com.aira.delhi

import com.aira.delhi.core.theme.AqiGood
import com.aira.delhi.core.theme.AqiModerate
import com.aira.delhi.core.theme.AqiPoor
import com.aira.delhi.core.theme.AqiSatisfactory
import com.aira.delhi.core.theme.AqiSevere
import com.aira.delhi.core.theme.AqiVeryPoor
import com.aira.delhi.core.util.AqiUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class AqiUtilsTest {
    @Test
    fun `indian cpcb categories and colors match breakpoints`() {
        assertEquals("Good", AqiUtils.categoryForAqi(35))
        assertEquals(AqiGood, AqiUtils.colorForAqi(35))

        assertEquals("Satisfactory", AqiUtils.categoryForAqi(85))
        assertEquals(AqiSatisfactory, AqiUtils.colorForAqi(85))

        assertEquals("Moderate", AqiUtils.categoryForAqi(155))
        assertEquals(AqiModerate, AqiUtils.colorForAqi(155))

        assertEquals("Poor", AqiUtils.categoryForAqi(240))
        assertEquals(AqiPoor, AqiUtils.colorForAqi(240))

        assertEquals("Very Poor", AqiUtils.categoryForAqi(360))
        assertEquals(AqiVeryPoor, AqiUtils.colorForAqi(360))

        assertEquals("Severe", AqiUtils.categoryForAqi(430))
        assertEquals(AqiSevere, AqiUtils.colorForAqi(430))
    }

    @Test
    fun `unit conversions format cleanly`() {
        assertEquals("25.0°C", AqiUtils.formatTemperature(25.0, "metric"))
        assertEquals("77.0°F", AqiUtils.formatTemperature(25.0, "imperial"))
        assertEquals("10.0 km/h", AqiUtils.formatWind(10.0, "metric"))
        assertEquals("6.2 mph", AqiUtils.formatWind(10.0, "imperial"))
    }
}
