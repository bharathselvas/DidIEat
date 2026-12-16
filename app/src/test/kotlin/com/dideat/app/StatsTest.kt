package com.dideat.app

import com.dideat.app.domain.*
import com.dideat.app.domain.MealStatus.*
import com.dideat.app.domain.MealType.*
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatsTest {
  private val d1 = LocalDate.of(2026, 3, 1)
  private fun day(date: LocalDate, b: MealStatus = HOME, l: MealStatus = HOME, d: MealStatus = HOME) =
    listOf(Meal(date, BREAKFAST, b), Meal(date, LUNCH, l), Meal(date, DINNER, d))

  @Test fun skip_ignoresUnlogged() {
    val meals = listOf(Meal(d1, LUNCH, SKIPPED))
    val c = skipCounts(meals, d1, d1.plusDays(2))
    assertEquals(1, c[LUNCH]); assertEquals(0, c[BREAKFAST])
  }

  @Test fun notLogged_startsAtFirstLog() {
    val meals = listOf(Meal(d1.plusDays(2), LUNCH, HOME))
    val c = notLoggedCounts(meals, d1, d1.plusDays(4))
    assertEquals(3, c[BREAKFAST]); assertEquals(2, c[LUNCH])
  }

  @Test fun notLogged_emptyHistory_isZero() {
    assertEquals(0, notLoggedCounts(emptyList(), d1, d1.plusDays(4))[DINNER])
  }

  @Test fun streak_incompleteTodayDoesNotBreak() {
    val meals = day(d1) + day(d1.plusDays(1)) + Meal(d1.plusDays(2), BREAKFAST, HOME)
    assertEquals(2, streak(meals, d1.plusDays(2)))
  }

  @Test fun streak_skippedMealBreaks() {
    val meals = day(d1) + day(d1.plusDays(1), l = SKIPPED) + day(d1.plusDays(2))
    assertEquals(1, streak(meals, d1.plusDays(2)))
  }

  @Test fun eatenCount_nullWhenNothingLogged() {
    assertNull(eatenCount(emptyList(), d1))
    assertEquals(2, eatenCount(day(d1, b = SKIPPED), d1))
  }

  @Test fun heatmap_endsAtTodayAndHidesFuture() {
    val today = LocalDate.of(2026, 1, 7) // Wednesday
    val w = heatmapWeeks(today, 53)
    assertEquals(53, w.size)
    assertEquals(true, w.all { it.size == 7 })
    assertEquals(today, w.last()[2]); assertNull(w.last()[3])
    assertEquals(java.time.DayOfWeek.MONDAY, w.first()[0]!!.dayOfWeek)
  }

  @Test fun heatmapYear_2026() {
    val today = LocalDate.of(2026, 12, 16)
    val weeks = heatmapYear(2026, today)
    assertEquals(listOf(null, null, null, LocalDate.of(2026, 1, 1)), weeks.first().take(4))
    assertEquals(LocalDate.of(2026, 12, 16), weeks.flatten().filterNotNull().last())
    assertEquals(53, weeks.size) // through the week holding Dec 31, future days left empty
    assertTrue(weeks.last().all { it == null })
  }

  @Test fun heatmapYear_pastYearIsFull() {
    val days = heatmapYear(2025, LocalDate.of(2026, 12, 16)).flatten().filterNotNull()
    assertEquals(LocalDate.of(2025, 1, 1), days.first())
    assertEquals(LocalDate.of(2025, 12, 31), days.last())
    assertEquals(365, days.size)
  }

  @Test fun heatmapYears_range() {
    val today = LocalDate.of(2026, 12, 16)
    assertEquals(listOf(2026, 2025, 2024), heatmapYears(LocalDate.of(2024, 6, 1), today))
    assertEquals(listOf(2026), heatmapYears(null, today))
  }
}
