package org.neteinstein.perfsentient.core.domain.usecase

import app.cash.turbine.test
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.ExpectedRole
import org.neteinstein.perfsentient.core.model.IgnoredBehavior
import org.neteinstein.perfsentient.core.model.Severity
import org.neteinstein.perfsentient.core.model.TrustedApp
import org.neteinstein.perfsentient.core.testing.FakeReportRepository
import org.neteinstein.perfsentient.core.testing.FakeTrustedAppsRepository
import org.neteinstein.perfsentient.core.testing.TestData

class ObserveFlaggedAppsUseCaseTest {
    private val reports = FakeReportRepository()
    private val trusted = FakeTrustedAppsRepository()
    private val observe = ObserveFlaggedAppsUseCase(reports, trusted)

    private val yesterday = LocalDate.of(2026, 11, 15)
    private val today = LocalDate.of(2026, 11, 16)

    @Test
    fun `empty when nothing was flagged and nothing is trusted`() = runTest {
        assertEquals(emptyList<Any>(), observe().first())
    }

    @Test
    fun `lists apps flagged in past reports with last date and days flagged`() = runTest {
        reports.save(TestData.report(yesterday, findings = listOf(TestData.finding("old.ads"), TestData.finding("both"))))
        reports.save(TestData.report(today, findings = listOf(TestData.finding("both"), TestData.finding("new.spam"))))

        val apps = observe().first().associateBy { it.packageName }

        assertEquals(setOf("old.ads", "both", "new.spam"), apps.keys)
        assertEquals(yesterday, apps.getValue("old.ads").lastFlagged)
        assertEquals(today, apps.getValue("both").lastFlagged)
        assertEquals(2, apps.getValue("both").daysFlagged)
        assertEquals(1, apps.getValue("new.spam").daysFlagged)
        assertTrue(apps.values.none { it.isTrusted })
    }

    @Test
    fun `keeps the latest finding per behaviour and sorts them by severity`() = runTest {
        reports.save(
            TestData.report(
                yesterday,
                findings = listOf(TestData.finding("app", BehaviorType.BACKGROUND_DATA, Severity.HIGH)),
            ),
        )
        reports.save(
            TestData.report(
                today,
                findings = listOf(
                    TestData.finding("app", BehaviorType.BACKGROUND_DATA, Severity.LOW),
                    TestData.finding("app", BehaviorType.STORAGE_BLOAT, Severity.MEDIUM),
                ),
            ),
        )

        val app = observe().first().single()

        assertEquals(listOf(BehaviorType.STORAGE_BLOAT, BehaviorType.BACKGROUND_DATA), app.findings.map { it.type })
        assertEquals(Severity.LOW, app.findings.last().severity) // today's finding wins over yesterday's
        assertEquals(Severity.MEDIUM, app.worstSeverity)
    }

    @Test
    fun `trusted apps keep their findings and are listed after untrusted ones`() = runTest {
        reports.save(
            TestData.report(
                today,
                findings = listOf(
                    TestData.finding("a.trusted", severity = Severity.HIGH),
                    TestData.finding("b.minor", severity = Severity.LOW),
                    TestData.finding("c.major", severity = Severity.HIGH),
                ),
            ),
        )
        trusted.trust(TrustedApp("a.trusted", "a.trusted"))

        val apps = observe().first()

        assertEquals(listOf("c.major", "b.minor", "a.trusted"), apps.map { it.packageName })
        assertEquals(listOf(false, false, true), apps.map { it.isTrusted })
        assertEquals(Severity.HIGH, apps.last().worstSeverity)
    }

    @Test
    fun `trusted app without findings in the retained history is still listed`() = runTest {
        trusted.trust(TrustedApp("gone.app", "Gone"))

        val app = observe().first().single()

        assertEquals("Gone", app.appLabel)
        assertTrue(app.isTrusted)
        assertTrue(app.findings.isEmpty())
        assertNull(app.worstSeverity)
        assertNull(app.lastFlagged)
        assertEquals(0, app.daysFlagged)
    }

    @Test
    fun `follows allowlist changes`() = runTest {
        reports.save(TestData.report(today, findings = listOf(TestData.finding("chat"))))
        observe().test {
            assertFalse(awaitItem().single().isTrusted)

            trusted.trust(TrustedApp("chat", "Chat"))
            assertTrue(awaitItem().single().isTrusted)

            trusted.untrust("chat")
            assertFalse(awaitItem().single().isTrusted)
        }
    }

    @Test
    fun `ignored behaviours are kept with the app but no longer set its severity`() = runTest {
        reports.save(
            TestData.report(
                today,
                findings = listOf(
                    TestData.finding("music", BehaviorType.PERSISTENT_BACKGROUND, Severity.HIGH),
                    TestData.finding("music", BehaviorType.NOTIFICATION_SPAM, Severity.LOW),
                    TestData.finding("quiet", BehaviorType.BACKGROUND_DATA, Severity.HIGH),
                    TestData.finding("other", BehaviorType.STORAGE_BLOAT, Severity.LOW),
                ),
            ),
        )
        trusted.ignore(IgnoredBehavior("music", "Music", BehaviorType.PERSISTENT_BACKGROUND))
        trusted.ignore(IgnoredBehavior("quiet", "Quiet", BehaviorType.BACKGROUND_DATA))

        val apps = observe().first()

        assertEquals("all-ignored apps go after apps that still count", listOf("music", "other", "quiet"), apps.map { it.packageName })
        val music = apps.first()
        assertEquals(2, music.findings.size)
        assertEquals(setOf(BehaviorType.PERSISTENT_BACKGROUND), music.ignoredBehaviors)
        assertTrue(music.isIgnored(BehaviorType.PERSISTENT_BACKGROUND))
        assertEquals(listOf(BehaviorType.NOTIFICATION_SPAM), music.activeFindings.map { it.type })
        assertEquals(Severity.LOW, music.worstSeverity)
        assertNull(apps.last().worstSeverity)
    }

    @Test
    fun `app with an ignored behaviour but no retained findings is still listed so it can be undone`() = runTest {
        trusted.ignore(IgnoredBehavior("gone.app", "Gone", BehaviorType.HEATS_DEVICE))

        val app = observe().first().single()

        assertEquals("Gone", app.appLabel)
        assertFalse(app.isTrusted)
        assertEquals(setOf(BehaviorType.HEATS_DEVICE), app.ignoredBehaviors)
        assertTrue(app.findings.isEmpty())
    }

    @Test
    fun `behaviours normal for a well-known app come with a suggestion until ignored`() = runTest {
        val sms = "com.google.android.apps.messaging"
        reports.save(
            TestData.report(
                today,
                findings = listOf(
                    TestData.finding(sms, BehaviorType.DATA_THEFT_RISK, Severity.MEDIUM),
                    TestData.finding(sms, BehaviorType.OUT_OF_CONTEXT_ADS, Severity.LOW),
                ),
            ),
        )

        val before = observe().first().single()
        assertEquals(mapOf(BehaviorType.DATA_THEFT_RISK to ExpectedRole.SMS_APP), before.suggestedIgnores)
        assertEquals(before.suggestedIgnores, before.pendingSuggestions)

        trusted.ignore(IgnoredBehavior(sms, "Messages", BehaviorType.DATA_THEFT_RISK))

        assertTrue(observe().first().single().pendingSuggestions.isEmpty())
    }
}
