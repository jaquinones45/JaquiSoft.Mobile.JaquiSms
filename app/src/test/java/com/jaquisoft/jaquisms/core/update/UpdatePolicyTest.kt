package com.jaquisoft.jaquisms.core.update

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest

class UpdatePolicyTest {

    private val day = UpdatePolicy.CHECK_INTERVAL_MS

    @Test
    fun `checks when there is no previous check`() {
        assertTrue(UpdatePolicy.shouldCheck(now = 1_000L, lastCheckAt = 0L, force = false))
    }

    @Test
    fun `throttles automatic checks for one day`() {
        val last = 10_000_000L

        assertFalse(UpdatePolicy.shouldCheck(last + day - 1, last, force = false))
        assertTrue(UpdatePolicy.shouldCheck(last + day, last, force = false))
    }

    @Test
    fun `manual checks bypass the throttle`() {
        val last = 10_000_000L

        assertTrue(UpdatePolicy.shouldCheck(last + 1_000L, last, force = true))
    }

    @Test
    fun `rechecks when the clock moved backwards`() {
        val last = 10_000_000L

        assertTrue(UpdatePolicy.shouldCheck(last - 5_000L, last, force = false))
    }

    @Test
    fun `only https urls on the trusted r2 host are accepted`() {
        assertTrue(
            UpdatePolicy.isTrustedUrl(
                "https://pub-32f1b85b672b4ec0a1c51cb08dd67067.r2.dev/jaquisms/latest.json",
            ),
        )
        assertFalse(
            UpdatePolicy.isTrustedUrl(
                "http://pub-32f1b85b672b4ec0a1c51cb08dd67067.r2.dev/jaquisms/latest.json",
            ),
        )
        assertFalse(UpdatePolicy.isTrustedUrl("https://evil.example/jaquisms/latest.json"))
        assertFalse(UpdatePolicy.isTrustedUrl("not a url"))
    }

    @Test
    fun `sha256 format validation`() {
        assertTrue(UpdatePolicy.isSha256("a".repeat(64)))
        assertTrue(UpdatePolicy.isSha256("6C0C7F5023F7C96C1C45BB1B1B10DAD7ED11363331519BD60ECF8D3102CD6132"))
        assertFalse(UpdatePolicy.isSha256("a".repeat(63)))
        assertFalse(UpdatePolicy.isSha256("z".repeat(64)))
    }

    @Test
    fun `verifies the checksum of a downloaded file`() {
        val file = Files.createTempFile("jaquisms-update", ".apk").toFile()
        try {
            file.writeBytes(byteArrayOf(1, 2, 3, 4, 5))
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(file.readBytes())
                .joinToString("") { "%02x".format(it) }

            assertTrue(UpdatePolicy.verifySha256(file, digest))
            assertFalse(UpdatePolicy.verifySha256(file, "0".repeat(64)))
        } finally {
            file.delete()
        }
    }

    @Test
    fun `rejects files that do not exist`() {
        assertFalse(UpdatePolicy.verifySha256(File("missing-update.apk"), "a".repeat(64)))
    }
}
