package com.dideat.app

import com.dideat.app.domain.formatMoney
import com.dideat.app.domain.parsePaise
import com.dideat.app.domain.plainAmount
import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyTest {
  @Test fun parses() {
    assertEquals(1250L, parsePaise("12.5"))
    assertEquals(120000L, parsePaise(" 1,200 "))
    assertEquals(0L, parsePaise("0"))
  }
  @Test fun rejects() {
    listOf("", "  ", "abc", "-5", "1.234", ".", "99999999999999999999").forEach {
      assertEquals(it, null, parsePaise(it))
    }
  }
  @Test fun formats() {
    assertEquals("₹12.50", formatMoney(1250, "₹"))
    assertEquals("₹180", formatMoney(18000, "₹"))
    assertEquals("₹1,200", formatMoney(120000, "₹"))
  }
  @Test fun plainAmountRoundTrips() {
    assertEquals("12.5", plainAmount(1250))
    assertEquals("180", plainAmount(18000))
    assertEquals("0", plainAmount(0))
    listOf(1L, 1250L, 18000L, 120000L).forEach { assertEquals(it, parsePaise(plainAmount(it))) }
  }
}
