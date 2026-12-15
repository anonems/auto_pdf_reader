package com.anonems.autopdfreader.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recent_pdfs")
data class PdfDocument(
    @PrimaryKey val filePath: String, // Chemin unique du fichier dans le cache interne
    val title: String,                 // Nom affiché à l'utilisateur
    val lastPage: Int = 0,             // Index de la dernière page lue (0 = page 1)
    val lastOpened: Long = System.currentTimeMillis() // Pour trier du plus récent au plus ancien
)