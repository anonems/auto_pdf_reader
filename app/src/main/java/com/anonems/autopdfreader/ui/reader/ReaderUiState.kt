package com.anonems.autopdfreader.ui.reader

import android.graphics.Bitmap

sealed interface ReaderUiState {
    data object Loading : ReaderUiState
    data class Error(val message: String) : ReaderUiState
    data class Success(
        val title: String,
        val bitmap: Bitmap,
        val currentPage: Int, // Index 0 = page 1
        val totalPages: Int
    ) : ReaderUiState
}