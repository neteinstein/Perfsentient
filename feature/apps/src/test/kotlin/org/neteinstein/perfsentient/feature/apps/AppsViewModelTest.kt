package org.neteinstein.perfsentient.feature.apps

import app.cash.turbine.test
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.neteinstein.perfsentient.core.domain.usecase.IgnoreBehaviorUseCase
import org.neteinstein.perfsentient.core.domain.usecase.IgnoreSuggestedBehaviorsUseCase
import org.neteinstein.perfsentient.core.domain.usecase.ObserveFlaggedAppsUseCase
import org.neteinstein.perfsentient.core.domain.usecase.TrustAppUseCase
import org.neteinstein.perfsentient.core.domain.usecase.UnignoreBehaviorUseCase
import org.neteinstein.perfsentient.core.domain.usecase.UntrustAppUseCase
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.Severity
import org.neteinstein.perfsentient.core.testing.FakeReportRepository
import org.neteinstein.perfsentient.core.testing.FakeTrustedAppsRepository
import org.neteinstein.perfsentient.core.testing.MainDispatcherRule
import org.neteinstein.perfsentient.core.testing.TestData
import org.neteinstein.perfsentient.feature.apps.presentation.AppsViewModel

class AppsViewModelTest {
    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    private val reports = FakeReportRepository()
    private val trusted = FakeTrustedAppsRepository()

    private fun viewModel() = AppsViewModel(
        ObserveFlaggedAppsUseCase(reports, trusted),
        TrustAppUseCase(trusted),
        UntrustAppUseCase(trusted),
        IgnoreBehaviorUseCase(trusted),
        UnignoreBehaviorUseCase(trusted),
        IgnoreSuggestedBehaviorsUseCase(trusted),
    )

    @Test
    fun `lists flagged apps and flips them when trusted then un-trusted`() = runTest {
        reports.save(TestData.report(findings = listOf(TestData.finding("adware"))))
        val viewModel = viewModel()
        viewModel.uiState.test {
            var loaded = awaitItem()
            while (loaded.isLoading) loaded = awaitItem() // the initial state may or may not be conflated away
            assertFalse(loaded.apps.single().isTrusted)

            viewModel.onTrustApp("adware", "Adware")
            assertTrue(awaitItem().apps.single().isTrusted)

            viewModel.onUntrustApp("adware")
            val after = awaitItem()
            assertEquals(listOf("adware"), after.apps.map { it.packageName })
            assertFalse(after.apps.single().isTrusted)
        }
    }

    @Test
    fun `ignoring one behaviour keeps the app listed with its other findings, and can be undone`() = runTest {
        val findings = listOf(
            TestData.finding("music", BehaviorType.PERSISTENT_BACKGROUND, Severity.HIGH),
            TestData.finding("music", BehaviorType.NOTIFICATION_SPAM, Severity.LOW),
        )
        reports.save(TestData.report(findings = findings))
        val viewModel = viewModel()
        viewModel.uiState.test {
            var loaded = awaitItem()
            while (loaded.isLoading) loaded = awaitItem()
            assertEquals(Severity.HIGH, loaded.apps.single().worstSeverity)

            viewModel.onIgnoreBehavior("music", "Music", BehaviorType.PERSISTENT_BACKGROUND)
            val ignored = awaitItem().apps.single()
            assertTrue(ignored.isIgnored(BehaviorType.PERSISTENT_BACKGROUND))
            assertFalse(ignored.isTrusted)
            assertEquals(2, ignored.findings.size)
            assertEquals(Severity.LOW, ignored.worstSeverity)

            viewModel.onUnignoreBehavior("music", BehaviorType.PERSISTENT_BACKGROUND)
            assertEquals(Severity.HIGH, awaitItem().apps.single().worstSeverity)
        }
    }

    @Test
    fun `suggested behaviours are counted and ignored in one go`() = runTest {
        val sms = "com.google.android.apps.messaging"
        reports.save(
            TestData.report(
                findings = listOf(
                    TestData.finding(sms, BehaviorType.DATA_THEFT_RISK),
                    TestData.finding(sms, BehaviorType.OUT_OF_CONTEXT_ADS),
                ),
            ),
        )
        val viewModel = viewModel()
        viewModel.uiState.test {
            var loaded = awaitItem()
            while (loaded.isLoading) loaded = awaitItem()
            assertEquals(1, loaded.suggestionCount)

            viewModel.onIgnoreSuggested()
            val after = awaitItem()
            assertEquals(0, after.suggestionCount)
            assertEquals(setOf(BehaviorType.DATA_THEFT_RISK), after.apps.single().ignoredBehaviors)
        }
    }
}
