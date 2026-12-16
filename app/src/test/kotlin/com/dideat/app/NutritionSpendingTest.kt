package com.dideat.app

import com.dideat.app.data.*
import com.dideat.app.domain.*
import com.dideat.app.domain.MealStatus.*
import com.dideat.app.domain.MealType.*
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test

class NutritionSpendingTest {
  private val d = LocalDate.of(2026, 3, 2)
  private val noon = d.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
  private fun snack(qty: Int, pack: Double?, sugar: Double?, paise: Long = 1000) = SnackRow(
    SnackPurchase(productId = 1, quantity = qty, paise = paise, at = noon),
    Product(name = "x", packSizeG = pack, sugar = sugar, kcal = 100.0, fat = 1.0, salt = 0.1),
  )

  @Test fun sugarScalesByPackAndQuantity() {
    val t = totals(listOf(snack(3, 50.0, 20.0)))
    assertEquals(30.0, t.sugarG, 1e-9); assertFalse(t.partial)
  }

  @Test fun missingPackSizeIsPartialNotZeroed() {
    val t = totals(listOf(snack(1, null, 20.0), snack(1, 100.0, 5.0)))
    assertEquals(5.0, t.sugarG, 1e-9); assertTrue(t.partial)
  }

  @Test fun partialOnlyFlagsNutrientsThatAreShown() {
    val noFat = SnackRow(
      SnackPurchase(productId = 1, quantity = 1, paise = 100, at = noon),
      Product(name = "x", packSizeG = 50.0, sugar = 10.0, kcal = 100.0),
    )
    assertFalse(totals(listOf(noFat)).partial)
  }

  @Test fun averageIsPerMealNotPerItem_andRangeInclusive() {
    val day = d.toEpochDay()
    val logs = listOf(MealLog(day, LUNCH, OUTSIDE, "A"), MealLog(day, DINNER, OUTSIDE, "B"), MealLog(day, BREAKFAST, HOME))
    val items = listOf(
      OutsideItem(date = day, type = LUNCH, name = "Dosa", paise = 6000),
      OutsideItem(date = day, type = LUNCH, name = "Tea", paise = 1000),
      OutsideItem(date = day, type = DINNER, name = "dosa", paise = 5000),
    )
    val s = spendSummary(logs, items, listOf(snack(2, 1.0, 1.0, 3000)), d, d, ZoneOffset.UTC)
    assertEquals(12000L, s.outsidePaise); assertEquals(3000L, s.snackPaise)
    assertEquals(6000L, s.avgOutsideMealPaise); assertEquals(2, s.snackCount)
    assertEquals("Dosa" to 2, s.topDishes.first())
    assertEquals("A" to 7000L, s.topPlaces.first())
    assertEquals(1, s.homeCount); assertEquals(2, s.outsideCount)
  }

  @Test fun topSnacks_groupsHandAddedProductsByName() {
    fun manual(id: Long, name: String) = SnackRow(
      SnackPurchase(productId = id, quantity = 1, paise = 2000, at = noon), Product(id = id, name = name),
    )
    val s = spendSummary(emptyList(), emptyList(), listOf(manual(1, "Samosa"), manual(2, " samosa"), manual(3, "Tea")), d, d, ZoneOffset.UTC)
    assertEquals("Samosa" to 2, s.topSnacks.first())
  }

  @Test fun emptyIsZero() {
    val s = spendSummary(emptyList(), emptyList(), emptyList(), d, d, ZoneOffset.UTC)
    assertEquals(0L, s.avgOutsideMealPaise); assertTrue(s.topDishes.isEmpty())
  }

  @Test fun monthlyBars_groupsByCalendarMonth() {
    fun item(date: LocalDate, paise: Long) = OutsideItem(date = date.toEpochDay(), type = LUNCH, name = "Dosa", paise = paise)
    val oct15 = LocalDate.of(2026, 10, 15).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
    val bought = snack(1, 50.0, 10.0, 2000).let { it.copy(purchase = it.purchase.copy(at = oct15)) }
    val bars = monthlyBars(
      listOf(item(LocalDate.of(2026, 11, 30), 10000), item(LocalDate.of(2026, 12, 1), 5000)),
      listOf(bought), LocalDate.of(2026, 12, 16), 3, ZoneOffset.UTC,
    )
    assertEquals(listOf(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1)), bars.map { it.start })
    assertEquals(listOf(0L, 10000L, 5000L), bars.map { it.outsidePaise })
    assertEquals(2000L, bars[0].snackPaise)
    assertEquals(5.0, bars[0].sugarG, 1e-9)
  }

  @Test fun forecast_nullBeforeDay3() {
    assertNull(forecast(5000, LocalDate.of(2026, 12, 2)))
  }

  @Test fun forecast_scalesToMonth() {
    assertEquals(310000L, forecast(160000, LocalDate.of(2026, 12, 16)))
    assertEquals(0L, forecast(0, LocalDate.of(2026, 12, 16)))
  }

  @Test fun budget_leftAndOver() {
    assertEquals(120000L, Budget(500000, 380000, null).leftPaise)
    assertEquals(-30000L, Budget(500000, 530000, null).leftPaise)
    assertEquals(1.06f, Budget(500000, 530000, null).fraction, 1e-6f)
    assertEquals(0f, Budget(0, 530000, null).fraction, 1e-6f)
  }
}
