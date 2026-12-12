package org.neteinstein.perfsentient.core.domain.analysis.detector

import org.neteinstein.perfsentient.core.domain.analysis.AnalysisInput
import org.neteinstein.perfsentient.core.domain.analysis.BehaviorDetector
import org.neteinstein.perfsentient.core.domain.analysis.finding
import org.neteinstein.perfsentient.core.domain.spyware.StalkerwareCatalog
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.Finding
import org.neteinstein.perfsentient.core.model.Severity

/**
 * "Known spyware": the app is signed with a certificate, or carries a package name, from the
 * bundled stalkerware list ([StalkerwareCatalog]).
 *
 * - signing certificate matches: HIGH (cannot be faked by renaming the app);
 * - package name matches and the app is not from a store: HIGH;
 * - package name matches but the app came from a store: MEDIUM (a store app may reuse a name).
 *
 * [Finding.detail] is the family name; [Finding.value] is 1 for a certificate match, 0 otherwise.
 */
class KnownSpywareDetector(private val catalog: StalkerwareCatalog = StalkerwareCatalog()) : BehaviorDetector {
    override fun detect(input: AnalysisInput): List<Finding> = input.candidates.mapNotNull { app ->
        val match = catalog.match(app.packageName, app.signingCertSha1) ?: return@mapNotNull null
        val severity = if (match.byCertificate || app.isSideloaded) Severity.HIGH else Severity.MEDIUM
        app.finding(BehaviorType.KNOWN_SPYWARE, severity, if (match.byCertificate) 1L else 0L).copy(detail = match.family.name)
    }
}
