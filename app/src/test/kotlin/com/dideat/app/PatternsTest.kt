package com.dideat.app

import com.dideat.app.data.OutsideItem
import com.dideat.app.domain.*
import com.dideat.app.domain.MealStatus.*
import com.dideat.app.domain.MealType.*
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PatternsTest {
  private fun d(m: Int, day: Int) = LocalDate.of(2026, m, day)

  @Test fun skipsByWeekday_countsOnlySkipped() {
    val meals = listOf(Meal(d(12, 7), BREAKFAST, SKIPPED), Meal(d(12, 14), BREAKFAST, SKIPPED), Meal(d(12, 8), BREAKFAST, HOME))
    val skips = skipsByWeekday(meals, d(12, 1), d(12, 14))
    assertArrayEquals(intArrayOf(2, 0, 0, 0, 0, 0, 0), skips.getValue(BREAKFAST))
    assertArrayEquals(IntArray(7), skips.getValue(LUNCH))
  }

  @Test fun skipsByWeekday_unloggedNotCounted() {
    val skips = skipsByWeekday(emptyList(), d(12, 1), d(12, 14))
    MealType.entries.forEach { assertArrayEquals(IntArray(7), skips.getValue(it)) }
  }

  @Test fun skipsByWeekday_ignoresDaysOutsideRange() {
    val skips = skipsByWeekday(listOf(Meal(d(11, 30), DINNER, SKIPPED)), d(12, 1), d(12, 14))
    assertArrayEquals(IntArray(7), skips.getValue(DINNER))
  }

  @Test fun peakWeekday_needsAClearPeak() {
    assertEquals(0, peakWeekday(intArrayOf(3, 1, 0, 0, 0, 0, 0)))
    assertNull(peakWeekday(intArrayOf(2, 2, 0, 0, 0, 0, 0)))
    assertNull(peakWeekday(intArrayOf(1, 0, 0, 0, 0, 0, 0)))
  }

  @Test fun weekdayOccurrences_twoWeeks() {
    assertArrayEquals(IntArray(7) { 2 }, weekdayOccurrences(d(12, 1), d(12, 14)))
  }

  @Test fun spendByWeekday_averagePerOccurrence() {
    val items = listOf(d(12, 7), d(12, 14)).map { OutsideItem(date = it.toEpochDay(), type = LUNCH, name = "Thali", paise = 10000) }
    val spend = spendByWeekday(items, emptyList(), d(12, 1), d(12, 14), ZoneOffset.UTC)
    assertEquals(10000L, spend[0])
    assertEquals(0L, spend[1])
  }

  @Test fun patternWindow_needsTwoWeeksOfLogs() {
    val today = d(12, 16)
    assertNull(patternWindow(today, today.minusDays(10)))
    assertNull(patternWindow(today, null))
    assertEquals(today.minusDays(13)..today, patternWindow(today, today.minusDays(13)))
    assertEquals(today.minusDays(83)..today, patternWindow(today, today.minusDays(200)))
  }
}
