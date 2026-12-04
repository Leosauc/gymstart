package com.example.gymstart.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.gymstart.exercises.data.ExerciseDao
import com.example.gymstart.exercises.data.ExerciseEntity
import com.example.gymstart.posture.data.PostureReportEntity
import com.example.gymstart.posture.data.PostureReportDao
import com.example.gymstart.profile.data.ProfileDao
import com.example.gymstart.profile.data.ProfileEntity
import com.example.gymstart.progress.photos.data.ProgressPhotoDao
import com.example.gymstart.progress.photos.data.ProgressPhotoEntity
import com.example.gymstart.routines.data.RoutineDao
import com.example.gymstart.routines.data.RoutineEntity
import com.example.gymstart.routines.data.RoutineExerciseEntity
import com.example.gymstart.sync.SyncStatusDao
import com.example.gymstart.workout.data.SessionEntity
import com.example.gymstart.workout.data.SetEntity
import com.example.gymstart.workout.data.WorkoutDao
import androidx.room.AutoMigration

/**
 * CÓMO CAMBIAR LA BASE DE DATOS (sin perder datos de los usuarios):
 *
 * 1. Modifica la @Entity (agrega un campo, una tabla nueva, etc.).
 * 2. Sube `version` en 1 (p. ej. de 1 a 2).
 * 3. Elige la migración:
 *    - Cambio simple (columna nueva con valor por defecto, tabla nueva):
 *        autoMigrations = [AutoMigration(from = 1, to = 2)]
 *    - Cambio complejo (renombrar, borrar, transformar datos):
 *        escribe MIGRATION_1_2 en Migrations.kt y agrégala a Migrations.ALL.
 * 4. Compila: Room genera app/schemas/.../2.json. Súbelo a git junto con el código;
 *    las AutoMigrations lo necesitan para comparar con la versión anterior.
 * 5. Prueba actualizando la app sobre una instalación con datos (sin desinstalar).
 */
@Database(
    entities = [
        ProfileEntity::class,
        ExerciseEntity::class,
        RoutineEntity::class,
        RoutineExerciseEntity::class,
        SessionEntity::class,
        SetEntity::class,
        PostureReportEntity::class,
        ProgressPhotoEntity::class,
    ],
    version = 4,
    autoMigrations = [
        AutoMigration(from = 1, to = 2), // sets.deleted (borrado lógico)
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4), // tabla progress_photos
    ],
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun routineDao(): RoutineDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun postureReportDao(): PostureReportDao
    abstract fun syncStatusDao(): SyncStatusDao
    abstract fun progressPhotoDao(): ProgressPhotoDao

    companion object {
        const val NAME = "gymstart.db"
    }
}
