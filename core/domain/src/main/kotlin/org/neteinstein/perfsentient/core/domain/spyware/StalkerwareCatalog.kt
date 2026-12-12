package org.neteinstein.perfsentient.core.domain.spyware

/** One stalkerware product (often sold under several names) and what identifies its apps. */
data class SpywareFamily(
    val name: String,
    val packages: Set<String>,
    /** SHA-1 digests (uppercase hex) of the certificates its apps are signed with. */
    val certificates: Set<String>,
)

/** How an installed app matched a [SpywareFamily]. */
data class SpywareMatch(val family: SpywareFamily, val byCertificate: Boolean)

/**
 * Known stalkerware and spyware, bundled with the app (no network): Echap's stalkerware-indicators,
 * regenerated with scripts/update-stalkerware-indicators.py. See docs/known-malware-research.md.
 */
class StalkerwareCatalog(families: List<SpywareFamily> = STALKERWARE_FAMILIES) {
    private val byPackage: Map<String, SpywareFamily> = buildMap {
        families.forEach { family -> family.packages.forEach { putIfAbsent(it, family) } }
    }
    private val byCertificate: Map<String, SpywareFamily> = buildMap {
        families.forEach { family -> family.certificates.forEach { putIfAbsent(it.uppercase(), family) } }
    }

    val familyCount: Int = families.size

    /** The family [packageName] or any of its [certificateSha1]s belongs to; a certificate match wins. */
    fun match(packageName: String, certificateSha1: Set<String>): SpywareMatch? {
        certificateSha1.firstNotNullOfOrNull { byCertificate[it.uppercase()] }?.let { return SpywareMatch(it, byCertificate = true) }
        return byPackage[packageName]?.let { SpywareMatch(it, byCertificate = false) }
    }
}
