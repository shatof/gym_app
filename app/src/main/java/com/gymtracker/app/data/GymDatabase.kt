package com.gymtracker.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.gymtracker.app.data.dao.ExerciseDao
import com.gymtracker.app.data.dao.ExerciseSetDao
import com.gymtracker.app.data.dao.MeasurementDao
import com.gymtracker.app.data.dao.SessionTemplateDao
import com.gymtracker.app.data.dao.TemplateExerciseDao
import com.gymtracker.app.data.dao.WorkoutDao
import com.gymtracker.app.data.model.Exercise
import com.gymtracker.app.data.model.ExerciseSet
import com.gymtracker.app.data.model.Measurement
import com.gymtracker.app.data.model.SessionTemplate
import com.gymtracker.app.data.model.TemplateExercise
import com.gymtracker.app.data.model.Workout

@Database(
    entities = [
        Workout::class,
        Exercise::class,
        ExerciseSet::class,
        SessionTemplate::class,
        TemplateExercise::class,
        Measurement::class
    ],
    version = 6,
    exportSchema = true
)
abstract class GymDatabase : RoomDatabase() {
    
    abstract fun workoutDao(): WorkoutDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun exerciseSetDao(): ExerciseSetDao
    abstract fun sessionTemplateDao(): SessionTemplateDao
    abstract fun templateExerciseDao(): TemplateExerciseDao
    abstract fun measurementDao(): MeasurementDao

    companion object {
        @Volatile
        private var INSTANCE: GymDatabase? = null

        /**
         * v5 -> v6
         *  - exercise_sets.rir : répétitions en réserve (pour l'heuristique de progression)
         *  - workouts.templateId : type de séance, pour retrouver la dernière séance du même type
         */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercise_sets ADD COLUMN rir INTEGER")
                db.execSQL("ALTER TABLE workouts ADD COLUMN templateId INTEGER")
                // Rattacher les séances existantes à leur template par correspondance de nom
                db.execSQL(
                    """
                    UPDATE workouts SET templateId = (
                        SELECT t.id FROM session_templates t WHERE t.name = workouts.name LIMIT 1
                    )
                    WHERE name IS NOT NULL AND name != ''
                    """
                )
            }
        }
        
        fun getDatabase(context: Context): GymDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    GymDatabase::class.java,
                    "gym_tracker_database"
                )
                    .addMigrations(MIGRATION_5_6)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
