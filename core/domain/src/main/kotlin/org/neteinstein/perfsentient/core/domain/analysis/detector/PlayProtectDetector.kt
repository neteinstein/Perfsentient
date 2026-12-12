package org.neteinstein.perfsentient.core.domain.analysis.detector

import org.neteinstein.perfsentient.core.domain.analysis.AnalysisInput
import org.neteinstein.perfsentient.core.domain.analysis.BehaviorDetector
import org.neteinstein.perfsentient.core.domain.analysis.finding
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.Finding
import org.neteinstein.perfsentient.core.model.Severity

/**
 * "Flagged by Play Protect": Google Play Protect lists the installed app as potentially harmful
 * ([AnalysisInput.harmfulApps], read on the phone through Play services).
 *
 * HIGH for malware, spyware, fraud and the like; MEDIUM for the lower-risk categories (uncommon,
 * spam, data collection). [Finding.detail] is the category name; [Finding.value] its Play code.
 */
class PlayProtectDetector : BehaviorDetector {
    override fun detect(input: AnalysisInput): List<Finding> = input.harmfulApps.mapNotNull { verdict ->
        val app = input.candidate(verdict.packageName) ?: return@mapNotNull null
        val severity = if (verdict.category.isLowerRisk) Severity.MEDIUM else Severity.HIGH
        app.finding(BehaviorType.PLAY_PROTECT_HARMFUL, severity, verdict.category.code.toLong()).copy(detail = verdict.category.name)
    }
}
