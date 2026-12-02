package com.example.gymstart.core.database

import androidx.room.TypeConverter

/** Guarda listas de texto como una cadena separada por '|'. */
class Converters {
    @TypeConverter
    fun fromList(value: List<String>): String = value.joinToString(SEPARATOR)

    @TypeConverter
    fun toList(value: String): List<String> =
        if (value.isBlank()) emptyList() else value.split(SEPARATOR)

    private companion object {
        const val SEPARATOR = "|"
    }
}
