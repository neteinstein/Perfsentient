package org.neteinstein.perfsentient.core.domain.analysis

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.neteinstein.perfsentient.core.domain.analysis.detector.BackgroundRestartsDetector
import org.neteinstein.perfsentient.core.domain.analysis.detector.DeviceHeatDetector
import org.neteinstein.perfsentient.core.domain.analysis.detector.UnusedStorageDetector
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.DeviceIssueType
import org.neteinstein.perfsentient.core.model.Severity
import org.neteinstein.perfsentient.core.model.StandbyBucket
import org.neteinstein.perfsentient.core.model.UsageEventRecord
import org.neteinstein.perfsentient.core.model.UsageEventType
import org.neteinstein.perfsentient.core.testing.TestData.LAUNCHER
import org.neteinstein.perfsentient.core.testing.TestData.SYSTEM_UI
import org.neteinstein.perfsentient.core.testing.TestData.app
import org.neteinstein.perfsentient.core.testing.TestData.bucket
import org.neteinstein.perfsentient.core.testing.TestData.event
import org.neteinstein.perfsentient.core.testing.TestData.responsiveness
import org.neteinstein.perfsentient.core.testing.TestData.resumed
import org.neteinstein.perfsentient.core.testing.TestData.serviceStart
import org.neteinstein.perfsentient.core.testing.TestData.serviceStop
import org.neteinstein.perfsentient.core.testing.TestData.usage
import org.neteinstein.perfsentient.core.testing.TestData.vital

/** Detectors and device checks fed by standby buckets, launch counts, storage stats, battery heat and our own frame timing. */
class NewSignalDetectorsTest {
    private val thresholds = DetectionThresholds()

    // region Launch counts and standby buckets
    @Test
    fun `launch count counts app switches, not returns from the notification shade`() {
        val events = listOf(
            resumed("chat", 0),
            event(SYSTEM_UI, UsageEventType.ACTIVITY_RESUMED, 1 * SEC),
            resumed("chat", 2 * SEC),
            resumed(LAUNCHER, 3 * SEC),
            resumed("chat", 4 * SEC),
        )
        val input = input(apps = listOf(app("chat")), events = events)

        assertEquals(2, input.launchCount("chat"))
        assertEquals(0, input.launchCount("other"))
    }

    @Test
    fun `standby bucket is the latest one reported in the window`() {
        val events = listOf(bucket("app", StandbyBucket.RARE, 5 * SEC), bucket("app", StandbyBucket.ACTIVE, 1 * SEC))
        val input = input(events = events)

        assertEquals(StandbyBucket.RARE, input.standbyBucket("app"))
        assertNull(input.standbyBucket("other"))
        assertTrue(StandbyBucket.RESTRICTED.isRarelyUsed)
        assertTrue(!StandbyBucket.FREQUENT.isRarelyUsed)
    }
    // endregion

    // region Background restarts
    private fun restarts(count: Int, pkg: String = "sync"): List<UsageEventRecord> = (0 until count).flatMap { i ->
        listOf(serviceStart(pkg, i * 10 * MIN), serviceStop(pkg, i * 10 * MIN + 30 * SEC))
    }

    private fun detectRestarts(input: AnalysisInput) = BackgroundRestartsDetector(thresholds).detect(input)

    @Test
    fun `restarts detector flags a barely used app that keeps starting services`() {
        val findings = detectRestarts(input(apps = listOf(app("sync")), events = restarts(30)))

        val finding = findings.single()
        assertEquals(BehaviorType.BACKGROUND_RESTARTS, finding.type)
        assertEquals(Severity.MEDIUM, finding.severity)
        assertEquals(30L, finding.value)
        assertEquals(10, finding.evidence.size)
    }

    @Test
    fun `restarts detector escalates with the count or when the system marked the app rarely used`() {
        assertEquals(Severity.HIGH, detectRestarts(input(apps = listOf(app("sync")), events = restarts(80))).single().severity)

        val rare = restarts(30) + bucket("sync", StandbyBucket.RESTRICTED, 0)
        assertEquals(Severity.HIGH, detectRestarts(input(apps = listOf(app("sync")), events = rare)).single().severity)
    }

