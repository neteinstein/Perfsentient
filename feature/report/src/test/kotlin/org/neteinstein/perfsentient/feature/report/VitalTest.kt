package org.neteinstein.perfsentient.feature.report

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.neteinstein.perfsentient.core.designsystem.behavior.FixAction
import org.neteinstein.perfsentient.core.model.DeviceMetrics
import org.neteinstein.perfsentient.feature.report.presentation.component.Vital

class VitalTest {
    private val sampled = DeviceMetrics(
        sampleCount = 12,
        drainPerHour = 4.2f,
        screenOffDrainPerHour = 0.8f,
        maxTemperatureC = 38f,
        worstThermalStatus = 0,
        averageMemoryUsedPercent = 61,
        lowMemorySamples = 0,
        totalBackgroundBytes = 0L,
        totalForegroundTimeMs = 0L,
    )

    @Test
    fun `every vital links to the settings screen that breaks it down per app`() {
        assertEquals(FixAction.BATTERY_USAGE, Vital.SCREEN_OFF_DRAIN.settings)
        assertEquals(FixAction.BATTERY_USAGE, Vital.DRAIN.settings)
        assertEquals(FixAction.BATTERY_USAGE, Vital.TEMPERATURE.settings)
        assertEquals(FixAction.ALL_APPS, Vital.MEMORY.settings)
        assertEquals(FixAction.DATA_USAGE, Vital.BACKGROUND_DATA.settings)
        assertEquals(FixAction.ALL_APPS, Vital.SCREEN_TIME.settings)
    }

    @Test
    fun `sampled vitals have no data before the first readings`() {
        listOf(Vital.SCREEN_OFF_DRAIN, Vital.DRAIN, Vital.TEMPERATURE, Vital.MEMORY).forEach {
            assertFalse(it.name, it.hasData(DeviceMetrics.EMPTY))
            assertTrue(it.name, it.hasData(sampled))
            assertTrue(it.name, it.isSampled)
        }
    }

    @Test
    fun `usage totals always have a value and are not sampled`() {
        listOf(Vital.BACKGROUND_DATA, Vital.SCREEN_TIME).forEach {
            assertTrue(it.name, it.hasData(DeviceMetrics.EMPTY))
            assertFalse(it.name, it.isSampled)
        }
    }
}
