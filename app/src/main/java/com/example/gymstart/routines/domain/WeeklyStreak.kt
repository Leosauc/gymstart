package com.example.gymstart.routines.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class WeekProgress(
    val done: Int,
    val goal: Int,
    //Semanas seguidas cumpliendo el objetivo
    val streakWeeks: Int,
)
object WeeklyStreak{
    fun weekStart(date: LocalDate): LocalDate =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    fun weekOf(epochMs: Long, zone: ZoneId = ZoneId.systemDefault()):
            LocalDate = weekStart(Instant.ofEpochMilli(epochMs).atZone(zone).toLocalDate())
    /**
     * @param sessionDates fechas (epoch ms) de las sesiones terminadas.
     * @param goal entrenamientos por semana (los días de la rutina).
     */
    fun compute(
        sessionDates: List<Long>,
        goal: Int,
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): WeekProgress{
        val perWeek = sessionDates.groupingBy { weekOf(it, zone) }.eachCount()
        val thisWeek = weekStart(today)
        val done = perWeek[thisWeek]?: 0
        if (goal <= 0) return WeekProgress(done, goal, 0)
        //La semana actual no termina si no se ha cumplido

        var week = if (done >= goal) thisWeek else thisWeek.minusWeeks(1)
        var streak = 0
        while ((perWeek[week]?: 0)>= goal){
            streak++
            week = week.minusWeeks(1)
        }
        return WeekProgress(done, goal, streak)
    }

}