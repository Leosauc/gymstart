package com.example.gymstart.profile.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.gymstart.profile.domain.Equipment
import com.example.gymstart.profile.domain.Goal
import com.example.gymstart.profile.domain.Injury
import com.example.gymstart.profile.domain.Level
import com.example.gymstart.profile.domain.Profile
import com.example.gymstart.profile.domain.Units

@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey val uid: String,
    val name: String,
    val goal: String,
    val level: String,
    val daysPerWeek: Int,
    val sessionMinutes: Int,
    val equipment: String,
    val injuries: List<String>,
    val acceptedTerms: Boolean,
    val units: String,
    val notificationsEnabled: Boolean,
    val updatedAt: Long,
    val pendienteSync: Boolean,
)

fun ProfileEntity.toDomain() = Profile(
    uid = uid,
    name = name,
    goal = Goal.valueOf(goal),
    level = Level.valueOf(level),
    daysPerWeek = daysPerWeek,
    sessionMinutes = sessionMinutes,
    equipment = Equipment.valueOf(equipment),
    injuries = injuries.map { Injury.valueOf(it) }.toSet(),
    acceptedTerms = acceptedTerms,
    units = Units.valueOf(units),
    notificationsEnabled = notificationsEnabled,
)

fun Profile.toEntity(updatedAt: Long, pendienteSync: Boolean) = ProfileEntity(
    uid = uid,
    name = name,
    goal = goal.name,
    level = level.name,
    daysPerWeek = daysPerWeek,
    sessionMinutes = sessionMinutes,
    equipment = equipment.name,
    injuries = injuries.map { it.name },
    acceptedTerms = acceptedTerms,
    units = units.name,
    notificationsEnabled = notificationsEnabled,
    updatedAt = updatedAt,
    pendienteSync = pendienteSync,
)
