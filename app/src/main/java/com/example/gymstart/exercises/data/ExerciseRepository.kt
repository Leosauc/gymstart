package com.example.gymstart.exercises.data

import android.content.Context
import com.example.gymstart.exercises.domain.Exercise
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExerciseRepository @Inject constructor(
    private val dao: ExerciseDao,
    @ApplicationContext private val context: Context,
) {
    fun observeAll(): Flow<List<Exercise>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    suspend fun getAll(): List<Exercise> = dao.getAll().map { it.toDomain() }

    suspend fun get(id: String): Exercise? = dao.get(id)?.toDomain()

    suspend fun getByIds(ids: List<String>): Map<String, Exercise> =
        dao.getByIds(ids).associate { it.id to it.toDomain() }

    /**
     * Carga el catálogo de assets/exercises.json en Room. Se ejecuta en cada arranque:
     * si cambió la versión del catálogo en el JSON, se reemplazan los ejercicios.
     */
    suspend fun seedIfNeeded() = withContext(Dispatchers.IO) {
        val prefs = context.getSharedPreferences("catalog", Context.MODE_PRIVATE)
        val root = JSONObject(context.assets.open(ASSET).bufferedReader().use { it.readText() })
        val version = root.getInt("version")
        if (dao.count() > 0 && prefs.getInt(KEY_VERSION, 0) >= version) return@withContext

        val items = root.getJSONArray("exercises")
        dao.insertAll((0 until items.length()).map { parse(items.getJSONObject(it)) })
        prefs.edit().putInt(KEY_VERSION, version).apply()
    }

    private fun parse(o: JSONObject) = ExerciseEntity(
        id = o.getString("id"),
        name = o.getString("name"),
        primaryMuscles = o.getJSONArray("primaryMuscles").toStringList(),
        secondaryMuscles = o.optJSONArray("secondaryMuscles").toStringList(),
        equipment = o.getString("equipment"),
        difficulty = o.getString("difficulty"),
        pattern = o.getString("pattern"),
        isCompound = o.optBoolean("isCompound", false),
        steps = o.optJSONArray("steps").toStringList(),
        commonMistakes = o.optJSONArray("commonMistakes").toStringList(),
        contraindications = o.optJSONArray("contraindications").toStringList(),
        media = o.optString("media", ""),
    )

    private fun JSONArray?.toStringList(): List<String> =
        if (this == null) emptyList() else (0 until length()).map { getString(it) }

    private companion object {
        const val ASSET = "exercises.json"
        const val KEY_VERSION = "catalog_version"
    }
}
