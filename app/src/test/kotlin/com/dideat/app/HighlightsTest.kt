package com.dideat.app

import com.dideat.app.domain.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HighlightsTest {
  private val none = HighlightInput(
    noun = "month", budget = null, skipsNow = 0, skipsUsual = null, spendNow = 0, spendPrev = null,
    sugarWeeksOver = 0, sugarWeeks = 0, pattern = null, streak = 0, money = { formatMoney(it, "₹") },
  )

  @Test fun highlights_emptyForNoData() {
    assertEquals(emptyList<Highlight>(), highlights(none))
  }

  @Test fun highlights_capsAtThreeInPriorityOrder() {
    val all = none.copy(
      budget = Budget(500000, 530000, null), skipsNow = 4, skipsUsual = 1.0, spendNow = 135000, spendPrev = 100000,
      sugarWeeksOver = 2, sugarWeeks = 4, pattern = MealType.BREAKFAST to 0, streak = 7,
    )
    assertEquals(
      listOf("₹300 over your ₹5,000 budget.", "Skipped 4 meals this month, usually about 1.", "Spent 35% more than the same days last month."),
      highlights(all).map { it.text },
    )
  }

  @Test fun budget_overAndOnTrack() {
    assertEquals(Highlight("₹300 over your ₹5,000 budget.", Tone.WARN), highlights(none.copy(budget = Budget(500000, 530000, null))).single())
    assertEquals(Highlight("On track for ₹5,400, ₹400 over budget.", Tone.WARN), highlights(none.copy(budget = Budget(500000, 300000, 540000))).single())
    assertEquals(Highlight("On track to stay ₹1,200 under budget.", Tone.GOOD), highlights(none.copy(budget = Budget(500000, 200000, 380000))).single())
    assertTrue(highlights(none.copy(budget = Budget(0, 200000, 380000))).isEmpty())
  }

  @Test fun spend_belowThresholdIgnored() {
    assertTrue(highlights(none.copy(spendNow = 25000, spendPrev = 20000)).isEmpty())
    assertEquals(
      Highlight("Spent 35% less than the same days last month.", Tone.GOOD),
      highlights(none.copy(spendNow = 65000, spendPrev = 100000)).single(),
    )
  }

  @Test fun skips_needDoubleUsual() {
    assertTrue(highlights(none.copy(skipsNow = 3, skipsUsual = 2.0)).isEmpty())
    assertEquals("Skipped 4 meals this month, usually about 2.", highlights(none.copy(skipsNow = 4, skipsUsual = 2.0)).single().text)
    assertEquals("Skipped 3 meals this week.", highlights(none.copy(noun = "week", skipsNow = 3)).single().text)
    assertEquals("Skipped 3 meals so far.", highlights(none.copy(noun = "", skipsNow = 3)).single().text)
  }

  @Test fun sugarPatternAndStreak() {
    assertEquals(Highlight("Sugar was over your weekly limit in 2 of 4 weeks.", Tone.WARN), highlights(none.copy(sugarWeeksOver = 2, sugarWeeks = 4)).single())
    assertEquals(Highlight("Breakfast is most often skipped on Mondays.", Tone.INFO), highlights(none.copy(pattern = MealType.BREAKFAST to 0)).single())
    assertEquals(Highlight("7 days in a row with all three meals.", Tone.GOOD), highlights(none.copy(streak = 7)).single())
    assertTrue(highlights(none.copy(streak = 6)).isEmpty())
  }

  private fun d(m: Int, day: Int) = java.time.LocalDate.of(2026, m, day)

  @Test fun usualSkips_averagesPreviousPeriodsWithData() {
    val meals = listOf(
      Meal(d(10, 5), MealType.LUNCH, MealStatus.SKIPPED),
      Meal(d(11, 2), MealType.LUNCH, MealStatus.SKIPPED), Meal(d(11, 3), MealType.LUNCH, MealStatus.SKIPPED),
      Meal(d(12, 1), MealType.LUNCH, MealStatus.SKIPPED),
    )
    val dec = Period.Month(java.time.YearMonth.of(2026, 12))
    // Only October and November hold data (first log Oct 5): (1 + 2) / 2.
    assertEquals(1.5, usualSkips(meals, dec, first = d(10, 5))!!, 1e-9)
    org.junit.Assert.assertNull(usualSkips(meals, dec, first = d(12, 1)))
    org.junit.Assert.assertNull(usualSkips(meals, Period.All, first = d(10, 5)))
  }

  @Test fun sugarWeeks_countsWeeksOverLimit() {
    val zone = java.time.ZoneOffset.UTC
    fun bought(day: java.time.LocalDate, sugarG: Double) = com.dideat.app.data.SnackRow(
      com.dideat.app.data.SnackPurchase(productId = 1, quantity = 1, paise = 100, at = day.atTime(12, 0).toInstant(zone).toEpochMilli()),
      com.dideat.app.data.Product(name = "x", packSizeG = 100.0, sugar = sugarG),
    )
    val snacks = listOf(bought(d(12, 1), 60.0), bought(d(12, 2), 10.0), bought(d(12, 9), 20.0))
    // Dec 1-16 touches the weeks of Nov 30, Dec 7 and Dec 14; only the first is over 50 g.
    assertEquals(1 to 3, sugarWeeks(snacks, d(12, 1)..d(12, 16), 50, zone))
    assertEquals(0 to 0, sugarWeeks(snacks, d(12, 1)..d(12, 16), 0, zone))
  }
}
