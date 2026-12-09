package com.jaquisoft.jaquisms.core.update

import kotlinx.serialization.Serializable

@Serializable
data class UpdateManifest(
    val version: String = "",
    val versionCode: Int = 0,
    val downloadUrl: String = "",
    val sha256: String = "",
    val sizeBytes: Long? = null,
    val releaseNotes: ReleaseNotes? = null,
) {
    @Serializable
    data class ReleaseNotes(
        val es: List<String> = emptyList(),
        val en: List<String> = emptyList(),
    )

    fun notesFor(language: String): List<String> = when {
        language.startsWith("es", ignoreCase = true) -> releaseNotes?.es ?: emptyList()
        else -> releaseNotes?.en ?: emptyList()
    }

    fun isNewerThan(currentVersionCode: Int): Boolean = versionCode > currentVersionCode
}
