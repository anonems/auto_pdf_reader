package com.anonems.autopdfreader.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PdfDao {
    // Récupère la liste triée du plus récent au plus ancien en temps réel
    @Query("SELECT * FROM recent_pdfs ORDER BY lastOpened DESC")
    fun getRecentPdfs(): Flow<List<PdfDocument>>

    // Récupère un PDF précis par son chemin
    @Query("SELECT * FROM recent_pdfs WHERE filePath = :path LIMIT 1")
    suspend fun getPdfByPath(path: String): PdfDocument?

    // Insère un nouveau PDF ou met à jour sa page/date s'il existe déjà
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPdf(pdf: PdfDocument)

    // Supprime un PDF de l'historique
    @Query("DELETE FROM recent_pdfs WHERE filePath = :path")
    suspend fun deletePdf(path: String)
}