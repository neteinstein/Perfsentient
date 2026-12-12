package org.neteinstein.perfsentient.core.model

import java.time.LocalDate

enum class Severity(val weight: Int) {
    LOW(weight = 2),
    MEDIUM(weight = 7),
    HIGH(weight = 15),
}

/** Misbehaviours we can detect, each backed by a detector in core:domain. */
enum class BehaviorType {
    /** Brief full-screen activities shown on top of other apps (disruptive / out-of-context ads). */
    OUT_OF_CONTEXT_ADS,

    /** Activities launched right after a phone call ends ("after-call" ads). */
    AFTER_CALL_ADS,

    /** Can draw over other apps and shows signs of using it while the user is elsewhere. */
    OVERLAY_ABUSE,

    /** Has no launcher icon yet is active in the background. */
    HIDDEN_ICON,

    /** Foreground service running for hours while the user barely opens the app. */
    PERSISTENT_BACKGROUND,

    /** Wakes up / launches screens while the screen is off at night. */
    NIGHT_ACTIVITY,

    /** Transfers lots of data while in background. */
    BACKGROUND_DATA,

    /** Posts an unusual number of notifications. */
    NOTIFICATION_SPAM,

    /** Holds an enabled accessibility service (can read & control the screen). */
    ACCESSIBILITY_RISK,

    /** Registered as device administrator (hard to uninstall). */
    DEVICE_ADMIN,

    /** Repeatedly froze and triggered "App isn't responding" (ANR). Needs the optional system-log access. */
    APP_NOT_RESPONDING,

    /** Repeatedly crashed. Needs the optional system-log access. */
    APP_CRASHES,

    /** Exempt from battery optimisations while working heavily in background. */
    UNRESTRICTED_BATTERY,

    /** Very large cache footprint. */
    STORAGE_BLOAT,

    /** Not from a store: installed from a link in a chat or email, or a downloaded file, with risky access. */
    RISKY_INSTALL_SOURCE,

    /** Can read text messages or notifications, where one-time codes arrive. */
    DATA_THEFT_RISK,

    /** A remote-access app installed recently: scammers ask victims to install one during a call. */
    REMOTE_ACCESS,

    /** Not from a store, yet named like a well-known app or a system component. */
    IMPERSONATION,

    /** Allowed to install other apps. */
    CAN_INSTALL_APPS,

    /** Installed from outside a store shortly after SMS Toolbox flagged a scam text with a link. */
    SCAM_LINK_INSTALL,

    /** Keeps starting background work (foreground services) although the user hardly opens it. */
    BACKGROUND_RESTARTS,

    /** Was running while the battery was hot, mostly while not on screen. */
    HEATS_DEVICE,

    /** Takes a lot of storage yet has not been opened for weeks. */
    UNUSED_STORAGE,

    /** Matches a known stalkerware / spyware app by package name or signing certificate (bundled list). */
    KNOWN_SPYWARE,

    /** Google Play Protect lists the app as potentially harmful (malware, spyware, fraud, ...). */
    PLAY_PROTECT_HARMFUL,
}

/** Where a sideloaded app came from, stored as [Finding.value] of [BehaviorType.RISKY_INSTALL_SOURCE]. */
enum class InstallChannel {
    MESSAGING,
    BROWSER,
    FILE,
}

/** What an app can read, stored as a bit mask in [Finding.value] of [BehaviorType.DATA_THEFT_RISK]. */
object ReadableData {
    const val NOTIFICATIONS = 1L
    const val TEXT_MESSAGES = 2L
}

/** One observed moment behind a finding, and the other app involved when there is one. */
data class Evidence(
    val atMs: Long,
    /** e.g. the app a pop-up interrupted, the dialer before an after-call ad, the chat app an APK came from. */
    val relatedPackage: String? = null,
    val relatedLabel: String? = null,
)

/**
 * A misbehaviour detected for one app.
 * [value] meaning depends on [type] (ms, bytes or count) – see presentation mapping.
 * [evidence] holds up to [MAX_EVIDENCE] moments, newest first.
 */
data class Finding(
    val packageName: String,
    val appLabel: String,
    val type: BehaviorType,
    val severity: Severity,
    val value: Long,
    val evidence: List<Evidence> = emptyList(),
    /** A name that explains the finding, e.g. the spyware family it matched. Null for most behaviours. */
    val detail: String? = null,
) {
    companion object {
        const val MAX_EVIDENCE = 10
    }
}

enum class DeviceIssueType {
    SCREEN_OFF_DRAIN,
    HIGH_TEMPERATURE,
    THERMAL_THROTTLING,
    MEMORY_PRESSURE,

    /** No PIN, pattern or password: anyone holding the phone can use it. */
    NO_SCREEN_LOCK,

    /** The security patch is months old. */
    OUTDATED_SECURITY_PATCH,

