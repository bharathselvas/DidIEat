package com.dideat.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.dideat.app.data.Db
import com.dideat.app.data.Product
import com.dideat.app.data.Repository
import com.dideat.app.ui.snack.SnackForm
import com.dideat.app.ui.snack.SnackStep
import com.dideat.app.ui.theme.DidIEatTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

/** What the user types in the snack form is exactly what ends up in the database. */
class SnackFormTest {
  @get:Rule val rule = createComposeRule()

  private val db = Room.inMemoryDatabaseBuilder(
    InstrumentationRegistry.getInstrumentation().targetContext, Db::class.java,
  ).build()
  private val repo = Repository(db)

  @After fun close() = db.close()

  private fun show(initial: SnackStep.Form) = rule.setContent {
    DidIEatTheme {
      SnackForm(initial, "₹", null, onBack = {}, onSave = { p, q, paise -> runBlocking { repo.addSnack(p, q, paise) } })
    }
  }

  private fun type(tag: String, text: String) = rule.onNodeWithTag(tag).performScrollTo().performTextInput(text)

  private fun save(): com.dideat.app.data.SnackRow {
    rule.onNodeWithText("Save snack").performClick()
    rule.waitUntil(5_000) { runBlocking { repo.snacks.first().isNotEmpty() } }
    return runBlocking { repo.snacks.first().single() }
  }

  @Test fun handEntry_savesEveryField() {
    show(SnackStep.Form(Product(name = "")))
    type("snack-name", "Samosa")
    type("snack-brand", "Corner shop")
    type("snack-pack", "90")
    type("snack-sugar", "2.5")
    type("snack-kcal", "262")
    type("snack-fat", "17")
    type("snack-salt", "0,8")
    rule.onNodeWithContentDescription("One more").performScrollTo().performClick()
    type("snack-price", "40")
    val row = save()
    with(row.product) {
      assertEquals("Samosa", name); assertEquals("Corner shop", brand); assertNull(barcode)
      assertEquals(90.0, packSizeG!!, 0.0); assertEquals(2.5, sugar!!, 0.0); assertEquals(262.0, kcal!!, 0.0)
      assertEquals(17.0, fat!!, 0.0); assertEquals(0.8, salt!!, 0.0); assertNull(protein)
    }
    assertEquals(2, row.purchase.quantity)
    assertEquals(4000L, row.purchase.paise)
  }

  @Test fun scannedProduct_keepsBarcodeAndEdits() {
    show(SnackStep.Form(Product(barcode = "8901491101837", name = "Chips", packSizeG = 52.0, sugar = 0.5)))
    rule.onNodeWithTag("snack-sugar").performScrollTo().performTextClearance()
    type("snack-sugar", "1")
    type("snack-price", "20")
    val p = save().product
    assertEquals("8901491101837", p.barcode); assertEquals("Chips", p.name)
    assertEquals(1.0, p.sugar!!, 0.0); assertEquals(52.0, p.packSizeG!!, 0.0)
    assertEquals(1.0, runBlocking { repo.findProduct("8901491101837") }!!.sugar!!, 0.0)
  }
}
