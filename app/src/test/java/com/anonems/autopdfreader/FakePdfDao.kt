package com.anonems.autopdfreader

import com.anonems.autopdfreader.data.PdfDao
import com.anonems.autopdfreader.data.PdfDocument
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakePdfDao : PdfDao {
    private val docsFlow = MutableStateFlow<List<PdfDocument>>(emptyList())

    override fun getRecentPdfs(): Flow<List<PdfDocument>> {
        return docsFlow.map { list -> list.sortedByDescending { it.lastOpened } }
    }

    override suspend fun getPdfByPath(path: String): PdfDocument? {
        return docsFlow.value.find { it.filePath == path }
    }

    override suspend fun upsertPdf(pdf: PdfDocument) {
        val currentList = docsFlow.value.toMutableList()
        currentList.removeAll { it.filePath == pdf.filePath }
        currentList.add(pdf)
        docsFlow.value = currentList
    }

    override suspend fun deletePdf(path: String) {
        docsFlow.value = docsFlow.value.filterNot { it.filePath == path }
    }
}
