package com.anonems.autopdfreader.ui.reader

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anonems.autopdfreader.data.PdfDao
import com.anonems.autopdfreader.data.PdfDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ReaderViewModel(
    private val pdfDao: PdfDao,
    private val filePath: String
) : ViewModel() {

    private val _uiState = MutableStateFlow<ReaderUiState>(ReaderUiState.Loading)
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private var fileDescriptor: ParcelFileDescriptor? = null
    private var pdfRenderer: PdfRenderer? = null
    private var currentDoc: PdfDocument? = null

    init {
        openPdf()
    }

    private fun openPdf() {
        viewModelScope.launch {
            _uiState.value = ReaderUiState.Loading
            try {
                val file = File(filePath)
                if (!file.exists()) {
                    _uiState.value = ReaderUiState.Error("Fichier introuvable dans le cache.")
                    return@launch
                }

                // Récupère les infos et la dernière page lue depuis Room
                val doc = pdfDao.getPdfByPath(filePath) ?: PdfDocument(
                    filePath = filePath,
                    title = file.nameWithoutExtension
                )
                currentDoc = doc

                withContext(Dispatchers.IO) {
                    fileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                    pdfRenderer = PdfRenderer(fileDescriptor!!)
                }

                val renderer = pdfRenderer ?: return@launch
                // Sécurité : s'assurer que la page enregistrée ne dépasse pas le total
                val startPage = doc.lastPage.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                renderPage(startPage)

            } catch (e: Exception) {
                _uiState.value = ReaderUiState.Error("Erreur d'ouverture du PDF : ${e.message}")
            }
        }
    }

    fun nextPage() {
        val state = _uiState.value as? ReaderUiState.Success ?: return
        if (state.currentPage < state.totalPages - 1) {
            renderPage(state.currentPage + 1)
        }
    }

    fun previousPage() {
        val state = _uiState.value as? ReaderUiState.Success ?: return
        if (state.currentPage > 0) {
            renderPage(state.currentPage - 1)
        }
    }

    private fun renderPage(pageIndex: Int) {
        viewModelScope.launch {
            val renderer = pdfRenderer ?: return@launch
            val doc = currentDoc ?: return@launch

            try {
                val bitmap = withContext(Dispatchers.IO) {
                    renderer.openPage(pageIndex).use { page ->
                        // Facteur x2 pour une netteté optimale lors du zoom
                        val width = page.width * 2
                        val height = page.height * 2
                        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        // Fond blanc obligatoire car les PDF sont souvent transparents
                        Canvas(bmp).drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }

                // Sauvegarde automatique de la nouvelle page et de la date dans Room
                val updatedDoc = doc.copy(
                    lastPage = pageIndex,
                    lastOpened = System.currentTimeMillis()
                )
                currentDoc = updatedDoc
                pdfDao.upsertPdf(updatedDoc)

                _uiState.value = ReaderUiState.Success(
                    title = updatedDoc.title,
                    bitmap = bitmap,
                    currentPage = pageIndex,
                    totalPages = renderer.pageCount
                )
            } catch (e: Exception) {
                _uiState.value = ReaderUiState.Error("Impossible d'afficher la page ${pageIndex + 1}")
            }
        }
    }

    // Libère proprement la mémoire à la fermeture de l'écran
    override fun onCleared() {
        super.onCleared()
        pdfRenderer?.close()
        fileDescriptor?.close()
    }
}
