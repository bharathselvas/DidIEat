package com.dideat.app

import com.dideat.app.data.*
import com.dideat.app.domain.*
import com.dideat.app.domain.MealType.*
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class UiMathTest {
  // Wednesday
  private val today = LocalDate.of(2026, 3, 4)
  private fun at(d: LocalDate) = d.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
  private fun item(d: LocalDate, paise: Long) = OutsideItem(date = d.toEpochDay(), type = LUNCH, name = "x", paise = paise)
  private fun snack(d: LocalDate, paise: Long, sugar: Double = 10.0) = SnackRow(
    SnackPurchase(productId = 1, quantity = 1, paise = paise, at = at(d)),
    Product(name = "x", packSizeG = 100.0, sugar = sugar, kcal = 200.0),
  )

  @Test fun greeting_byTimeOfDay_andNudgesUnloggedMeal() {
    assertEquals("Good morning", greeting(LocalTime.of(8, 0), emptySet()).first)
    assertEquals("Good afternoon", greeting(LocalTime.of(13, 0), emptySet()).first)
    assertEquals("Good evening", greeting(LocalTime.of(20, 0), emptySet()).first)
    assertEquals("Breakfast time?", greeting(LocalTime.of(8, 0), emptySet()).second)
    assertEquals("Dinner time?", greeting(LocalTime.of(20, 0), setOf(BREAKFAST, LUNCH)).second)
    assertEquals("All three logged. Nice.", greeting(LocalTime.of(20, 0), MealType.entries.toSet()).second)
  }

  @Test fun weeklyBars_bucketByMondayWeeks_lastIsThisWeek() {
    val monday = LocalDate.of(2026, 3, 2)
    val bars = weeklyBars(
      items = listOf(item(monday, 1000), item(today, 500), item(monday.minusDays(1), 700), item(today.minusWeeks(9), 99)),
      snacks = listOf(snack(today, 300), snack(monday.minusDays(3), 200, sugar = 5.0)),
      today = today, weeks = 8, zone = ZoneOffset.UTC,
    )
    assertEquals(8, bars.size)
    assertEquals(monday, bars.last().start)
    assertEquals(1500L, bars.last().outsidePaise); assertEquals(300L, bars.last().snackPaise)
    assertEquals(10.0, bars.last().sugarG, 1e-9); assertEquals(200.0, bars.last().kcal, 1e-9)
    assertEquals(700L, bars[6].outsidePaise); assertEquals(5.0, bars[6].sugarG, 1e-9)
    assertEquals(0L, bars.first().outsidePaise)
  }

  @Test fun range_startDates() {
    assertEquals(LocalDate.of(2026, 3, 2), Range.WEEK.start(today, null))
    assertEquals(LocalDate.of(2026, 3, 1), Range.MONTH.start(today, null))
    assertEquals(LocalDate.of(2025, 1, 5), Range.ALL.start(today, LocalDate.of(2025, 1, 5)))
    assertEquals(today, Range.ALL.start(today, null))
  }

  @Test fun sugarBadge_thresholdsPer100g() {
    assertEquals(SugarLevel.LOW, sugarLevel(4.9))
    assertEquals(SugarLevel.MEDIUM, sugarLevel(5.0))
    assertEquals(SugarLevel.MEDIUM, sugarLevel(22.5))
    assertEquals(SugarLevel.HIGH, sugarLevel(22.6))
    assertNull(sugarLevel(null))
  }

  @Test fun reminderDefaults() {
    val r = Settings().reminders
    assertEquals(LocalTime.of(10, 0), r[BREAKFAST]!!.time)
    assertEquals(LocalTime.of(15, 0), r[LUNCH]!!.time)
    assertEquals(LocalTime.of(22, 0), r[DINNER]!!.time)
    assertTrue(r.values.all { it.enabled })
  }
}
