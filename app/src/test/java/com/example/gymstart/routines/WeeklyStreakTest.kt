package com.example.gymstart.routines

import com.example.gymstart.routines.domain.WeeklyStreak
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class WeeklyStreakTest{
    private val zone = ZoneOffset.UTC
    private val today = LocalDate.of(2026, 12, 2)

    private fun at(date: LocalDate) = date.atTime(18,0).toInstant(zone).toEpochMilli()
    @Test
    fun `la semana empieza el lunes`(){
        assertEquals(LocalDate.of(2026, 11, 30),
            WeeklyStreak.weekStart(today))
        assertEquals(LocalDate.of(2026, 11, 30),
            WeeklyStreak.weekStart(LocalDate.of(2026, 11, 30)))
    }
    @Test
    fun `cuenta solo los entrenamientos de esta semana`() {
        // El domingo 29 pertenece a la semana pasada.
        val sessions = listOf(at(today), at(today.minusDays(1)), at(today.minusDays(3)))
        assertEquals(2, WeeklyStreak.compute(sessions, goal = 3, today = today, zone = zone).done)
    }

    @Test
    fun `semanas cumplidas forman racha aunque esta semana vaya a medias`() {
        val lastWeek = today.minusWeeks(1)
        val twoAgo = today.minusWeeks(2)
        val sessions = listOf(
            at(today),
            at(lastWeek), at(lastWeek.minusDays(1)),
            at(twoAgo), at(twoAgo.plusDays(1)),
        )
        val p = WeeklyStreak.compute(sessions, goal = 2, today = today, zone = zone)
        assertEquals(1, p.done)
        assertEquals(2, p.streakWeeks)
    }

    @Test
    fun `cumplir esta semana suma a la racha`() {
        val lastWeek = today.minusWeeks(1)
        val sessions = listOf(at(today), at(today.minusDays(1)), at(lastWeek), at(lastWeek.minusDays(1)))
        assertEquals(2, WeeklyStreak.compute(sessions, goal = 2, today = today, zone = zone).streakWeeks)
    }

    @Test
    fun `una semana sin cumplir rompe la racha`() {
        val threeAgo = today.minusWeeks(3)
        val sessions = listOf(at(threeAgo), at(threeAgo.plusDays(1)))
        assertEquals(0, WeeklyStreak.compute(sessions, goal = 2, today = today, zone = zone).streakWeeks)
    }

    @Test
    fun `objetivo cero no se queda en un bucle`() {
        assertEquals(0, WeeklyStreak.compute(emptyList(), goal = 0, today = today, zone = zone).streakWeeks)
    }
}
