package com.jaquisoft.jaquisms.core.update

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.io.File
import java.security.MessageDigest

object UpdatePolicy {

    const val CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L

    /** Only the public R2 host that serves latest.json and the signed APKs. */
    val TRUSTED_HOSTS = setOf("pub-32f1b85b672b4ec0a1c51cb08dd67067.r2.dev")

    fun shouldCheck(now: Long, lastCheckAt: Long, force: Boolean): Boolean {
        if (force) return true
        if (lastCheckAt <= 0L) return true
        if (now < lastCheckAt) return true
        return now - lastCheckAt >= CHECK_INTERVAL_MS
    }

    fun isTrustedUrl(raw: String): Boolean {
        val url = raw.toHttpUrlOrNull() ?: return false
        return url.scheme == "https" && url.host in TRUSTED_HOSTS
    }

    fun isSha256(raw: String): Boolean =
        raw.length == 64 && raw.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }

    fun isValidManifest(manifest: UpdateManifest): Boolean =
        manifest.version.isNotBlank() &&
            manifest.versionCode > 0 &&
            isTrustedUrl(manifest.downloadUrl) &&
            isSha256(manifest.sha256)

    fun verifySha256(file: File, expected: String): Boolean {
        if (!file.isFile || !isSha256(expected)) return false
        return runCatching {
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { stream ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                while (true) {
                    val read = stream.read(buffer)
                    if (read < 0) break
                    digest.update(buffer, 0, read)
                }
            }
            val actual = digest.digest().joinToString("") { "%02x".format(it) }
            actual.equals(expected, ignoreCase = true)
        }.getOrDefault(false)
    }
}
