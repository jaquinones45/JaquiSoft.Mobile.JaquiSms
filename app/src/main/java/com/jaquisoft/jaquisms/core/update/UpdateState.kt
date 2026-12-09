package com.jaquisoft.jaquisms.core.update

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState

    data class Available(
        val version: String,
        val sizeBytes: Long?,
        val notesEs: List<String>,
        val notesEn: List<String>,
    ) : UpdateState {
        fun notesFor(language: String): List<String> =
            if (language.startsWith("es", ignoreCase = true)) notesEs else notesEn
    }

    data class Downloading(val version: String, val progress: Float) : UpdateState

    data class Ready(val version: String, val needsPermission: Boolean) : UpdateState

    data class Failed(val reason: UpdateError, val retry: UpdateRetry) : UpdateState
}

enum class UpdateError { NETWORK, DOWNLOAD, CHECKSUM, INSTALLER }

enum class UpdateRetry { CHECK, DOWNLOAD, INSTALL }
