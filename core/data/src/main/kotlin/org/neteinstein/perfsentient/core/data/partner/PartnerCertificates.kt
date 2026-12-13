package org.neteinstein.perfsentient.core.data.partner

/**
 * SHA-256 digests (lowercase hex, no colons) of the certificates that sign genuine SMS Toolbox
 * builds. Perfsentient reads scam warnings only from an SMS Toolbox signed with one of these, and
 * reports a copy signed by anyone else as an impersonation.
 */
internal object PartnerCertificates {
    /**
     * SMS Toolbox's Play app-signing certificate, its upload certificate and the key that signs its
     * GitHub release APKs (Play Console → App integrity, or `apksigner verify -print-certs`).
     * The upload key also signs the GitHub release APKs (read from SMS-Toolbox_v2.0.31.apk/.aab).
     * TODO: add the Play app-signing certificate (Play Console → App integrity → App signing) so that
     * copies installed from Google Play are recognised too.
     */
    val RELEASE: Set<String> = setOf(
        // Upload key, which also signs the GitHub release APKs.
        "e9763ab43ea329a44d4d2ad14c91fb991abb815ce7735f6b0d216893ac1f0c21",
    )

    /** The local Android SDK debug key that signs both apps' debug builds. Only used when Perfsentient itself is debuggable. */
    val DEBUG: Set<String> = setOf(
        "c0410202a1a371df5aa54cf9acb9d71ebdfc73dc026449aeee8c39ae689fbd93",
    )
}
