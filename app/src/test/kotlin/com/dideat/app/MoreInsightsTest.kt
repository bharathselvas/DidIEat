package com.dideat.app

import com.dideat.app.data.*
import com.dideat.app.domain.*
import com.dideat.app.domain.MealStatus.*
import com.dideat.app.domain.MealType.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class MoreInsightsTest {
  private val utc = ZoneOffset.UTC
  private val mon = LocalDate.of(2026, 12, 7) // a Monday
  private val sat = mon.plusDays(5)
  private val sun = mon.plusDays(6)

  private fun item(day: LocalDate, type: MealType, paise: Long, name: String = "x") =
    OutsideItem(date = day.toEpochDay(), type = type, name = name, paise = paise)

  private fun snack(day: LocalDate, paise: Long) = SnackRow(
    SnackPurchase(productId = 1, quantity = 1, paise = paise, at = day.atTime(12, 0).toInstant(utc).toEpochMilli()),
    Product(name = "s"),
  )

  @Test fun spendByMeal_everyTypePresent_andRangeInclusive() {
    val items = listOf(item(mon, LUNCH, 100), item(mon, LUNCH, 50), item(sun, DINNER, 300), item(sun.plusDays(1), BREAKFAST, 999))
    assertEquals(mapOf(BREAKFAST to 0L, LUNCH to 150L, DINNER to 300L), spendByMeal(items, mon, sun))
  }

  @Test fun biggestSpendDay_countsSnacks_andNamesPriciestMeal() {
    val items = listOf(item(mon, LUNCH, 500), item(sat, LUNCH, 200), item(sat, DINNER, 300))
    val d = biggestSpendDay(items, listOf(snack(sat, 100)), mon, sun, utc)!!
    assertEquals(sat, d.date)
    assertEquals(600L, d.totalPaise)
    assertEquals(DINNER, d.topMeal)
    assertEquals(300L, d.topMealPaise)
  }

  @Test fun biggestSpendDay_snacksOnly_andNothing() {
    assertNull(biggestSpendDay(emptyList(), emptyList(), mon, sun, utc))
    val d = biggestSpendDay(emptyList(), listOf(snack(mon, 100)), mon, sun, utc)!!
    assertNull(d.topMeal)
  }

  @Test fun weekdayVsWeekend_averagesPerDay() {
    val meals = listOf(Meal(mon, LUNCH, SKIPPED), Meal(sat, LUNCH, SKIPPED), Meal(sun, DINNER, SKIPPED))
    val w = weekdayVsWeekend(meals, listOf(item(mon, LUNCH, 500), item(sat, LUNCH, 400)), emptyList(), mon, sun, utc)!!
    assertEquals(100L, w.weekdaySpendPerDay) // 500 over 5 weekdays
    assertEquals(200L, w.weekendSpendPerDay) // 400 over 2 weekend days
    assertEquals(0.2, w.weekdaySkipsPerDay, 1e-9)
    assertEquals(1.0, w.weekendSkipsPerDay, 1e-9)
  }

  @Test fun weekdayVsWeekend_nullWithoutBothSides() {
    assertNull(weekdayVsWeekend(emptyList(), emptyList(), emptyList(), mon, mon.plusDays(2), utc))
  }

  @Test fun consistency_countsFullDaysFromFirstLog() {
    val meals = MealType.entries.map { Meal(mon.plusDays(1), it, HOME) } + Meal(mon.plusDays(2), LUNCH, SKIPPED)
    val c = loggingConsistency(meals, mon, mon.plusDays(3))
    assertEquals(Consistency(1, 3), c) // Monday is before the first log
    assertEquals(33, c.percent)
    assertEquals(Consistency(0, 0), loggingConsistency(emptyList(), mon, sun))
  }

  @Test fun yearReview_totalsAndMonths() {
    val mar = LocalDate.of(2026, 3, 10)
    val logs = listOf(
      MealLog(mar.toEpochDay(), BREAKFAST, HOME), MealLog(mar.plusDays(1).toEpochDay(), BREAKFAST, HOME),
      MealLog(mon.toEpochDay(), LUNCH, OUTSIDE, "Cafe"), MealLog(mon.toEpochDay(), DINNER, SKIPPED),
      MealLog(LocalDate.of(2025, 5, 1).toEpochDay(), LUNCH, HOME), // another year
    )
    val items = listOf(item(mon, LUNCH, 800, "Dosa"))
    val r = yearReview(logs, items, listOf(snack(mar, 200)), 2026, LocalDate.of(2026, 12, 18), utc)
    assertEquals(2, r.home); assertEquals(1, r.outside); assertEquals(1, r.skipped)
    assertEquals(1000L, r.spendPaise)
    assertEquals("Dosa", r.topDish); assertEquals("Cafe", r.topPlace)
    assertEquals(YearMonth.of(2026, 3), r.bestMonth)
    assertEquals(YearMonth.of(2026, 12), r.priciestMonth); assertEquals(800L, r.priciestMonthPaise)
    assertTrue(r.soFar)
    assertFalse(yearReview(logs, items, emptyList(), 2025, LocalDate.of(2026, 12, 18), utc).soFar)
  }

  @Test fun nutritionExtras_sumAndFlagGaps() {
    val full = SnackRow(
      SnackPurchase(productId = 1, quantity = 2, paise = 100, at = 0),
      Product(name = "a", packSizeG = 50.0, sugar = 10.0, kcal = 100.0, fat = 20.0, satFat = 10.0, salt = 1.0, protein = 6.0),
    )
    val t = totals(listOf(full))
    assertEquals(20.0, t.fatG, 1e-9); assertEquals(10.0, t.satFatG, 1e-9)
    assertEquals(1.0, t.saltG, 1e-9); assertEquals(6.0, t.proteinG, 1e-9)
    assertFalse(t.extrasPartial)
    val noProtein = full.copy(product = full.product.copy(protein = null))
    assertTrue(totals(listOf(noProtein)).extrasPartial)
    assertFalse(totals(listOf(noProtein)).partial)
  }
}
