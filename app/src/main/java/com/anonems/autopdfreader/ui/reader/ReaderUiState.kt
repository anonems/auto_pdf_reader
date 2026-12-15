package com.anonems.autopdfreader.ui.reader

sealed interface ReaderUiState {
    data object Loading : ReaderUiState
    data class Error(val message: String) : ReaderUiState
    data class Success(
        val title: String,
        val totalPages: Int,
        val initialPage: Int // Page à laquelle on s'était arrêté
    ) : ReaderUiState
}
