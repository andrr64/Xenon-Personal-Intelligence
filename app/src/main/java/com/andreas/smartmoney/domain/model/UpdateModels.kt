package com.andreas.smartmoney.domain.model

/**
 * Rilis stabil terbaru dari sumber pembaruan. [version] tanpa awalan "v". [apkUrl] null bila rilis tidak melampirkan APK.
 * [pageUrl] selalu ada dan menunjuk ke halaman rilisnya.
 */
data class ReleaseInfo(
    val version: String,
    val notes: String,
    val pageUrl: String,
    val apkUrl: String?,
) {
    /** Alamat yang dibuka saat tombol unduh ditekan: APK langsung bila ada, kalau tidak halaman rilisnya. */
    val downloadUrl: String get() = apkUrl ?: pageUrl
}
