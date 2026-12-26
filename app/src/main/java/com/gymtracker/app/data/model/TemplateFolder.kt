package com.gymtracker.app.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Dossier regroupant des séances types (ex: PPL, PPLUL, Upper/Lower).
 * Une séance sans dossier (folderId = null) reste à la racine.
 */
@Entity(tableName = "template_folders")
data class TemplateFolder(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)
