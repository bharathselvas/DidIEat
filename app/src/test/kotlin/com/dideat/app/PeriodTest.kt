package com.dideat.app

import com.dideat.app.domain.*
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodTest {
  private val today = LocalDate.of(2026, 12, 16) // a Wednesday
  private val dec = Period.Month(YearMonth.of(2026, 12))
  private val nov = Period.Month(YearMonth.of(2026, 11))

  @Test fun currentWeek_startsMonday() {
    assertEquals(Period.Week(LocalDate.of(2026, 12, 14)), currentPeriod(PeriodKind.WEEK, today))
    assertEquals(dec, currentPeriod(PeriodKind.MONTH, today))
    assertEquals(Period.All, currentPeriod(PeriodKind.ALL, today))
  }

  @Test fun monthBounds_clampToToday() {
    assertEquals(LocalDate.of(2026, 12, 1)..today, dec.bounds(today, null))
  }

  @Test fun pastMonthBounds_full() {
    assertEquals(LocalDate.of(2026, 11, 1)..LocalDate.of(2026, 11, 30), nov.bounds(today, null))
  }

  @Test fun allBounds_startAtFirstData() {
    assertEquals(LocalDate.of(2025, 1, 5)..today, Period.All.bounds(today, LocalDate.of(2025, 1, 5)))
    assertEquals(today..today, Period.All.bounds(today, null))
  }

  @Test fun navigation() {
    assertEquals(nov, dec.previous())
    assertEquals(Period.Week(LocalDate.of(2026, 12, 21)), Period.Week(LocalDate.of(2026, 12, 14)).next())
    assertNull(Period.All.previous())
    assertNull(Period.All.next())
  }

  @Test fun canGoForward_falseAtCurrent() {
    assertFalse(dec.canGoForward(today))
    assertTrue(nov.canGoForward(today))
    assertFalse(Period.Week(LocalDate.of(2026, 12, 14)).canGoForward(today))
  }

  @Test fun canGoBack_falseAtFirstData() {
    val first = LocalDate.of(2026, 11, 5)
    assertFalse(nov.canGoBack(first))
    assertTrue(dec.canGoBack(first))
    assertFalse(dec.canGoBack(null))
  }

  @Test fun labels() {
    assertEquals("December 2026", dec.label())
    assertEquals("14 Dec – 20 Dec", Period.Week(LocalDate.of(2026, 12, 14)).label())
    assertEquals("29 Dec – 4 Jan", Period.Week(LocalDate.of(2025, 12, 29)).label())
    assertEquals("All time", Period.All.label())
    assertEquals("month", dec.noun)
    assertEquals("week", Period.Week(LocalDate.of(2026, 12, 14)).noun)
  }

  private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)
  private val longAgo = d(2020, 1, 1)

  @Test fun comparisonWindow_unfinishedMonth() {
    assertEquals(d(2026, 11, 1)..d(2026, 11, 16), dec.comparisonWindow(today, longAgo))
  }

  @Test fun comparisonWindow_finishedMonth() {
    assertEquals(d(2026, 10, 1)..d(2026, 10, 31), nov.comparisonWindow(today, longAgo))
  }

  @Test fun comparisonWindow_clampsToShorterMonth() {
    val mar = Period.Month(YearMonth.of(2027, 3))
    assertEquals(d(2027, 2, 1)..d(2027, 2, 28), mar.comparisonWindow(d(2027, 3, 31), longAgo))
  }

  @Test fun comparisonWindow_firstDayOfMonth() {
    assertEquals(d(2026, 11, 1)..d(2026, 11, 1), dec.comparisonWindow(d(2026, 12, 1), longAgo))
  }

  @Test fun comparisonWindow_week() {
    assertEquals(d(2026, 12, 7)..d(2026, 12, 9), Period.Week(d(2026, 12, 14)).comparisonWindow(today, longAgo))
  }

  @Test fun noComparisonBeforeFirstData() {
    assertNull(dec.comparisonWindow(today, d(2026, 12, 3)))
    assertNull(dec.comparisonWindow(today, null))
    assertNull(Period.All.comparisonWindow(today, longAgo))
  }

  @Test fun percentChange_rounds() {
    assertEquals(18, percentChange(118.0, 100.0))
    assertEquals(-50, percentChange(50.0, 100.0))
    assertNull(percentChange(5.0, 0.0))
  }

  @Test fun delta_textAndSpoken() {
    val up = deltaOf(118.0, 100.0, "previous month")!!
    assertEquals("▲ 18% vs previous month", up.text)
    assertEquals("up 18 percent vs previous month", up.spoken)
    assertFalse(up.improved)
    assertTrue(deltaOf(50.0, 100.0, "previous week")!!.improved)
    assertEquals("▼ 50% vs previous week", deltaOf(50.0, 100.0, "previous week")!!.text)
    assertEquals("Same as previous month", deltaOf(100.0, 100.0, "previous month")!!.text)
    assertNull(deltaOf(5.0, 0.0, "previous month"))
    assertNull(deltaOf(5.0, null, "previous month"))
  }
}
