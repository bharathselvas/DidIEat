package com.dideat.app

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.dideat.app.data.Db
import com.dideat.app.data.ItemDraft
import com.dideat.app.data.Repository
import com.dideat.app.data.Settings
import com.dideat.app.domain.MealStatus
import com.dideat.app.domain.MealType
import com.dideat.app.ui.insights.InsightsScreen
import com.dideat.app.ui.insights.InsightsViewModel
import com.dideat.app.ui.theme.DidIEatTheme
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class InsightsTest {
  @get:Rule val rule = createComposeRule()

  private val db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, Db::class.java).build()
  private val repo = Repository(db)
  private val store = ViewModelStore()
  private val monthName = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

  @Before fun show() {
    runBlocking {
      val today = LocalDate.now()
      repo.setMeal(today.minusDays(40), MealType.LUNCH, MealStatus.OUTSIDE, listOf(ItemDraft("Dosa", 8000)), "Cafe")
      repo.setMeal(today, MealType.BREAKFAST, MealStatus.HOME)
    }
    val vm = ViewModelProvider.create(store, viewModelFactory { initializer { InsightsViewModel(repo, flowOf(Settings())) } })[InsightsViewModel::class]
    rule.setContent { DidIEatTheme { InsightsScreen(PaddingValues(), onOpenDay = {}, vm = vm) } }
  }

  @After fun close() {
    rule.runOnIdle { store.clear() }
    db.close()
  }

  private fun waitForText(text: String) =
    rule.waitUntil(5_000) { rule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

  @Test fun periodArrowsAndChartSwitch() {
    val now = YearMonth.now()
    rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(now.format(monthName)))
    waitForText(now.format(monthName))
    rule.onNodeWithContentDescription("Next month").assertIsNotEnabled()
    rule.onNodeWithContentDescription("Previous month").assertIsEnabled().performClick()
    waitForText(now.minusMonths(1).format(monthName))
    rule.onNodeWithContentDescription("Next month").assertIsEnabled()

    rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Monthly"))
    rule.onAllNodesWithText("Monthly").onFirst().performClick()
    rule.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Spend per month"))
    waitForText("Spend per month")
  }

  @Test fun yearAndMonthPicker() {
    val now = YearMonth.now()
    // Year: the current year, then step back to last year (data starts 40 days ago, so it may not exist).
    rule.onNodeWithText("Year").performClick()
    waitForText("${now.year} in review")
    // The meal calendar has its own year arrows further down; the period row's come first.
    rule.onAllNodesWithContentDescription("Next year").onFirst().assertIsNotEnabled()

    // Month: open the picker from the label and jump to last month.
    rule.onNodeWithText("Month").performClick()
    rule.onNodeWithContentDescription("${now.format(monthName)}. Choose month").performClick()
    val prev = now.minusMonths(1)
    if (prev.year != now.year) rule.onAllNodesWithContentDescription("Previous year").onLast().performClick()
    rule.onNodeWithTag("month-$prev").performClick()
    waitForText(prev.format(monthName))
  }
}
