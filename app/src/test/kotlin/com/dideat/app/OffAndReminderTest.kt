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

  @Test fun barcodeVariants_upcAndEan13() {
    assertEquals(listOf("80135890"), com.dideat.app.data.barcodeVariants("80135890"))
    assertEquals(listOf("034000002405", "0034000002405"), com.dideat.app.data.barcodeVariants("034000002405"))
    assertEquals(listOf("0034000002405", "034000002405"), com.dideat.app.data.barcodeVariants("0034000002405"))
    assertEquals(listOf("8000500325384"), com.dideat.app.data.barcodeVariants("8000500325384"))
  }

  @Test fun nameFallsBackToEnglishThenGeneric() {
    assertEquals("Kinder Joy", parseOff("1", """{"status":1,"product":{"product_name":"","product_name_en":"Kinder Joy"}}""")!!.name)
    assertEquals("Egg", parseOff("1", """{"status":1,"product":{"generic_name":"Egg"}}""")!!.name)
  }

  @Test fun searchResults_keepNamed_nutritionFirst() {
    val json = """{"products":[
      {"code":"1","product_name":"Kinder Joy bare"},
      {"code":"2","product_name":""},
      {"code":"80135890","product_name":"Kinder Joy","brands":"Ferrero","product_quantity":"20","nutriments":{"sugars_100g":51}}
    ]}"""
    val r = com.dideat.app.data.parseOffSearch(json)
    assertEquals(listOf("Kinder Joy", "Kinder Joy bare"), r.map { it.name })
    assertEquals("80135890", r[0].barcode)
    assertEquals(51.0, r[0].sugar!!, 1e-9)
    assertEquals(20.0, r[0].packSizeG!!, 1e-9)
    assertTrue(com.dideat.app.data.parseOffSearch("<html>").isEmpty())
  }
}
