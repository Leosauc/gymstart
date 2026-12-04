package com.example.gymstart.core.di

import android.content.Context
import androidx.room.Room
import com.example.gymstart.core.database.AppDatabase
import com.example.gymstart.core.database.Migrations
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME)
            .addMigrations(*Migrations.ALL)
            .build()

    @Provides fun provideProfileDao(db: AppDatabase) = db.profileDao()
    @Provides fun provideExerciseDao(db: AppDatabase) = db.exerciseDao()
    @Provides fun provideRoutineDao(db: AppDatabase) = db.routineDao()
    @Provides fun provideWorkoutDao(db: AppDatabase) = db.workoutDao()
    @Provides fun providePostureReportDao(db: AppDatabase) = db.postureReportDao()
    @Provides fun provideSyncStatusDao(db: AppDatabase) = db.syncStatusDao()
    @Provides fun provideProgressPhotoDao(db: AppDatabase) = db.progressPhotoDao()
}
