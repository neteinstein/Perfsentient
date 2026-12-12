package org.neteinstein.perfsentient.core.domain.expected

import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.ExpectedRole
import org.neteinstein.perfsentient.core.model.Finding

/**
 * Well-known apps whose job explains some flagged behaviours: an SMS app reads texts, a watch
 * companion reads notifications all day, a password manager fills forms through accessibility.
 * Perfsentient keeps reporting them (a package name can be copied), but suggests ignoring just
 * those behaviours. Every entry has a source in docs/expected-behaviors-research.md.
 */
class ExpectedBehaviorCatalog(
    private val roles: Map<String, ExpectedRole> = KNOWN_APPS,
    private val expected: Map<ExpectedRole, Set<BehaviorType>> = EXPECTED_BEHAVIORS,
) {
    fun roleOf(packageName: String): ExpectedRole? = roles[packageName]

    /**
     * The behaviours in [findings] that are normal for each app's role, keyed by package. An app
     * with a finding that says it may be a fake ([BLOCKING]) gets no suggestion at all.
     */
    fun suggestionsFor(findings: List<Finding>): Map<String, Map<BehaviorType, ExpectedRole>> = findings
        .groupBy { it.packageName }
        .mapNotNull { (pkg, appFindings) ->
            val role = roles[pkg] ?: return@mapNotNull null
            if (appFindings.any { it.type in BLOCKING }) return@mapNotNull null
            val normal = expected[role].orEmpty()
            val suggested = appFindings.map { it.type }.filter { it in normal }.associateWith { role }
            if (suggested.isEmpty()) null else pkg to suggested
        }
        .toMap()

    companion object {
        /** Signs that the app is not the real one: never suggest ignoring anything then. */
        val BLOCKING: Set<BehaviorType> = setOf(
            BehaviorType.IMPERSONATION,
            BehaviorType.SCAM_LINK_INSTALL,
            BehaviorType.KNOWN_SPYWARE,
            BehaviorType.PLAY_PROTECT_HARMFUL,
        )

        private val BACKGROUND_SYNC = setOf(
            BehaviorType.PERSISTENT_BACKGROUND,
            BehaviorType.BACKGROUND_RESTARTS,
            BehaviorType.UNRESTRICTED_BATTERY,
            BehaviorType.BACKGROUND_DATA,
        )

        val EXPECTED_BEHAVIORS: Map<ExpectedRole, Set<BehaviorType>> = mapOf(
            ExpectedRole.SMS_APP to setOf(
                BehaviorType.DATA_THEFT_RISK,
                BehaviorType.UNRESTRICTED_BATTERY,
                BehaviorType.BACKGROUND_RESTARTS,
            ),
            ExpectedRole.WATCH_COMPANION to BACKGROUND_SYNC + setOf(BehaviorType.DATA_THEFT_RISK, BehaviorType.NIGHT_ACTIVITY),
            ExpectedRole.PHONE_LINK to BACKGROUND_SYNC + BehaviorType.DATA_THEFT_RISK,
            ExpectedRole.PASSWORD_MANAGER to setOf(BehaviorType.ACCESSIBILITY_RISK, BehaviorType.OVERLAY_ABUSE),
            ExpectedRole.AUTOMATION to setOf(
                BehaviorType.ACCESSIBILITY_RISK,
                BehaviorType.DATA_THEFT_RISK,
                BehaviorType.OVERLAY_ABUSE,
                BehaviorType.PERSISTENT_BACKGROUND,
                BehaviorType.BACKGROUND_RESTARTS,
                BehaviorType.UNRESTRICTED_BATTERY,
                BehaviorType.NIGHT_ACTIVITY,
            ),
        )

        val KNOWN_APPS: Map<String, ExpectedRole> = buildMap {
            listOf(
                "com.neteinstein.smsredirect", // SMS Toolbox
                "com.google.android.apps.messaging", // Google Messages
                "com.android.mms", // AOSP / Xiaomi Messaging
                "com.textra", // Textra SMS
                "org.fossify.messages", // Fossify Messages
                "com.moez.QKSMS", // QUIK / QKSMS
                "com.simplemobiletools.smsmessenger", // Simple SMS Messenger
                "com.microsoft.android.smsorganizer", // SMS Organizer
            ).forEach { put(it, ExpectedRole.SMS_APP) }
            listOf(
                "com.google.android.wearable.app", // Wear OS by Google
                "com.google.android.apps.wear.companion", // Google Pixel Watch
                "com.samsung.android.app.watchmanager", // Galaxy Wearable
                "com.garmin.android.apps.connectmobile", // Garmin Connect
                "com.fitbit.FitbitMobile", // Fitbit
                "com.huami.watch.hmwatchmanager", // Zepp (Amazfit)
                "com.xiaomi.wearable", // Mi Fitness
                "com.withings.wiscale2", // Withings
                "fi.polar.polarflow", // Polar Flow
            ).forEach { put(it, ExpectedRole.WATCH_COMPANION) }
            listOf(
                "com.microsoft.appmanager", // Link to Windows
                "org.kde.kdeconnect_tp", // KDE Connect
                "com.pushbullet.android", // Pushbullet
            ).forEach { put(it, ExpectedRole.PHONE_LINK) }
            listOf(
                "com.x8bit.bitwarden", // Bitwarden
                "com.onepassword.android", // 1Password
                "com.lastpass.lpandroid", // LastPass
                "proton.android.pass", // Proton Pass
                "com.dashlane", // Dashlane
                "com.kunzisoft.keepass.free", // KeePassDX
                "com.kunzisoft.keepass.libre", // KeePassDX (libre)
                "keepass2android.keepass2android", // Keepass2Android
            ).forEach { put(it, ExpectedRole.PASSWORD_MANAGER) }
            listOf(
                "net.dinglisch.android.taskerm", // Tasker
                "com.arlosoft.macrodroid", // MacroDroid
                "com.llamalab.automate", // Automate
            ).forEach { put(it, ExpectedRole.AUTOMATION) }
        }
    }
}
