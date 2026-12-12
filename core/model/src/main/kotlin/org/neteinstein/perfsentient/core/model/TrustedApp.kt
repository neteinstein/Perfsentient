package org.neteinstein.perfsentient.core.model

/**
 * An app the user marked as trusted (the allowlist). Its findings are left out of reports and
 * do not lower the health score. The [label] is remembered so the app can be listed even after
 * it was uninstalled.
 */
data class TrustedApp(
    val packageName: String,
    val label: String,
)

/**
 * One behaviour of one app that the user chose to ignore, when trusting the whole app would be
 * too much (e.g. a music app that legitimately runs in the background but should still be
 * reported if it starts showing pop-ups). The [label] is remembered for listing.
 */
data class IgnoredBehavior(
    val packageName: String,
    val label: String,
    val type: BehaviorType,
)

/** What the user chose not to see: whole apps, and single behaviours of other apps. */
data class Allowlist(
    val trustedPackages: Set<String> = emptySet(),
    val ignoredBehaviors: Set<IgnoredBehavior> = emptySet(),
) {
    private val ignoredKeys: Set<Pair<String, BehaviorType>> = ignoredBehaviors.mapTo(HashSet()) { it.packageName to it.type }

    fun isTrusted(packageName: String): Boolean = packageName in trustedPackages

    fun isIgnored(packageName: String, type: BehaviorType): Boolean = (packageName to type) in ignoredKeys

    /** True when [finding] should be left out of reports, the score and alerts. */
    fun hides(finding: Finding): Boolean = isTrusted(finding.packageName) || isIgnored(finding.packageName, finding.type)

    companion object {
        val EMPTY = Allowlist()
    }
}

/**
 * What a well-known app is, when that explains a behaviour Perfsentient would otherwise flag: an SMS
 * app reads texts, a watch companion reads notifications and runs in background.
 */
enum class ExpectedRole { SMS_APP, WATCH_COMPANION, PHONE_LINK, PASSWORD_MANAGER, AUTOMATION }
