package com.jaquisoft.jaquisms.features.connect

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Parses JaquiSMS Connect links and QR payloads. Only the exact https host and
 * `/connect` path are accepted; the token is the only value extracted.
 */
object ConnectLinkParser {
    const val CONNECT_HOST = "jaquisms.jaquisoft.com"
    const val CONNECT_PATH = "/connect"
    const val TOKEN_PREFIX = "jqc_"
    private const val MAX_INPUT_LENGTH = 2048
    private const val MIN_TOKEN_LENGTH = 10
    private const val MAX_TOKEN_LENGTH = 200

    /** Accepts only `https://jaquisms.jaquisoft.com/connect...?token=...`. */
    fun extractTokenFromUrl(raw: String?): String? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty() || value.length > MAX_INPUT_LENGTH) return null
        val url = value.toHttpUrlOrNull() ?: return null
        if (!url.isHttps) return null
        if (url.port != 443) return null
        if (!url.host.equals(CONNECT_HOST, ignoreCase = true)) return null
        if (url.username.isNotEmpty() || url.password.isNotEmpty()) return null
        val path = url.encodedPath
        if (path != CONNECT_PATH && !path.startsWith("$CONNECT_PATH/")) return null
        return validateToken(url.queryParameter("token"))
    }

    /** Minimal validation of a raw `jqc_...` token (backend accepts 10..200 chars). */
    fun validateToken(raw: String?): String? {
        val token = raw?.trim().orEmpty()
        if (token.length !in MIN_TOKEN_LENGTH..MAX_TOKEN_LENGTH) return null
        if (!token.startsWith(TOKEN_PREFIX)) return null
        if (!token.all { it.isLetterOrDigit() || it == '_' || it == '-' }) return null
        return token
    }

    /**
     * Accepts a pasted link (`https://jaquisms.jaquisoft.com/connect?token=...`)
     * or a bare `jqc_` token. Anything else is rejected.
     */
    fun extractIdentifier(raw: String?): String? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        return if (value.contains("://")) extractTokenFromUrl(value) else validateToken(value)
    }
}

/** Manual code input helpers: 8 chars `XXXX-XXXX`, uppercase, unambiguous alphabet. */
object ConnectCode {
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private const val CODE_LENGTH = 8

    /** Normalizes user input to `XXXX-XXXX`, or null when it is not a valid code. */
    fun normalize(raw: String?): String? {
        val input = raw?.uppercase(Locale.ROOT) ?: return null
        val alphanumerics = input.filter { it.isLetterOrDigit() }
        if (alphanumerics.length != CODE_LENGTH) return null
        // Rejects characters outside the unambiguous alphabet (0/O/1/I/L).
        if (alphanumerics.any { it !in ALPHABET }) return null
        return "${alphanumerics.take(4)}-${alphanumerics.drop(4)}"
    }

    /** Formats the text field while typing: uppercase, whitelisted chars, dash after 4. */
    fun formatInput(raw: String): String {
        val cleaned = raw.uppercase(Locale.ROOT)
            .filter { it in ALPHABET }
            .take(CODE_LENGTH)
        return if (cleaned.length > 4) {
            "${cleaned.take(4)}-${cleaned.drop(4)}"
        } else {
            cleaned
        }
    }
}

/** In-memory identifier for the active link flow. Never persisted or logged. */
sealed interface ConnectIdentifier {
    val value: String

    data class Code(override val value: String) : ConnectIdentifier {
        override fun toString(): String = "Code(***)"
    }

    data class Token(override val value: String) : ConnectIdentifier {
        override fun toString(): String = "Token(***)"
    }
}

/**
 * Holds a token received through the App Link until the authenticated nav host
 * (or the connect authorization screen) consumes it. Memory only.
 */
@Singleton
class ConnectDeepLinkHolder @Inject constructor() {
    private val _pendingToken = MutableStateFlow<String?>(null)
    val pendingToken: StateFlow<String?> = _pendingToken.asStateFlow()

    fun store(token: String) {
        val valid = ConnectLinkParser.validateToken(token) ?: return
        _pendingToken.value = valid
    }

    fun consume(): String? = _pendingToken.value.also { _pendingToken.value = null }

    fun clear() {
        _pendingToken.value = null
    }
}

/**
 * Entry point for incoming App Links (`https://jaquisms.jaquisoft.com/connect?token=...`).
 * Stores only a validated token in memory; never logs or persists the link.
 */
@Singleton
class ConnectDeepLinkHandler @Inject constructor(
    private val holder: ConnectDeepLinkHolder,
) {
    fun handleIncoming(raw: String?) {
        val token = ConnectLinkParser.extractTokenFromUrl(raw) ?: return
        holder.store(token)
    }
}

/**
 * Holds the manual code or QR token while the user moves between scanner,
 * resolve, authorize and pending screens. Memory only; cleared on completion
 * and on logout (process death drops it by design).
 */
@Singleton
class ConnectFlowStore @Inject constructor() {
    @Volatile
    private var identifier: ConnectIdentifier? = null

    fun put(value: ConnectIdentifier) {
        identifier = value
    }

    fun peek(): ConnectIdentifier? = identifier

    fun clear() {
        identifier = null
    }
}
