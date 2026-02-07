package app.grapheneos.apps.core

import android.content.pm.PackageInfo
import java.security.MessageDigest

fun PackageInfo.hasCompatibleSigner(validCertDigests: Array<ByteArray>): Boolean {
    val info = signingInfo ?: return false
    val currentSigners = info.apkContentsSigners?.map { it.toByteArray() }?.toTypedArray()
        ?: emptyArray()
    val history = if (info.hasMultipleSigners()) {
        null
    } else {
        info.signingCertificateHistory?.map { it.toByteArray() }?.toTypedArray()
    }
    return signingCertificatesMatch(currentSigners, history, validCertDigests)
}

internal fun signingCertificatesMatch(
    currentSignerCertificates: Array<ByteArray>,
    signingCertificateHistory: Array<ByteArray>?,
    validCertDigests: Array<ByteArray>,
): Boolean {
    val sha256 = MessageDigest.getInstance("SHA-256")

    fun matches(certificate: ByteArray): Boolean {
        val digest = sha256.digest(certificate)
        return validCertDigests.any { it.contentEquals(digest) }
    }

    if (currentSignerCertificates.isEmpty()) {
        return false
    }
    if (currentSignerCertificates.size > 1) {
        return currentSignerCertificates.all(::matches)
    }
    if (matches(currentSignerCertificates.single())) {
        return true
    }
    return signingCertificateHistory?.any(::matches) == true
}
