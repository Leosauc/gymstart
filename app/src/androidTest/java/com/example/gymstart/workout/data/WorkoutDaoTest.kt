package com.example.gymstart.workout.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.gymstart.core.database.AppDatabase
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Consultas del DAO de entrenamientos contra una base de datos real en memoria. */
@RunWith(AndroidJUnit4::class)
class WorkoutDaoTest {

    private lateinit var db: AppDatabase
    private lateinit var dao: WorkoutDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.workoutDao()
    }

    @After
    fun tearDown() = db.close()

    private fun session(id: String, startedAt: Long, finished: Boolean = true) = SessionEntity(
        id = id, ownerId = "u1", routineId = "r1", dayIndex = 0, dayName = "Día A",
        startedAt = startedAt, finishedAt = if (finished) startedAt + 3_600_000 else null,
        updatedAt = startedAt, pendienteSync = false,
    )

    private fun set(id: String, sessionId: String, weight: Double, type: String = "NORMAL", deleted: Boolean = false) =
        SetEntity(
            id = id, sessionId = sessionId, exerciseId = "sentadilla", setNumber = 1,
            weightKg = weight, reps = 8, rir = 2, targetRepMin = 8, targetRepMax = 12,
            completedAt = 0, type = type, deleted = deleted, updatedAt = 0, pendienteSync = false,
        )

    @Test
    fun el_historial_no_incluye_calentamientos_ni_series_borradas() = runBlocking {
        dao.upsertSession(session("s1", startedAt = 1_000))
        dao.upsertSets(
            listOf(
                set("calentamiento", "s1", 20.0, type = "WARMUP"),
                set("borrada", "s1", 100.0, deleted = true),
                set("trabajo", "s1", 60.0),
                set("fallo", "s1", 60.0, type = "FAILURE"),
            )
        )

        val ids = dao.history("u1", "sentadilla").map { it.id }.toSet()

        assertEquals(setOf("trabajo", "fallo"), ids)
    }

    @Test
    fun el_historial_ignora_sesiones_sin_terminar() = runBlocking {
        dao.upsertSession(session("abierta", startedAt = 1_000, finished = false))
        dao.upsertSet(set("x", "abierta", 60.0))

        assertTrue(dao.history("u1", "sentadilla").isEmpty())
    }

    @Test
    fun la_ultima_vez_es_la_sesion_terminada_mas_reciente_sin_contar_la_actual() = runBlocking {
        dao.upsertSession(session("vieja", startedAt = 1_000))
        dao.upsertSession(session("reciente", startedAt = 2_000))
        dao.upsertSession(session("actual", startedAt = 3_000))
        dao.upsertSets(
            listOf(
                set("v", "vieja", 50.0),
                set("r", "reciente", 55.0),
                set("r-cal", "reciente", 20.0, type = "WARMUP"),
                set("a", "actual", 60.0),
            )
        )

        val last = dao.lastSetsFor("u1", "sentadilla", excludeSessionId = "actual")

        assertEquals(listOf("r"), last.map { it.id })
    }

    @Test
    fun borrar_una_serie_la_marca_para_sincronizar_en_vez_de_eliminarla() = runBlocking {
        dao.upsertSession(session("s1", startedAt = 1_000))
        dao.upsertSet(set("x", "s1", 60.0))

        dao.deleteSet("x", now = 5_000)

        val stored = dao.getSet("x")!!
        assertTrue(stored.deleted)
        assertTrue(stored.pendienteSync)
        assertEquals(5_000, stored.updatedAt)
    }
}
