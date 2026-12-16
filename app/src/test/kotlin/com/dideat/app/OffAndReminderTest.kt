package com.dideat.app

import com.dideat.app.data.parseOff
import com.dideat.app.reminder.nextTrigger
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class OffAndReminderTest {
  @Test fun parsesStringNumbers() {
    val p = parseOff("1", """{"status":1,"product":{"product_name":"Chips","brands":"Acme,Other",
      "product_quantity":"52","nutriments":{"sugars_100g":"3.5","energy-kcal_100g":540}}}""")!!
    assertEquals("Chips", p.name); assertEquals("Acme", p.brand)
    assertEquals(52.0, p.packSizeG!!, 0.0); assertEquals(3.5, p.sugar!!, 0.0); assertEquals(540.0, p.kcal!!, 0.0)
    assertNull(p.fat)
  }

  @Test fun packSizeFallsBackToQuantityText() {
    fun pack(q: String) = parseOff("1", """{"status":1,"product":{"product_name":"x","quantity":"$q"}}""")!!.packSizeG
    assertEquals(50.0, pack("50g")!!, 0.0)
    assertEquals(400.0, pack("400 g e")!!, 0.0)
    assertEquals(1500.0, pack("1,5 kg")!!, 0.0)
    assertEquals(1200.0, pack("1,200 g")!!, 0.0)
    assertEquals(330.0, pack("330 ml")!!, 0.0)
    assertNull(pack("6 x 25 g"))
    assertNull(pack("family pack"))
  }

  @Test fun missingNutrimentsAreNull() {
    val p = parseOff("1", """{"status":1,"product":{}}""")!!
    assertEquals("", p.name); assertNull(p.sugar); assertNull(p.packSizeG)
  }

  @Test fun notFoundOrGarbageIsNull() {
    assertNull(parseOff("1", """{"status":0}"""))
    assertNull(parseOff("1", "<html>"))
  }

  private val zone = ZoneId.of("Asia/Kolkata")
  private fun at(h: Int, m: Int) = ZonedDateTime.of(2026, 3, 2, h, m, 0, 0, zone)

  @Test fun reminderTodayIfStillAhead() = assertEquals(at(15, 0), nextTrigger(at(14, 59), LocalTime.of(15, 0)))
  @Test fun reminderTomorrowIfPassed() = assertEquals(at(15, 0).plusDays(1), nextTrigger(at(15, 0), LocalTime.of(15, 0)))
}
