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
}
