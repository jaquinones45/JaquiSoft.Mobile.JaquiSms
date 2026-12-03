package com.jaquisoft.jaquisms.core.designsystem

/**
 * Shared UI state model for screen-level data loading. Screens map repository
 * results into one of these states so offline, empty and unauthorized outcomes
 * are handled explicitly instead of being collapsed into a generic spinner.
 */
sealed interface UiState<out T> {
    data object Initial : UiState<Nothing>

    data object Loading : UiState<Nothing>

    data class Refreshing<T>(val data: T) : UiState<T>

    data class Success<T>(val data: T) : UiState<T>

    data class Empty(val message: String) : UiState<Nothing>

    data class Error(val message: String, val code: String? = null) : UiState<Nothing>

    data object Offline : UiState<Nothing>

    data class Unauthorized(val message: String) : UiState<Nothing>
}

fun <T> UiState<T>.dataOrNull(): T? = when (this) {
    is UiState.Success -> data
    is UiState.Refreshing -> data
    else -> null
}

val UiState<*>.isRefreshing: Boolean
    get() = this is UiState.Refreshing