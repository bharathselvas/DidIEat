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
  val period: Period = Period.All,
  val firstData: LocalDate? = null,
  val spend: SpendSummary? = null,
  val nutrition: NutritionTotals? = null,
  val bars: List<WeekBar> = emptyList(),
)

class InsightsViewModel(repo: Repository, settings: Flow<Settings>) : ViewModel() {
  private val period = MutableStateFlow(currentPeriod(PeriodKind.MONTH, LocalDate.now()))

  val state: StateFlow<InsightsState> =
    combine(repo.logs, repo.items, repo.snacks, settings, period) { logs, items, snacks, s, p ->
      build(logs, items, snacks, s, p, LocalDate.now())
    }.flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsState())

  fun setKind(kind: PeriodKind) { period.value = currentPeriod(kind, LocalDate.now()) }

  fun previous() { state.value.let { s -> if (s.period.canGoBack(s.firstData)) s.period.previous()?.let { period.value = it } } }

  fun next() { state.value.let { s -> if (s.period.canGoForward(s.today)) s.period.next()?.let { period.value = it } } }

  private fun build(
    logs: List<MealLog>, items: List<OutsideItem>, snacks: List<SnackRow>, s: Settings, p: Period, today: LocalDate,
  ): InsightsState {
    val meals = logs.map { it.toMeal() }
    val first = listOfNotNull(meals.minOfOrNull { it.date }, snacks.minOfOrNull { it.date() }).minOrNull()
    val range = p.bounds(today, first)
    val week = currentPeriod(PeriodKind.WEEK, today).bounds(today, first)
    val month = currentPeriod(PeriodKind.MONTH, today).bounds(today, first)
    val all = Period.All.bounds(today, first)
    return InsightsState(
      loaded = true,
      today = today,
      symbol = s.symbol,
      sugarLimitG = s.sugarLimitG,
      logs = logs,
      items = items,
      snacks = snacks,
      byDay = meals.groupBy { it.date }.mapValues { (_, v) -> v.associate { it.type to it.status } },
      skipWeek = skipCounts(meals, week.start, week.endInclusive),
      skipMonth = skipCounts(meals, month.start, month.endInclusive),
      skipAll = skipCounts(meals, all.start, all.endInclusive),
      notLoggedMonth = notLoggedCounts(meals, month.start, month.endInclusive).values.sum(),
      streak = streak(meals, today),
      period = p,
      firstData = first,
      spend = spendSummary(logs, items, snacks, range.start, range.endInclusive),
      nutrition = totals(snacks.filter { it.date() in range }),
      bars = weeklyBars(items, snacks, today, 8),
    )
  }
}
