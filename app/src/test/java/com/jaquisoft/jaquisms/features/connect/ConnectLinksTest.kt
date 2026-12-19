package com.jaquisoft.jaquisms.features.connect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ConnectLinksTest {

    private val validToken = "jqc_ValidToken_1234567890"
    private val host = "jaquisms.jaquisoft.com"

    @Test
    fun `accepts https connect link with token`() {
        val raw = "https://$host/connect?token=$validToken"
        assertEquals(validToken, ConnectLinkParser.extractTokenFromUrl(raw))
        assertEquals(validToken, ConnectLinkParser.extractIdentifier(raw))
    }

    @Test
    fun `accepts connect sub paths with query token`() {
        val raw = "https://$host/connect/confirm?token=$validToken"
        assertEquals(validToken, ConnectLinkParser.extractTokenFromUrl(raw))
    }

    @Test
    fun `accepts generated 54 char QR token in https link`() {
        val generatedToken = "jqc_t" + "a".repeat(24) + "s" + "b".repeat(24)
        assertEquals(54, generatedToken.length)
        val raw = "https://$host/connect?token=$generatedToken"
        assertEquals(generatedToken, ConnectLinkParser.extractTokenFromUrl(raw))
        assertEquals(generatedToken, ConnectLinkParser.extractIdentifier(raw))
        assertEquals(generatedToken, ConnectLinkParser.extractIdentifier(generatedToken))
    }

    @Test
    fun `rejects http links`() {
        val raw = "http://$host/connect?token=$validToken"
        assertNull(ConnectLinkParser.extractTokenFromUrl(raw))
        assertNull(ConnectLinkParser.extractIdentifier(raw))
    }

    @Test
    fun `rejects other hosts and lookalike hosts`() {
        val candidates = listOf(
            "https://evil.example.com/connect?token=$validToken",
            "https://$host.evil.com/connect?token=$validToken",
            "https://evil-$host/connect?token=$validToken",
            "https://jaquisms.api.jaquisoft.com/connect?token=$validToken",
            "https://www.$host/connect?token=$validToken",
            "https://$host@evil.com/connect?token=$validToken",
            "https://jaquisms.jaquisoft.com.evil.com/connect?token=$validToken",
        )
        candidates.forEach { raw ->
            assertNull("should reject $raw", ConnectLinkParser.extractTokenFromUrl(raw))
            assertNull("should reject $raw", ConnectLinkParser.extractIdentifier(raw))
        }
    }

    @Test
    fun `rejects wrong paths`() {
        val candidates = listOf(
            "https://$host/?token=$validToken",
            "https://$host/connectevil?token=$validToken",
            "https://$host/auth/mobile/callback?token=$validToken",
        )
        candidates.forEach { raw ->
            assertNull("should reject $raw", ConnectLinkParser.extractTokenFromUrl(raw))
        }
    }

    @Test
    fun `rejects missing or malformed tokens`() {
        val candidates = listOf(
            "https://$host/connect",
            "https://$host/connect?token=",
            "https://$host/connect?token=short",
            "https://$host/connect?token=notjqc_1234567890",
            "https://$host/connect?token=jqc_bad%20token%20123",
            "https://$host/connect?token=jqc_" + "a".repeat(200),
            "https://$host/connect?token=" + "a".repeat(4096),
            "",
            null,
        )
        candidates.forEach { raw ->
            assertNull("should reject $raw", ConnectLinkParser.extractTokenFromUrl(raw))
        }
    }

    @Test
    fun `accepts raw jqc token only as identifier`() {
        assertEquals(validToken, ConnectLinkParser.extractIdentifier(validToken))
        assertEquals(validToken, ConnectLinkParser.extractIdentifier("  $validToken  "))
        assertNull(ConnectLinkParser.extractTokenFromUrl(validToken))
        assertNull(ConnectLinkParser.extractIdentifier("https://evil.example.com/connect?token=$validToken"))
        assertNull(ConnectLinkParser.extractIdentifier("ABC-DEFGH"))
    }

    @Test
    fun `manual code normalizes to uppercase grouped format`() {
        assertEquals("ABCD-EFGH", ConnectCode.normalize("abcd-efgh"))
        assertEquals("ABCD-EFGH", ConnectCode.normalize("abcd efgh"))
        assertEquals("ABCD-EFGH", ConnectCode.normalize("ABCDEFGH"))
        assertEquals("ABCD-EFGH", ConnectCode.normalize("  ab-cd-ef-gh  "))
    }

    @Test
    fun `manual code rejects ambiguous characters and wrong lengths`() {
        val invalid = listOf(
            "",
            null,
            "ABCD-EFG",
            "ABCD-EFGHJ",
            "ABCD-EFG0",
            "ABCD-EFGO",
            "ABCD-EFG1",
            "ABCD-EFGI",
        )
        invalid.forEach { raw ->
            assertNull("should reject $raw", ConnectCode.normalize(raw))
        }
        // The backend alphabet excludes 0/O/1/I but keeps L.
        assertEquals("ABCD-EFGL", ConnectCode.normalize("abcd-efgl"))
    }

    @Test
    fun `manual code input formatter keeps alphabet and adds dash`() {
        assertEquals("", ConnectCode.formatInput(""))
        assertEquals("AB", ConnectCode.formatInput("ab"))
        assertEquals("ABCD", ConnectCode.formatInput("abcd"))
        assertEquals("ABCD-EFGH", ConnectCode.formatInput("abcdefgh"))
        assertEquals("ABCD-EFGH", ConnectCode.formatInput("abcd-efgh-zzz"))
        assertEquals("ABCD-EFGH", ConnectCode.formatInput("ab0cd1efgohl"))
    }

    @Test
    fun `deep link handler stores only tokens from valid connect links and consume clears them`() {
        val holder = ConnectDeepLinkHolder()
        val handler = ConnectDeepLinkHandler(holder)

        handler.handleIncoming("https://evil.example.com/connect?token=$validToken")
        assertNull(holder.pendingToken.value)

        handler.handleIncoming("http://$host/connect?token=$validToken")
        assertNull(holder.pendingToken.value)

        handler.handleIncoming("https://$host/connect?token=$validToken")
        assertEquals(validToken, holder.pendingToken.value)

        assertEquals(validToken, holder.consume())
        assertNull(holder.pendingToken.value)
    }

    @Test
    fun `flow store keeps the identifier in memory and clears it`() {
        val store = ConnectFlowStore()
        assertNull(store.peek())

        val code = ConnectIdentifier.Code("ABCD-EFGH")
        val token = ConnectIdentifier.Token(validToken)
        assertEquals("Code(***)", code.toString())
        assertEquals("Token(***)", token.toString())

        store.put(code)
        assertEquals(code, store.peek())
        store.put(token)
        assertEquals(token, store.peek())
        store.clear()
        assertNull(store.peek())
    }
}
