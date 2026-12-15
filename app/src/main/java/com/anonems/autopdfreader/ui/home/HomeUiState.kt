package com.anonems.autopdfreader.ui.home

import com.anonems.autopdfreader.data.PdfDocument

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data object Empty : HomeUiState
    data class Success(val pdfs: List<PdfDocument>) : HomeUiState
    data class Error(val message: String) : HomeUiState
}