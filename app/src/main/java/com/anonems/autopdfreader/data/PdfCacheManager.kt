package com.anonems.autopdfreader.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

open class PdfCacheManager(private val context: Context) {

    // Copie le PDF choisi vers le dossier interne de l'app et retourne le fichier copié
    suspend fun copyPdfToInternalStorage(uri: Uri): File = withContext(Dispatchers.IO) {
        val fileName = getFileName(uri) ?: "document_${System.currentTimeMillis()}.pdf"
        val cacheFolder = File(context.filesDir, "cached_pdfs").apply {
            if (!exists()) mkdirs()
        }
        val destinationFile = File(cacheFolder, fileName)

        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            FileOutputStream(destinationFile).use { outputStream ->
                inputStream.copyTo(outputStream)
            }
        } ?: throw IllegalStateException("Impossible d'ouvrir le fichier sélectionné")

        destinationFile
    }

    // Récupère le vrai nom du fichier PDF depuis le téléphone
    private fun getFileName(uri: Uri): String? {
        var name: String? = null
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameIndex != -1) {
                name = cursor.getString(nameIndex)
            }
        }
        return name
    }
}
