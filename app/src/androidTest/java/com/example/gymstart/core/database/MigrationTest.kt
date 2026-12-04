package com.example.gymstart.core.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Comprueba que actualizar la app no borra los datos del usuario.
 * Cada prueba crea la base de datos en una versión vieja, la migra y revisa los datos.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    private val dbName = "migration-test"

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

    /** Inserta una sesión terminada y una serie con las columnas de la versión 1. */
    private fun insertV1Data(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL(
            """INSERT INTO sessions (id, ownerId, routineId, dayIndex, dayName, startedAt, finishedAt, updatedAt, pendienteSync)
               VALUES ('ses1', 'u1', 'r1', 0, 'Día A', 1000, 2000, 2000, 0)"""
        )
        db.execSQL(
            """INSERT INTO sets (id, sessionId, exerciseId, setNumber, weightKg, reps, rir, targetRepMin, targetRepMax, completedAt, updatedAt, pendienteSync)
               VALUES ('set1', 'ses1', 'sentadilla', 1, 60.0, 8, 2, 8, 12, 1500, 1500, 0)"""
        )
    }

    @Test
    fun migrar_de_1_a_3_conserva_las_series() {
        helper.createDatabase(dbName, 1).apply {
            insertV1Data(this)
            close()
        }

        // Aplica 1→2 y 2→3 y verifica que el esquema final coincide con 3.json.
        val db = helper.runMigrationsAndValidate(dbName, 3, true)

        db.query("SELECT weightKg, reps, rir, deleted, type FROM sets WHERE id = 'set1'").use { c ->
            assertTrue("la serie sigue existiendo", c.moveToFirst())
            assertEquals(60.0, c.getDouble(0), 0.0)
            assertEquals(8, c.getInt(1))
            assertEquals(2, c.getInt(2))
            assertEquals("no queda marcada como borrada", 0, c.getInt(3))
            assertEquals("queda como serie normal", "NORMAL", c.getString(4))
        }
    }

    @Test
    fun migrar_de_2_a_3_conserva_las_series_borradas() {
        helper.createDatabase(dbName, 2).apply {
            insertV1Data(this)
            execSQL("UPDATE sets SET deleted = 1 WHERE id = 'set1'")
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 3, true)

        db.query("SELECT deleted, type FROM sets WHERE id = 'set1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("sigue borrada", 1, c.getInt(0))
            assertEquals("NORMAL", c.getString(1))
        }
    }

    @Test
    fun migrar_de_3_a_4_agrega_fotos_sin_tocar_las_series() {
        helper.createDatabase(dbName, 3).apply {
            insertV1Data(this)
            close()
        }

        val db = helper.runMigrationsAndValidate(dbName, 4, true)

        db.query("SELECT COUNT(*) FROM sets").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("las series siguen ahí", 1, c.getInt(0))
        }
        db.execSQL(
            "INSERT INTO progress_photos (id, ownerId, takenAt, fileName, updatedAt, pendienteSync) " +
                "VALUES ('p1', 'u1', 1, 'p1.jpg', 1, 1)"
        )
        db.query("SELECT deleted FROM progress_photos WHERE id = 'p1'").use { c ->
            assertTrue(c.moveToFirst())
            assertEquals("por defecto no está borrada", 0, c.getInt(0))
        }
    }

    @Test
    fun la_app_lee_con_room_los_datos_migrados() {
        helper.createDatabase(dbName, 1).apply {
            insertV1Data(this)
            close()
        }

        // Abre la base migrada igual que la app (Room + DAO), no con SQL a mano.
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val db = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(*Migrations.ALL)
            .build()
        try {
            val history = runBlocking { db.workoutDao().history("u1", "sentadilla") }
            assertEquals(1, history.size)
            assertEquals(60.0, history.first().weightKg, 0.0)
        } finally {
            db.close()
        }
    }
}
