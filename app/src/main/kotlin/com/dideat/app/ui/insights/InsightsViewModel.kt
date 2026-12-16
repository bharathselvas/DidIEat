package com.dideat.app.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dideat.app.data.MealLog
import com.dideat.app.data.OutsideItem
import com.dideat.app.data.Repository
import com.dideat.app.data.Settings
import com.dideat.app.data.SnackRow
import com.dideat.app.domain.*
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class InsightsState(
  val loaded: Boolean = false,
  val today: LocalDate = LocalDate.now(),
  val symbol: String = "₹",
  val sugarLimitG: Int = 0,
  val logs: List<MealLog> = emptyList(),
  val items: List<OutsideItem> = emptyList(),
  val snacks: List<SnackRow> = emptyList(),
  val byDay: Map<LocalDate, Map<MealType, MealStatus>> = emptyMap(),
  val skipWeek: Map<MealType, Int> = emptyMap(),
  val skipMonth: Map<MealType, Int> = emptyMap(),
  val skipAll: Map<MealType, Int> = emptyMap(),
  val notLoggedMonth: Int = 0,
  val streak: Int = 0,
  val range: Range = Range.MONTH,
  val spend: SpendSummary? = null,
  val nutrition: NutritionTotals? = null,
  val bars: List<WeekBar> = emptyList(),
)

class InsightsViewModel(repo: Repository, settings: Flow<Settings>) : ViewModel() {
  private val range = MutableStateFlow(Range.MONTH)

  val state: StateFlow<InsightsState> =
    combine(repo.logs, repo.items, repo.snacks, settings, range) { logs, items, snacks, s, r ->
      build(logs, items, snacks, s, r, LocalDate.now())
    }.flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsState())

  fun setRange(r: Range) { range.value = r }

  private fun build(
    logs: List<MealLog>, items: List<OutsideItem>, snacks: List<SnackRow>, s: Settings, r: Range, today: LocalDate,
  ): InsightsState {
    val meals = logs.map { it.toMeal() }
    val first = listOfNotNull(meals.minOfOrNull { it.date }, snacks.minOfOrNull { it.date() }).minOrNull()
    val from = r.start(today, first)
    val inRange = snacks.filter { it.date() in from..today }
    return InsightsState(
      loaded = true,
      today = today,
      symbol = s.symbol,
      sugarLimitG = s.sugarLimitG,
      logs = logs,
      items = items,
      snacks = snacks,
      byDay = meals.groupBy { it.date }.mapValues { (_, v) -> v.associate { it.type to it.status } },
      skipWeek = skipCounts(meals, Range.WEEK.start(today, first), today),
      skipMonth = skipCounts(meals, Range.MONTH.start(today, first), today),
      skipAll = skipCounts(meals, Range.ALL.start(today, first), today),
      notLoggedMonth = notLoggedCounts(meals, Range.MONTH.start(today, first), today).values.sum(),
      streak = streak(meals, today),
      range = r,
      spend = spendSummary(logs, items, snacks, from, today),
      nutrition = totals(inRange),
      bars = weeklyBars(items, snacks, today, 8),
    )
  }
}
