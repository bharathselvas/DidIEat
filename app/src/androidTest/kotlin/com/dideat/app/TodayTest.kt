package com.dideat.app

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import com.dideat.app.domain.MealType
import com.dideat.app.reminder.OutsideRequest
import java.time.LocalDate
import androidx.test.platform.app.InstrumentationRegistry
import com.dideat.app.data.Db
import com.dideat.app.data.Product
import com.dideat.app.data.Repository
import com.dideat.app.data.Settings
import com.dideat.app.ui.theme.DidIEatTheme
import com.dideat.app.ui.today.TodayScreen
import com.dideat.app.ui.today.TodayViewModel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class TodayTest {
  @get:Rule val rule = createComposeRule()

  private val db = Room.inMemoryDatabaseBuilder(
    InstrumentationRegistry.getInstrumentation().targetContext, Db::class.java,
  ).build()
  private val repo = Repository(db)
  private lateinit var vm: TodayViewModel
  private val store = ViewModelStore()

  private var request by mutableStateOf<OutsideRequest?>(null)

  @Before fun show() {
    vm = ViewModelProvider.create(store, viewModelFactory { initializer { TodayViewModel(repo, flowOf(Settings())) } })[TodayViewModel::class]
    rule.setContent {
      DidIEatTheme { TodayScreen(vm, PaddingValues(), onAddSnack = {}, outsideRequest = request, onOutsideHandled = { request = null }) }
    }
  }

  /** Stop the ViewModel's database collectors before closing the database under them. */
  @After fun close() {
    rule.runOnIdle { store.clear() }
    db.close()
  }

  private fun waitForText(text: String) =
    rule.waitUntil(5_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

  /** The food picker opens on its own for a new item: search, then add the typed name. */
  private fun chooseFood(name: String) {
    rule.waitUntil(5_000) { rule.onAllNodesWithTag("food-search").fetchSemanticsNodes().isNotEmpty() }
    rule.onNodeWithTag("food-search").performTextInput(name)
    rule.onNodeWithTag("food-add").performClick()
    rule.waitUntil(5_000) { rule.onAllNodesWithTag("food-search").fetchSemanticsNodes().isEmpty() }
  }

  @Test fun tapHomeOnBreakfast_ringReadsOneOfThree() {
    waitForText("0 of 3 meals logged")
    rule.onNodeWithContentDescription("Breakfast: Home").performClick()
    waitForText("1 of 3 meals logged")
  }

  @Test fun twoOutsideItems_totalShownAndSaved() {
    rule.onNodeWithContentDescription("Lunch: Outside").performClick()
    chooseFood("Dosa")
    rule.onNodeWithTag("item-price-0").performTextInput("60")
    rule.onNodeWithText("Add item").performClick()
    chooseFood("Coffee")
    rule.onNodeWithTag("item-price-1").performTextInput("20.5")
    rule.onNodeWithText("Total ₹80.50").assertExists()
    rule.onNodeWithText("Save").performClick()
    rule.waitUntil(5_000) { runBlocking { repo.items.first().size == 2 } }
    assertEquals(8050L, runBlocking { repo.items.first().sumOf { it.paise } })
    waitForText("1 of 3 meals logged")
  }

  /** Reminder "Outside…" for today while a past day is open must log today, not the day on screen. */
  @Test fun outsideFromReminder_whileViewingPastDay_savesToReminderDate() {
    val today = LocalDate.now()
    rule.runOnIdle { vm.select(today.minusDays(3)) }
    rule.waitForIdle()
    rule.runOnIdle { request = OutsideRequest(today, MealType.DINNER) }
    chooseFood("Biryani")
    rule.onNodeWithTag("item-price-0").performTextInput("220")
    rule.onNodeWithText("Save").performClick()
    rule.waitUntil(5_000) { runBlocking { repo.items.first().isNotEmpty() } }
    assertEquals(today.toEpochDay(), runBlocking { repo.items.first().single().date })
  }

  @Test fun snackSheet_editsQuantityAndPrice_thenDeletes() {
    runBlocking { repo.addSnack(Product(name = "Chips", packSizeG = 50.0, sugar = 1.0), 1, 2000) }
    waitForText("Chips")
    rule.onNodeWithText("Chips").performScrollTo().performClick()
    rule.onNodeWithContentDescription("One more").performClick()
    rule.onNodeWithTag("sheet-price").performTextClearance()
    rule.onNodeWithTag("sheet-price").performTextInput("45")
    rule.onNodeWithText("Save changes").performClick()
    rule.waitUntil(5_000) {
      runBlocking { repo.snacks.first().single().purchase.let { it.quantity == 2 && it.paise == 4500L } }
    }
    rule.onNodeWithText("Chips").performScrollTo().performClick()
    rule.onNodeWithText("Delete").performClick()
    rule.waitUntil(5_000) { runBlocking { repo.snacks.first().isEmpty() } }
  }

  @Test fun invalidPrice_disablesSave() {
    rule.onNodeWithContentDescription("Dinner: Outside").performClick()
    chooseFood("Pizza")
    rule.onNodeWithTag("item-price-0").performTextInput("abc")
    rule.onNodeWithText("Save").assertIsNotEnabled()
  }

  @Test fun foodPicker_searchesRememberedFoods() {
    runBlocking { repo.setMeal(LocalDate.now().minusDays(1), MealType.LUNCH, com.dideat.app.domain.MealStatus.OUTSIDE, listOf(com.dideat.app.data.ItemDraft("Masala dosa", 8000)), null) }
    rule.onNodeWithContentDescription("Dinner: Outside").performClick()
    rule.waitUntil(5_000) { rule.onAllNodesWithTag("food-search").fetchSemanticsNodes().isNotEmpty() }
    rule.onNodeWithTag("food-search").performTextInput("dos")
    rule.onNodeWithText("Masala dosa").performClick()
    rule.onNodeWithContentDescription("Item 1: Masala dosa").assertExists()
    // Tapping the field opens the picker again.
    rule.onNodeWithTag("item-name-0").performClick()
    rule.waitUntil(5_000) { rule.onAllNodesWithTag("food-search").fetchSemanticsNodes().isNotEmpty() }
  }
}
