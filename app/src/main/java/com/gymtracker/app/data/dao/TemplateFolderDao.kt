package com.gymtracker.app.data.dao

import androidx.room.*
import com.gymtracker.app.data.model.TemplateFolder
import kotlinx.coroutines.flow.Flow

@Dao
interface TemplateFolderDao {

    @Insert
    suspend fun insert(folder: TemplateFolder): Long

    @Update
    suspend fun update(folder: TemplateFolder)

    @Delete
    suspend fun delete(folder: TemplateFolder)

    @Query("SELECT * FROM template_folders ORDER BY name COLLATE NOCASE")
    fun getAllFolders(): Flow<List<TemplateFolder>>

    @Query("SELECT * FROM template_folders WHERE name = :name LIMIT 1")
    suspend fun getFolderByName(name: String): TemplateFolder?

    @Query("SELECT * FROM template_folders WHERE id = :id")
    suspend fun getFolderById(id: Long): TemplateFolder?

    @Query("DELETE FROM template_folders")
    suspend fun deleteAll()
}
