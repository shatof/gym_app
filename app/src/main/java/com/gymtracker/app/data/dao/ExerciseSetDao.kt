package com.gymtracker.app.data.dao

import androidx.room.*
import com.gymtracker.app.data.model.ExerciseSet
import com.gymtracker.app.data.model.HistoricalSet
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseSetDao {
    
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(exerciseSet: ExerciseSet): Long
    
    @Update
    suspend fun update(exerciseSet: ExerciseSet)
    
    @Delete
    suspend fun delete(exerciseSet: ExerciseSet)
    
    @Query("SELECT * FROM exercise_sets WHERE exerciseId = :exerciseId ORDER BY setNumber")
    fun getSetsForExercise(exerciseId: Long): Flow<List<ExerciseSet>>
    
    @Query("SELECT * FROM exercise_sets WHERE id = :setId")
    suspend fun getSetById(setId: Long): ExerciseSet?
    
    @Query("SELECT MAX(setNumber) FROM exercise_sets WHERE exerciseId = :exerciseId")
    suspend fun getMaxSetNumber(exerciseId: Long): Int?
    
    @Query("UPDATE exercise_sets SET isCompleted = :completed WHERE id = :setId")
    suspend fun updateSetCompletion(setId: Long, completed: Boolean)
    
    @Query("UPDATE exercise_sets SET reps = :reps, weight = :weight, miorep = :miorep WHERE id = :setId")
    suspend fun updateSetValues(setId: Long, reps: Int, weight: Float, miorep: Int?)

    /**
     * Met à jour les champs saisis pendant la séance, sans toucher à isCompleted :
     * une écriture différée ne peut donc plus « décocher » une série validée
     * entre-temps.
     */
    @Query("UPDATE exercise_sets SET reps = :reps, weight = :weight, miorep = :miorep, rir = :rir WHERE id = :setId")
    suspend fun updateSetFields(setId: Long, reps: Int, weight: Float, miorep: Int?, rir: Int?)
    
    @Query("""
        SELECT es.* FROM exercise_sets es
        INNER JOIN exercises e ON es.exerciseId = e.id
        INNER JOIN workouts w ON e.workoutId = w.id
        WHERE e.name = :exerciseName AND w.isCompleted = 1
        ORDER BY w.date DESC
    """)
    fun getSetsForExerciseByName(exerciseName: String): Flow<List<ExerciseSet>>
    
    @Query("DELETE FROM exercise_sets WHERE exerciseId = :exerciseId")
    suspend fun deleteAllSetsForExercise(exerciseId: Long)

    /**
     * Récupère les dernières valeurs (poids, reps, miorep) pour un exercice donné
     * basé sur les séances complétées
     */
    @Query("""
        SELECT es.* FROM exercise_sets es
        INNER JOIN exercises e ON es.exerciseId = e.id
        INNER JOIN workouts w ON e.workoutId = w.id
        WHERE e.name = :exerciseName 
        AND w.isCompleted = 1 
        AND es.isCompleted = 1
        ORDER BY w.date DESC, es.setNumber DESC
        LIMIT 1
    """)
    suspend fun getLastCompletedSetByExerciseName(exerciseName: String): ExerciseSet?

    /**
     * Récupère TOUTES les séries de la dernière séance complétée pour un exercice donné
     */
    @Query("""
        SELECT es.* FROM exercise_sets es
        INNER JOIN exercises e ON es.exerciseId = e.id
        INNER JOIN workouts w ON e.workoutId = w.id
        WHERE e.name = :exerciseName 
        AND w.isCompleted = 1
        AND w.id = (
            SELECT w2.id FROM workouts w2
            INNER JOIN exercises e2 ON e2.workoutId = w2.id
            WHERE e2.name = :exerciseName AND w2.isCompleted = 1
            ORDER BY w2.date DESC
            LIMIT 1
        )
        ORDER BY es.setNumber ASC
    """)
    suspend fun getAllSetsFromLastWorkoutByExerciseName(exerciseName: String): List<ExerciseSet>

    /**
     * Historique brut d'un exercice : toutes les séries des séances terminées,
     * avec le contexte de la séance (type, nom, date) pour pouvoir filtrer
     * ensuite sur « la dernière séance du même type ».
     */
    @Query("""
        SELECT w.id AS workoutId,
               w.date AS workoutDate,
               w.name AS workoutName,
               w.templateId AS templateId,
               es.setNumber AS setNumber,
               es.reps AS reps,
               es.weight AS weight,
               es.miorep AS miorep,
               es.rir AS rir,
               es.isCompleted AS isCompleted
        FROM exercise_sets es
        INNER JOIN exercises e ON es.exerciseId = e.id
        INNER JOIN workouts w ON e.workoutId = w.id
        WHERE e.name = :exerciseName COLLATE NOCASE
          AND w.isCompleted = 1
          AND w.id != :excludeWorkoutId
        ORDER BY w.date DESC, es.setNumber ASC
    """)
    suspend fun getHistoryForExercise(exerciseName: String, excludeWorkoutId: Long): List<HistoricalSet>
}
