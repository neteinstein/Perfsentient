package org.neteinstein.perfsentient.core.domain.usecase

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.neteinstein.perfsentient.core.domain.expected.ExpectedBehaviorCatalog
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.ExpectedRole
import org.neteinstein.perfsentient.core.model.FlaggedApp
import org.neteinstein.perfsentient.core.model.IgnoredBehavior
import org.neteinstein.perfsentient.core.testing.FakeTrustedAppsRepository
import org.neteinstein.perfsentient.core.testing.TestData

class SuggestionUseCasesTest {
    private val sms = "com.google.android.apps.messaging"

    private fun flagged(
        pkg: String,
        types: List<BehaviorType>,
        suggested: Map<BehaviorType, ExpectedRole>,
        trusted: Boolean = false,
        ignored: Set<BehaviorType> = emptySet(),
    ) = FlaggedApp(
        packageName = pkg,
        appLabel = pkg,
        findings = types.map { TestData.finding(pkg, it) },
        lastFlagged = null,
        daysFlagged = 1,
        isTrusted = trusted,
        ignoredBehaviors = ignored,
        suggestedIgnores = suggested,
    )

    @Test
    fun `suggest ignores delegates to the catalogue`() {
        val suggest = SuggestIgnoresUseCase(ExpectedBehaviorCatalog())

        val result = suggest(listOf(TestData.finding(sms, BehaviorType.DATA_THEFT_RISK)))

        assertEquals(mapOf(sms to mapOf(BehaviorType.DATA_THEFT_RISK to ExpectedRole.SMS_APP)), result)
    }

    @Test
    fun `ignore suggested ignores only pending suggestions`() = runTest {
        val repo = FakeTrustedAppsRepository()
        val apps = listOf(
            flagged(
                sms,
                listOf(BehaviorType.DATA_THEFT_RISK, BehaviorType.OUT_OF_CONTEXT_ADS),
                mapOf(BehaviorType.DATA_THEFT_RISK to ExpectedRole.SMS_APP),
            ),
            // Already ignored: nothing left to do.
            flagged(
                "watch",
                listOf(BehaviorType.PERSISTENT_BACKGROUND),
                mapOf(BehaviorType.PERSISTENT_BACKGROUND to ExpectedRole.WATCH_COMPANION),
                ignored = setOf(BehaviorType.PERSISTENT_BACKGROUND),
            ),
            // Trusted apps are already left out.
            flagged(
                "vault",
                listOf(BehaviorType.ACCESSIBILITY_RISK),
                mapOf(BehaviorType.ACCESSIBILITY_RISK to ExpectedRole.PASSWORD_MANAGER),
                trusted = true,
            ),
            // A suggestion for a behaviour with no finding is not pending.
            flagged("link", emptyList(), mapOf(BehaviorType.BACKGROUND_DATA to ExpectedRole.PHONE_LINK)),
        )

        val count = IgnoreSuggestedBehaviorsUseCase(repo)(apps)

        assertEquals(1, count)
        assertEquals(listOf(IgnoredBehavior(sms, sms, BehaviorType.DATA_THEFT_RISK)), repo.ignoredState.value)
    }
}
