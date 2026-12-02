package com.example.gymstart.core.database

import androidx.room.migration.Migration

/**
 * Migraciones manuales de la base de datos, en orden.
 *
 * Cuándo hace falta una manual (y no basta con @AutoMigration en AppDatabase):
 *  - Renombrar o borrar una columna o tabla.
 *  - Cambiar el tipo de una columna.
 *  - Transformar datos existentes (p. ej. convertir lb a kg).
 *
 * Ejemplo de cómo se ve una:
 *
 *     val MIGRATION_1_2 = object : Migration(1, 2) {
 *         override fun migrate(db: SupportSQLiteDatabase) {
 *             db.execSQL("ALTER TABLE sessions ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
 *         }
 *     }
 *
 * y luego se agrega a [ALL].
 */
object Migrations {
    val ALL: Array<Migration> = arrayOf(
        // MIGRATION_1_2, MIGRATION_2_3, ...
    )
}