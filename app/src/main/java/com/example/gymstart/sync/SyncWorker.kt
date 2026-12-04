package com.example.gymstart.sync

import android.content.Context
import androidx.core.content.edit
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.gymstart.auth.data.AuthRepository
import com.example.gymstart.core.util.now
import com.example.gymstart.posture.data.PostureReportDao
import com.example.gymstart.profile.data.ProfileDao
import com.example.gymstart.progress.photos.data.ProgressPhotoDao
import com.example.gymstart.progress.photos.data.ProgressPhotoRepository
import com.example.gymstart.routines.data.RoutineDao
import com.example.gymstart.workout.data.WorkoutDao
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sincroniza Room ↔ Firestore cuando hay red.
 *
 * Estructura en Firestore: users/{uid}/{colección}/{id}
 *
 * Estrategia "gana el más reciente" (last-write-wins por `updatedAt`):
 *  1. PULL: baja los documentos remotos modificados desde la última sincronización y
 *     reemplaza el local solo si el remoto es más nuevo.
 *  2. PUSH: sube los registros con `pendienteSync = true` que siguen siendo los más recientes.
 *
 * En modo invitado no se sincroniza nada.
 */
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val auth: AuthRepository,
    private val firestore: FirebaseFirestore,
    private val profileDao: ProfileDao,
    private val routineDao: RoutineDao,
    private val workoutDao: WorkoutDao,
    private val postureDao: PostureReportDao,
    private val photoDao: ProgressPhotoDao,
    private val photoRepository: ProgressPhotoRepository,
) : CoroutineWorker(appContext, params) {

    private val prefs = appContext.getSharedPreferences("sync", Context.MODE_PRIVATE)

    override suspend fun doWork(): Result {
        val user = auth.currentUserNow() ?: return Result.success()
        if (user.isGuest) return Result.success()
        val uid = user.uid

        return try {
            val startedAt = now()
            val lastPull = prefs.getLong(keyLastPull(uid), 0L)
            pull(uid, lastPull)
            push(uid)
            prefs.edit {
                putLong(keyLastPull(uid), startedAt)
                putLong(keyLastSuccess(uid), now())
            }
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 5) Result.retry() else Result.failure()
        }
    }

    private fun col(uid: String, name: String): CollectionReference =
        firestore.collection("users").document(uid).collection(name)

    private suspend fun changedSince(uid: String, name: String, since: Long): List<Doc> =
        col(uid, name).whereGreaterThan("updatedAt", since).get().await().documents.mapNotNull { it.data }

    // ---------------- PULL ----------------
    // El orden importa: padres antes que hijos por las claves foráneas (rutina → ítems, sesión → series).
    private suspend fun pull(uid: String, since: Long) {
        changedSince(uid, PROFILE, since).forEach { d ->
            val remote = d.toProfile()
            val local = profileDao.get(remote.uid)
            if (local == null || remote.updatedAt > local.updatedAt) profileDao.upsert(remote)
        }
        changedSince(uid, ROUTINES, since).forEach { d ->
            val remote = d.toRoutine()
            val local = routineDao.getRoutine(remote.id)
            if (local == null || remote.updatedAt > local.updatedAt) routineDao.upsertRoutine(remote)
        }
        changedSince(uid, ROUTINE_ITEMS, since).forEach { d ->
            val remote = d.toRoutineItem()
            val local = routineDao.getItem(remote.id)
            if (local == null || remote.updatedAt > local.updatedAt) routineDao.upsertItems(listOf(remote))
        }
        changedSince(uid, SESSIONS, since).forEach { d ->
            val remote = d.toSession()
            val local = workoutDao.getSession(remote.id)
            if (local == null || remote.updatedAt > local.updatedAt) workoutDao.upsertSession(remote)
        }
        changedSince(uid, SETS, since).forEach { d ->
            val remote = d.toSet()
            val local = workoutDao.getSet(remote.id)
            if (local == null || remote.updatedAt > local.updatedAt) workoutDao.upsertSet(remote)
        }
        changedSince(uid, POSTURE, since).forEach { d ->
            val local = postureDao.get(d["id"] as? String ?: return@forEach)
            val remote = d.toPostureReport(localVideo = local?.videoFileName)
            if (local == null || remote.updatedAt > local.updatedAt) postureDao.upsert(remote)
        }
        changedSince(uid, PHOTOS, since).forEach { d ->
            val remote = d.toProgressPhoto()
            val local = photoDao.get(remote.id)
            if (local == null || remote.updatedAt > local.updatedAt) photoRepository.saveFromCloud(remote, d.imageBytes())
        }
    }

    // ---------------- PUSH ----------------
    private suspend fun push(uid: String) {
        profileDao.pendingSync().filter { it.uid == uid }.forEach {
            col(uid, PROFILE).document(it.uid).set(it.toDoc(), SetOptions.merge()).await()
            profileDao.markSynced(it.uid, it.updatedAt)
        }
        routineDao.pendingRoutines().filter { it.ownerId == uid }.forEach {
            col(uid, ROUTINES).document(it.id).set(it.toDoc()).await()
            routineDao.markRoutineSynced(it.id, it.updatedAt)
        }
        routineDao.pendingItems().forEach { item ->
            val owner = routineDao.getRoutine(item.routineId)?.ownerId
            if (owner != uid) return@forEach
            col(uid, ROUTINE_ITEMS).document(item.id).set(item.toDoc(uid)).await()
            routineDao.markItemSynced(item.id, item.updatedAt)
        }
        workoutDao.pendingSessions().filter { it.ownerId == uid }.forEach {
            col(uid, SESSIONS).document(it.id).set(it.toDoc()).await()
            workoutDao.markSessionSynced(it.id, it.updatedAt)
        }
        workoutDao.pendingSets().forEach { set ->
            val owner = workoutDao.getSession(set.sessionId)?.ownerId
            if (owner != uid) return@forEach
            col(uid, SETS).document(set.id).set(set.toDoc(uid)).await()
            workoutDao.markSetSynced(set.id, set.updatedAt)
        }
        postureDao.pendingSync().filter { it.ownerId == uid }.forEach {
            col(uid, POSTURE).document(it.id).set(it.toDoc()).await()
            postureDao.markSynced(it.id, it.updatedAt)
        }
        photoDao.pendingSync().filter { it.ownerId == uid }.forEach {
            val image = if (it.deleted) null else photoRepository.readBytes(it) ?: return@forEach
            col(uid, PHOTOS).document(it.id).set(it.toDoc(image)).await()
            photoDao.markSynced(it.id, it.updatedAt)
        }
    }

    /** Inyectable desde los ViewModels para pedir una sincronización inmediata ("Respaldar ahora"). */
    @Singleton
    class Scheduler @Inject constructor(@ApplicationContext private val context: Context) {
        fun syncNow() {
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(networkConstraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(ONE_TIME, ExistingWorkPolicy.REPLACE, request)
        }

        /**
         * Sincronización automática cuando hay cambios pendientes. No cancela una que ya esté corriendo:
         * se encola después (APPEND_OR_REPLACE) y espera a que haya red gracias a la restricción.
         */
        fun syncWhenOnline() {
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(networkConstraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(ONE_TIME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
        }

        /** true mientras una sincronización está subiendo o bajando datos. */
        val isRunning: Flow<Boolean> = WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(ONE_TIME)
            .map { infos -> infos.any { it.state == WorkInfo.State.RUNNING } }

        /** Hora de la última sincronización completa del usuario, o null si nunca. */
        fun lastSuccess(uid: String): Long? = context.getSharedPreferences("sync", Context.MODE_PRIVATE)
            .getLong(keyLastSuccess(uid), 0L).takeIf { it > 0 }
    }

    companion object {
        private const val PERIODIC = "sync_periodic"
        private const val ONE_TIME = "sync_now"

        private const val PROFILE = "profile"
        private const val ROUTINES = "routines"
        private const val ROUTINE_ITEMS = "routine_items"
        private const val SESSIONS = "sessions"
        private const val SETS = "sets"
        private const val POSTURE = "posture_reports"
        private const val PHOTOS = "progress_photos"

        private fun keyLastPull(uid: String) = "last_pull_$uid"
        private fun keyLastSuccess(uid: String) = "last_success_$uid"

        private val networkConstraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        fun schedulePeriodic(context: Context) {
            val request = PeriodicWorkRequestBuilder<SyncWorker>(6, TimeUnit.HOURS)
                .setConstraints(networkConstraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
