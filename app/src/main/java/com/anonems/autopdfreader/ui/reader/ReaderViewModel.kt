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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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

    // Verrou obligatoire car PdfRenderer ne peut rendre qu'une page à la fois
    private val renderMutex = Mutex()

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
                val startPage = doc.lastPage.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))

                _uiState.value = ReaderUiState.Success(
                    title = doc.title,
                    totalPages = renderer.pageCount,
                    initialPage = startPage
                )
            } catch (e: Exception) {
                _uiState.value = ReaderUiState.Error("Erreur d'ouverture : ${e.message}")
            }
        }
    }

    // Génère l'image d'une page à la volée lorsqu'elle apparaît à l'écran
    suspend fun renderPageBitmap(pageIndex: Int): Bitmap? = withContext(Dispatchers.IO) {
        renderMutex.withLock {
            val renderer = pdfRenderer ?: return@withLock null
            if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@withLock null

            renderer.openPage(pageIndex).use { page ->
                // Facteur 1.5x pour garder une bonne netteté tout en restant rapide
                val width = (page.width * 1.5f).toInt()
                val height = (page.height * 1.5f).toInt()
                val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                Canvas(bmp).drawColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        }
    }

    // Sauvegarde automatiquement la page actuellement visible lors du défilement
    fun updateLastReadPage(pageIndex: Int) {
        val doc = currentDoc ?: return
        if (doc.lastPage == pageIndex) return

        val updatedDoc = doc.copy(
            lastPage = pageIndex,
            lastOpened = System.currentTimeMillis()
        )
        currentDoc = updatedDoc

        viewModelScope.launch {
            pdfDao.upsertPdf(updatedDoc)
        }
    }

    override fun onCleared() {
        super.onCleared()
        pdfRenderer?.close()
        fileDescriptor?.close()
    }
}