    @Test
    fun `restarts detector ignores apps the user opens, few restarts and system apps`() {
        val opened =
            restarts(30) +
                (0 until 5).flatMap { listOf(resumed("sync", 300 * MIN + it * MIN), resumed(LAUNCHER, 300 * MIN + it * MIN + SEC)) }
        assertTrue(detectRestarts(input(apps = listOf(app("sync")), events = opened)).isEmpty())

        val usedLong = input(apps = listOf(app("sync")), events = restarts(30), usage = listOf(usage("sync", foregroundMs = 1 * HOUR)))
        assertTrue(detectRestarts(usedLong).isEmpty())

        assertTrue(detectRestarts(input(apps = listOf(app("sync")), events = restarts(10))).isEmpty())
        assertTrue(detectRestarts(input(apps = listOf(app("sync", system = true)), events = restarts(80))).isEmpty())
    }
    // endregion

    // region Heat
    private fun detectHeat(input: AnalysisInput) = DeviceHeatDetector(thresholds).detect(input)

    /** Samples every 15 minutes for [hours] hours at [temperature], on battery unless [charging]. */
    private fun hotVitals(hours: Int, temperature: Float = 43f, charging: Boolean = false) =
        (0..hours * 4).map { vital(it * 15 * MIN, temperature = temperature, charging = charging, screenOn = false) }

    @Test
    fun `heat detector blames an app running in background while the battery is hot`() {
        val events = listOf(serviceStart("miner", 0), serviceStop("miner", 3 * HOUR))
        val finding = detectHeat(input(apps = listOf(app("miner")), events = events, vitals = hotVitals(3))).single()

        assertEquals(BehaviorType.HEATS_DEVICE, finding.type)
        assertEquals(Severity.HIGH, finding.severity)
        assertEquals(3 * HOUR, finding.value)
        assertTrue(finding.evidence.isNotEmpty())
    }

    @Test
    fun `heat detector reports background heat for less than two hours as medium`() {
        val events = listOf(serviceStart("miner", 0), serviceStop("miner", 1 * HOUR))
        assertEquals(
            Severity.MEDIUM,
            detectHeat(input(apps = listOf(app("miner")), events = events, vitals = hotVitals(3))).single().severity,
        )
    }

    @Test
    fun `heat detector only reports on-screen heat as low, and only when it lasted`() {
        val game = listOf(resumed("game", 0), resumed(LAUNCHER, 1 * HOUR))
        assertEquals(Severity.LOW, detectHeat(input(apps = listOf(app("game")), events = game, vitals = hotVitals(2))).single().severity)

        val brief = listOf(resumed("game", 0), resumed(LAUNCHER, 10 * MIN))
        assertTrue(detectHeat(input(apps = listOf(app("game")), events = brief, vitals = hotVitals(2))).isEmpty())
    }

    @Test
    fun `heat detector ignores cool batteries, charging and system apps`() {
        val events = listOf(serviceStart("miner", 0), serviceStop("miner", 3 * HOUR))
        assertTrue(detectHeat(input(apps = listOf(app("miner")), events = events, vitals = hotVitals(3, temperature = 32f))).isEmpty())
        assertTrue(detectHeat(input(apps = listOf(app("miner")), events = events, vitals = hotVitals(3, charging = true))).isEmpty())
        assertTrue(detectHeat(input(apps = listOf(app("miner", system = true)), events = events, vitals = hotVitals(3))).isEmpty())
        assertTrue(detectHeat(input(apps = listOf(app("miner")), events = events)).isEmpty())
    }
    // endregion

    // region Unused storage
    private val now = 100 * DAY

    private fun detectUnused(input: AnalysisInput) = UnusedStorageDetector(thresholds).detect(input)