    /** USB debugging is on. */
    USB_DEBUGGING,

    /** Even a light app (Perfsentient itself) stutters: many frames missed their deadline. */
    JANKY_UI,

    /** Even a light app (Perfsentient itself) takes long to open from scratch. */
    SLOW_APP_START,
}

data class DeviceIssue(
    val type: DeviceIssueType,
    val severity: Severity,
    /**
     * Scaled value: drain in 1/10 %/h, temperature in 1/10 °C, thermal status, low-memory samples,
     * days since the security patch, janky frames in 1/10 %, start-up time in ms.
     */
    val value: Long,
)

data class DeviceMetrics(
    val sampleCount: Int,
    /** Average battery drain while discharging, in percent per hour. */
    val drainPerHour: Float,
    /** Average battery drain while the screen was off, in percent per hour. */
    val screenOffDrainPerHour: Float,
    val maxTemperatureC: Float,
    val worstThermalStatus: Int,
    val averageMemoryUsedPercent: Int,
    val lowMemorySamples: Int,
    val totalBackgroundBytes: Long,
    val totalForegroundTimeMs: Long,
    /** Share of Perfsentient's own frames that missed their deadline; 0 when too few were drawn. */
    val jankyFramePercent: Float = 0f,
    /** Median cold start of Perfsentient, in ms; 0 when it was not started from scratch in the window. */
    val typicalStartupMs: Long = 0L,
) {
    companion object {
        val EMPTY = DeviceMetrics(0, 0f, 0f, 0f, 0, 0, 0, 0L, 0L)
    }
}

enum class Verdict { GOOD, FAIR, POOR }

/** Groups findings per app so the UI can render one card per offender. */
data class AppAssessment(
    val packageName: String,
    val appLabel: String,
    val findings: List<Finding>,
) {
    val worstSeverity: Severity get() = findings.maxOf { it.severity }
    val penalty: Int get() = findings.sumOf { it.severity.weight }
}

data class DailyReport(
    val date: LocalDate,
    val generatedAt: Long,
    val score: Int,
    val verdict: Verdict,
    val metrics: DeviceMetrics,
    val deviceIssues: List<DeviceIssue>,
    val findings: List<Finding>,
    val appsAnalysed: Int,
    /** Apps whose findings were left out because the user trusts them. Computed on read, never stored. */
    val hiddenTrustedApps: Int = 0,
    /** Findings left out because the user ignores that behaviour for that app. Computed on read, never stored. */
    val hiddenIgnoredFindings: Int = 0,
    /** Estimated battery use per app. Not a finding: trusted apps stay in it. */
    val battery: BatteryBreakdown = BatteryBreakdown.EMPTY,
    /** Scam texts SMS Toolbox flagged in the window, when it is connected. Does not affect the score. */
    val scamMessages: ScamMessageSummary? = null,
) {
    val offenders: List<AppAssessment>
        get() = findings
            .groupBy { it.packageName }
            .map { (pkg, list) -> AppAssessment(pkg, list.first().appLabel, list.sortedByDescending { it.severity }) }
            .sortedWith(compareByDescending<AppAssessment> { it.worstSeverity }.thenByDescending { it.penalty })
}

/**
 * An app that was flagged in the retained report history (or is on the allowlist, or has an
 * ignored behaviour), with its [isTrusted] state. Used by the Apps tab. [findings] holds the
 * latest finding per behaviour type, ignored ones included; it is empty for an app that is no
 * longer in any retained report.
 */
data class FlaggedApp(
    val packageName: String,
    val appLabel: String,
    val findings: List<Finding>,
    val lastFlagged: LocalDate?,
    val daysFlagged: Int,
    val isTrusted: Boolean,
    /** Behaviours the user ignores for this app; they are left out of reports and the score. */
    val ignoredBehaviors: Set<BehaviorType> = emptySet(),
    /** Behaviours that are normal for what this well-known app is (an SMS app reading texts), and why. */
    val suggestedIgnores: Map<BehaviorType, ExpectedRole> = emptyMap(),
) {
    /** [suggestedIgnores] the user can still act on: found, not ignored yet, and the app is not trusted. */
    val pendingSuggestions: Map<BehaviorType, ExpectedRole>
        get() = if (isTrusted) {
            emptyMap()
        } else {
            suggestedIgnores.filterKeys { type -> type !in ignoredBehaviors && findings.any { it.type == type } }
        }

    /** The findings whose behaviour is not ignored (a trusted app keeps them; [isTrusted] says it is left out). */
    val activeFindings: List<Finding>
        get() = findings.filterNot { it.type in ignoredBehaviors }

    /** Worst severity among [activeFindings]; null when every behaviour is ignored or nothing was found. */
    val worstSeverity: Severity? get() = activeFindings.maxOfOrNull { it.severity }

    fun isIgnored(type: BehaviorType): Boolean = type in ignoredBehaviors
}
