package com.example.gymstart.sync

import com.example.gymstart.posture.data.PostureReportEntity
import com.example.gymstart.profile.data.ProfileEntity
import com.example.gymstart.progress.photos.data.ProgressPhotoEntity
import com.example.gymstart.routines.data.RoutineEntity
import com.example.gymstart.routines.data.RoutineExerciseEntity
import com.example.gymstart.workout.data.SessionEntity
import com.example.gymstart.workout.data.SetEntity
import com.google.firebase.firestore.Blob

/** Conversión entidad Room ↔ documento Firestore. Firestore devuelve números como Long o Double. */
internal typealias Doc = Map<String, Any?>

private fun Doc.str(k: String) = this[k] as? String ?: ""
private fun Doc.strOrNull(k: String) = this[k] as? String
private fun Doc.long(k: String) = (this[k] as? Number)?.toLong() ?: 0L
private fun Doc.longOrNull(k: String) = (this[k] as? Number)?.toLong()
private fun Doc.int(k: String) = (this[k] as? Number)?.toInt() ?: 0
private fun Doc.intOrNull(k: String) = (this[k] as? Number)?.toInt()
private fun Doc.double(k: String) = (this[k] as? Number)?.toDouble() ?: 0.0
private fun Doc.bool(k: String) = this[k] as? Boolean ?: false
@Suppress("UNCHECKED_CAST")
private fun Doc.strList(k: String) = (this[k] as? List<String>) ?: emptyList()

// ---- Perfil ----
internal fun ProfileEntity.toDoc(): Doc = mapOf(
    "uid" to uid, "name" to name, "goal" to goal, "level" to level,
    "daysPerWeek" to daysPerWeek, "sessionMinutes" to sessionMinutes, "equipment" to equipment,
    "injuries" to injuries, "acceptedTerms" to acceptedTerms, "units" to units,
    "notificationsEnabled" to notificationsEnabled, "updatedAt" to updatedAt,
)

internal fun Doc.toProfile() = ProfileEntity(
    uid = str("uid"), name = str("name"), goal = str("goal"), level = str("level"),
    daysPerWeek = int("daysPerWeek"), sessionMinutes = int("sessionMinutes"), equipment = str("equipment"),
    injuries = strList("injuries"), acceptedTerms = bool("acceptedTerms"), units = str("units"),
    notificationsEnabled = bool("notificationsEnabled"), updatedAt = long("updatedAt"), pendienteSync = false,
)

// ---- Rutinas ----
internal fun RoutineEntity.toDoc(): Doc = mapOf(
    "id" to id, "ownerId" to ownerId, "name" to name, "split" to split, "profileKey" to profileKey,
    "active" to active, "createdAt" to createdAt, "updatedAt" to updatedAt,
)

internal fun Doc.toRoutine() = RoutineEntity(
    id = str("id"), ownerId = str("ownerId"), name = str("name"), split = str("split"),
    profileKey = str("profileKey"), active = bool("active"), createdAt = long("createdAt"),
    updatedAt = long("updatedAt"), pendienteSync = false,
)

internal fun RoutineExerciseEntity.toDoc(ownerId: String): Doc = mapOf(
    "id" to id, "ownerId" to ownerId, "routineId" to routineId, "dayIndex" to dayIndex, "dayName" to dayName,
    "position" to position, "exerciseId" to exerciseId, "sets" to sets, "repMin" to repMin,
    "repMax" to repMax, "restSeconds" to restSeconds, "updatedAt" to updatedAt,
)

internal fun Doc.toRoutineItem() = RoutineExerciseEntity(
    id = str("id"), routineId = str("routineId"), dayIndex = int("dayIndex"), dayName = str("dayName"),
    position = int("position"), exerciseId = str("exerciseId"), sets = int("sets"), repMin = int("repMin"),
    repMax = int("repMax"), restSeconds = int("restSeconds"), updatedAt = long("updatedAt"), pendienteSync = false,
)

// ---- Entrenamientos ----
internal fun SessionEntity.toDoc(): Doc = mapOf(
    "id" to id, "ownerId" to ownerId, "routineId" to routineId, "dayIndex" to dayIndex, "dayName" to dayName,
    "startedAt" to startedAt, "finishedAt" to finishedAt, "updatedAt" to updatedAt,
)

internal fun Doc.toSession() = SessionEntity(
    id = str("id"), ownerId = str("ownerId"), routineId = str("routineId"), dayIndex = int("dayIndex"),
    dayName = str("dayName"), startedAt = long("startedAt"), finishedAt = longOrNull("finishedAt"),
    updatedAt = long("updatedAt"), pendienteSync = false,
)

internal fun SetEntity.toDoc(ownerId: String): Doc = mapOf(
    "id" to id, "ownerId" to ownerId, "sessionId" to sessionId, "exerciseId" to exerciseId,
    "setNumber" to setNumber, "weightKg" to weightKg, "reps" to reps, "rir" to rir,
    "targetRepMin" to targetRepMin, "targetRepMax" to targetRepMax, "completedAt" to completedAt,
    "deleted" to deleted,
    "type" to type,
    "updatedAt" to updatedAt,
)

internal fun Doc.toSet() = SetEntity(
    id = str("id"), sessionId = str("sessionId"), exerciseId = str("exerciseId"), setNumber = int("setNumber"),
    weightKg = double("weightKg"), reps = int("reps"), rir = intOrNull("rir"),
    targetRepMin = int("targetRepMin"), targetRepMax = int("targetRepMax"), completedAt = long("completedAt"),
    deleted = bool("deleted"),
    type = strOrNull("type") ?: "NORMAL",
    updatedAt = long("updatedAt"), pendienteSync = false,
)

// ---- Reportes de técnica (sin video) ----
internal fun PostureReportEntity.toDoc(): Doc = mapOf(
    "id" to id, "ownerId" to ownerId, "exerciseId" to exerciseId, "createdAt" to createdAt,
    "repCount" to repCount, "summary" to summary, "findingsJson" to findingsJson, "updatedAt" to updatedAt,
    // videoFileName se omite a propósito: el video nunca sale del teléfono.
)

internal fun Doc.toPostureReport(localVideo: String?) = PostureReportEntity(
    id = str("id"), ownerId = str("ownerId"), exerciseId = str("exerciseId"), createdAt = long("createdAt"),
    repCount = int("repCount"), summary = str("summary"), findingsJson = strOrNull("findingsJson") ?: "[]",
    videoFileName = localVideo, updatedAt = long("updatedAt"), pendienteSync = false,
)

// ---- Fotos de progreso ----
// La imagen viaja como Blob (bytes) dentro del mismo documento: Firestore admite hasta 1 MiB por documento
// y cada foto se comprime a menos de 600 KB. Si se borró, se sube sin imagen.
internal fun ProgressPhotoEntity.toDoc(image: ByteArray?): Doc = buildMap {
    put("id", id); put("ownerId", ownerId); put("takenAt", takenAt)
    put("updatedAt", updatedAt); put("deleted", deleted)
    if (!deleted && image != null) put("image", Blob.fromBytes(image))
}

internal fun Doc.toProgressPhoto() = ProgressPhotoEntity(
    id = str("id"), ownerId = str("ownerId"), takenAt = long("takenAt"), fileName = "${str("id")}.jpg",
    updatedAt = long("updatedAt"), pendienteSync = false, deleted = bool("deleted"),
)

internal fun Doc.imageBytes(): ByteArray? = (this["image"] as? Blob)?.toBytes()
