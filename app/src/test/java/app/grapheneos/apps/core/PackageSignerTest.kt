package app.grapheneos.apps.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest

class PackageSignerTest {
    private fun digest(certificate: ByteArray): ByteArray {
        return MessageDigest.getInstance("SHA-256").digest(certificate)
    }

    @Test
    fun acceptsCurrentSigner() {
        val current = "current".toByteArray()
        assertTrue(signingCertificatesMatch(arrayOf(current), null, arrayOf(digest(current))))
    }

    @Test
    fun rejectsUnknownSigner() {
        val current = "current".toByteArray()
        val other = "other".toByteArray()
        assertFalse(signingCertificatesMatch(arrayOf(current), null, arrayOf(digest(other))))
    }

    @Test
    fun acceptsSignerFromRotationHistory() {
        val previous = "previous".toByteArray()
        val current = "current".toByteArray()
        assertTrue(signingCertificatesMatch(
            arrayOf(current),
            arrayOf(current, previous),
            arrayOf(digest(previous)),
        ))
    }

    @Test
    fun requiresEveryCurrentSigner() {
        val first = "first".toByteArray()
        val second = "second".toByteArray()
        assertFalse(signingCertificatesMatch(
            arrayOf(first, second),
            null,
            arrayOf(digest(first)),
        ))
        assertTrue(signingCertificatesMatch(
            arrayOf(first, second),
            null,
            arrayOf(digest(first), digest(second)),
        ))
    }
}
