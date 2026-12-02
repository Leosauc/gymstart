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
import com.example.gymstart.routines.data.RoutineDao
import com.example.gymstart.routines.data.RoutineEntity
import com.example.gymstart.routines.data.RoutineExerciseEntity
import com.example.gymstart.workout.data.SessionEntity
import com.example.gymstart.workout.data.SetEntity
import com.example.gymstart.workout.data.WorkoutDao

@Database(
    entities = [
        ProfileEntity::class,
        ExerciseEntity::class,
        RoutineEntity::class,
        RoutineExerciseEntity::class,
        SessionEntity::class,
        SetEntity::class,
        PostureReportEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun routineDao(): RoutineDao
    abstract fun workoutDao(): WorkoutDao
    abstract fun postureReportDao(): PostureReportDao

    companion object {
        const val NAME = "gymstart.db"
    }
}
