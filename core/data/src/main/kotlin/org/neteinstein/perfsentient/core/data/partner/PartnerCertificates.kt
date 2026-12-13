package org.neteinstein.perfsentient.core.data.partner

/**
 * SHA-256 digests (lowercase hex, no colons) of the certificates that sign genuine SMS Toolbox
 * builds. Perfsentient reads scam warnings only from an SMS Toolbox signed with one of these, and
 * reports a copy signed by anyone else as an impersonation.
 */
internal object PartnerCertificates {
    /**
     * SMS Toolbox's two Google Play certificates (Play Console → App integrity → App signing) and the
     * key that signs its GitHub release APKs (read with `apksigner verify --print-certs`).
     */
    val RELEASE: Set<String> = setOf(
        // Google Play certificates (app signing and upload) from Play Console.
        "708e786cd14428c01ce361c3bc0713d5bb2b3e99691c1cd0ec04e7655cd18bed",
        "63e8ace827b8edb2e680b270f1d581c33b8fd0547b7fcdc678919fa8892d20bf",
        // GitHub release APKs (SMS-Toolbox_v2.0.31.apk / .aab).
        "e9763ab43ea329a44d4d2ad14c91fb991abb815ce7735f6b0d216893ac1f0c21",
    )

    /** The local Android SDK debug key that signs both apps' debug builds. Only used when Perfsentient itself is debuggable. */
    val DEBUG: Set<String> = setOf(
        "c0410202a1a371df5aa54cf9acb9d71ebdfc73dc026449aeee8c39ae689fbd93",
    )
}
