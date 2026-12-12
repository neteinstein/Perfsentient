package org.neteinstein.perfsentient.core.domain.expected

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.ExpectedRole
import org.neteinstein.perfsentient.core.model.SmsPartnerLinks
import org.neteinstein.perfsentient.core.testing.TestData

class ExpectedBehaviorCatalogTest {
    private val catalog = ExpectedBehaviorCatalog()

    @Test
    fun `an SMS app reading texts is suggested to ignore`() {
        val suggestions = catalog.suggestionsFor(listOf(TestData.finding(SmsPartnerLinks.PACKAGE, BehaviorType.DATA_THEFT_RISK)))

        assertEquals(mapOf(SmsPartnerLinks.PACKAGE to mapOf(BehaviorType.DATA_THEFT_RISK to ExpectedRole.SMS_APP)), suggestions)
    }

    @Test
    fun `only the behaviours normal for the role are suggested`() {
        val findings = listOf(
            TestData.finding("com.google.android.apps.messaging", BehaviorType.DATA_THEFT_RISK),
            TestData.finding("com.google.android.apps.messaging", BehaviorType.OUT_OF_CONTEXT_ADS),
            TestData.finding("com.x8bit.bitwarden", BehaviorType.ACCESSIBILITY_RISK),
            TestData.finding("com.x8bit.bitwarden", BehaviorType.DATA_THEFT_RISK),
        )

        val suggestions = catalog.suggestionsFor(findings)

        assertEquals(setOf(BehaviorType.DATA_THEFT_RISK), suggestions.getValue("com.google.android.apps.messaging").keys)
        assertEquals(mapOf(BehaviorType.ACCESSIBILITY_RISK to ExpectedRole.PASSWORD_MANAGER), suggestions.getValue("com.x8bit.bitwarden"))
    }

    @Test
    fun `unknown apps and well-known apps without a matching behaviour get nothing`() {
        val findings = listOf(
            TestData.finding("com.unknown.sms", BehaviorType.DATA_THEFT_RISK),
            TestData.finding("com.garmin.android.apps.connectmobile", BehaviorType.OUT_OF_CONTEXT_ADS),
        )

        assertTrue(catalog.suggestionsFor(findings).isEmpty())
    }

    @Test
    fun `an app that may be a fake gets no suggestion at all`() {
        ExpectedBehaviorCatalog.BLOCKING.forEach { blocking ->
            val findings = listOf(
                TestData.finding(SmsPartnerLinks.PACKAGE, BehaviorType.DATA_THEFT_RISK),
                TestData.finding(SmsPartnerLinks.PACKAGE, blocking),
            )

            assertTrue("$blocking blocks suggestions", catalog.suggestionsFor(findings).isEmpty())
        }
    }

    @Test
    fun `security-critical behaviours are never expected for any role`() {
        val never = setOf(
            BehaviorType.RISKY_INSTALL_SOURCE,
            BehaviorType.IMPERSONATION,
            BehaviorType.SCAM_LINK_INSTALL,
            BehaviorType.REMOTE_ACCESS,
            BehaviorType.DEVICE_ADMIN,
            BehaviorType.CAN_INSTALL_APPS,
            BehaviorType.KNOWN_SPYWARE,
            BehaviorType.PLAY_PROTECT_HARMFUL,
        )

        ExpectedBehaviorCatalog.EXPECTED_BEHAVIORS.forEach { (role, types) ->
            assertTrue("$role must not expect ${types intersect never}", (types intersect never).isEmpty())
        }
    }

    @Test
    fun `roleOf knows SMS Toolbox and nothing about unknown apps`() {
        assertEquals(ExpectedRole.SMS_APP, catalog.roleOf(SmsPartnerLinks.PACKAGE))
        assertNull(catalog.roleOf("com.example.unknown"))
    }

    @Test
    fun `every role has expected behaviours and at least one app`() {
        ExpectedRole.entries.forEach { role ->
            assertTrue("$role has behaviours", ExpectedBehaviorCatalog.EXPECTED_BEHAVIORS[role].orEmpty().isNotEmpty())
            assertTrue("$role has apps", role in ExpectedBehaviorCatalog.KNOWN_APPS.values)
        }
    }
}