    private fun unusedInput(
        vararg apps: org.neteinstein.perfsentient.core.model.AppProfile,
        lastUsed: Map<String, Long> = mapOf("other" to now),
    ) =
        input(apps = apps.toList(), lastUsed = lastUsed, windowEndMs = now)

    @Test
    fun `unused storage detector flags big apps not opened for a month`() {
        val big = app("game", appBytes = 1 * GB, dataBytes = 1 * GB)
        val finding = detectUnused(unusedInput(big, lastUsed = mapOf("game" to now - 45 * DAY))).single()

        assertEquals(BehaviorType.UNUSED_STORAGE, finding.type)
        assertEquals(Severity.LOW, finding.severity)
        assertEquals(2 * GB, finding.value)
        assertEquals(now - 45 * DAY, finding.evidence.single().atMs)
    }

    @Test
    fun `unused storage detector escalates very large apps and handles apps never used`() {
        val huge = app("game", appBytes = 1 * GB, dataBytes = 4 * GB)
        val finding = detectUnused(unusedInput(huge)).single()

        assertEquals(Severity.MEDIUM, finding.severity)
        assertTrue("never used in the look-back: no date to show", finding.evidence.isEmpty())
    }

    @Test
    fun `unused storage detector ignores used, small, new and icon-less apps`() {
        val used = app("game", appBytes = 3 * GB)
        assertTrue(detectUnused(unusedInput(used, lastUsed = mapOf("game" to now - 2 * DAY))).isEmpty())
        assertTrue(detectUnused(unusedInput(app("tiny", appBytes = 100 * MB))).isEmpty())
        assertTrue(detectUnused(unusedInput(app("new", appBytes = 3 * GB, installedAt = now - 5 * DAY))).isEmpty())
        assertTrue(detectUnused(unusedInput(app("keyboard", appBytes = 3 * GB, launcher = false))).isEmpty())
    }

    @Test
    fun `unused storage detector reports nothing without usage access`() {
        assertTrue(detectUnused(unusedInput(app("game", appBytes = 3 * GB), lastUsed = emptyMap())).isEmpty())
    }
    // endregion

    // region Device responsiveness
    private val health = DeviceHealthAnalyzer(thresholds)

    @Test
    fun `janky frames and slow cold starts become device issues`() {
        val samples = listOf(
            responsiveness(1, frames = 200, janky = 40, startupMs = 2_000),
            responsiveness(2, frames = 200, janky = 40, startupMs = 6_000),
            responsiveness(3, frames = 0, startupMs = 5_500),
        )
        val metrics = health.metrics(input(responsiveness = samples))

        assertEquals(20f, metrics.jankyFramePercent)
        assertEquals("median, so one slow start does not dominate", 5_500L, metrics.typicalStartupMs)
        val issues = health.issues(metrics).associateBy { it.type }
        assertEquals(Severity.MEDIUM, issues.getValue(DeviceIssueType.JANKY_UI).severity)
        assertEquals(200L, issues.getValue(DeviceIssueType.JANKY_UI).value)
        assertEquals(Severity.HIGH, issues.getValue(DeviceIssueType.SLOW_APP_START).severity)
    }

    @Test
    fun `responsiveness needs enough frames and is quiet on a smooth phone`() {
        val few = health.metrics(input(responsiveness = listOf(responsiveness(1, frames = 100, janky = 90))))
        assertEquals(0f, few.jankyFramePercent)

        val smooth = health.metrics(input(responsiveness = listOf(responsiveness(1, frames = 1_000, janky = 20, startupMs = 600))))
        assertTrue(health.issues(smooth).none { it.type == DeviceIssueType.JANKY_UI || it.type == DeviceIssueType.SLOW_APP_START })
        assertEquals(0L, health.metrics(input()).typicalStartupMs)
    }

    @Test
    fun `very janky screens are high severity`() {
        val metrics = health.metrics(input(responsiveness = listOf(responsiveness(1, frames = 400, janky = 200))))
        assertEquals(Severity.HIGH, health.issues(metrics).single { it.type == DeviceIssueType.JANKY_UI }.severity)
    }
    // endregion
}
