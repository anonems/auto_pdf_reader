package com.anonems.autopdfreader.ui.home

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anonems.autopdfreader.data.PdfCacheManager
import com.anonems.autopdfreader.data.PdfDao
import com.anonems.autopdfreader.data.PdfDocument
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class HomeViewModel(
    private val pdfDao: PdfDao,
    private val cacheManager: PdfCacheManager
) : ViewModel() {

    private val _uiState = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        observeRecentPdfs()
    }

    private fun observeRecentPdfs() {
        viewModelScope.launch {
            pdfDao.getRecentPdfs()
                .catch { e ->
                    _uiState.value = HomeUiState.Error("Erreur base de données : ${e.message}")
                }
                .collect { list ->
                    _uiState.value = if (list.isEmpty()) {
                        HomeUiState.Empty
                    } else {
                        HomeUiState.Success(list)
                    }
                }
        }
    }

    // Appelé quand l'utilisateur sélectionne un PDF sur le téléphone
    fun importPdf(uri: Uri, onImported: (String) -> Unit) {
        viewModelScope.launch {
            _uiState.value = HomeUiState.Loading
            try {
                val cachedFile = cacheManager.copyPdfToInternalStorage(uri)
                val existingDoc = pdfDao.getPdfByPath(cachedFile.absolutePath)

                // Conserve la dernière page lue si le fichier existait déjà en cache
                val docToSave = PdfDocument(
                    filePath = cachedFile.absolutePath,
                    title = cachedFile.nameWithoutExtension,
                    lastPage = existingDoc?.lastPage ?: 0,
                    lastOpened = System.currentTimeMillis()
                )
                pdfDao.upsertPdf(docToSave)
                onImported(cachedFile.absolutePath)
            } catch (e: Exception) {
                _uiState.value = HomeUiState.Error("Impossible d'importer ce PDF")
            }
        }
    }
}
