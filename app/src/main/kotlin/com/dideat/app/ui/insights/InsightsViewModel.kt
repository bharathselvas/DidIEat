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
  /** Skipped meals in the selected period. */
  val skips: Map<MealType, Int> = emptyMap(),
  val skipsDelta: Delta? = null,
  /** Meals in the selected period with nothing logged. */
  val notLogged: Int = 0,
  val consistency: Consistency? = null,
  val streak: Int = 0,
  val period: Period = Period.All,
  val firstData: LocalDate? = null,
  val spend: SpendSummary? = null,
  val nutrition: NutritionTotals? = null,
  val bars: List<PeriodBar> = emptyList(),
  val monthBars: List<PeriodBar> = emptyList(),
  val outsideDelta: Delta? = null,
  val snackDelta: Delta? = null,
  val sugarDelta: Delta? = null,
  val kcalDelta: Delta? = null,
  val patterns: Patterns? = null,
  val budget: Budget? = null,
  val highlights: List<Highlight> = emptyList(),
  val spendByMeal: Map<MealType, Long> = emptyMap(),
  val bigDay: BigDay? = null,
  val weekSplit: WeekSplit? = null,
  /** Only when a year is selected. */
  val yearReview: YearReview? = null,
)

class InsightsViewModel(repo: Repository, settings: Flow<Settings>) : ViewModel() {
  private val period = MutableStateFlow(currentPeriod(PeriodKind.MONTH, LocalDate.now()))

  val state: StateFlow<InsightsState> =
    combine(repo.logs, repo.items, repo.snacks, settings, period) { logs, items, snacks, s, p ->
      build(logs, items, snacks, s, p, LocalDate.now())
    }.flowOn(Dispatchers.Default)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InsightsState())

  fun setKind(kind: PeriodKind) { period.value = currentPeriod(kind, LocalDate.now()) }

  /** Jump straight to [p], e.g. from the period picker. Future periods are ignored. */
  fun setPeriod(p: Period) { if (p.first?.isAfter(LocalDate.now()) != true) period.value = p }

  fun previous() { state.value.let { s -> if (s.period.canGoBack(s.firstData)) s.period.previous()?.let { period.value = it } } }

  fun next() { state.value.let { s -> if (s.period.canGoForward(s.today)) s.period.next()?.let { period.value = it } } }

  private fun build(
    logs: List<MealLog>, items: List<OutsideItem>, snacks: List<SnackRow>, s: Settings, p: Period, today: LocalDate,
  ): InsightsState {
    val meals = logs.map { it.toMeal() }
    val first = listOfNotNull(meals.minOfOrNull { it.date }, snacks.minOfOrNull { it.date() }).minOrNull()
    val range = p.bounds(today, first)
    val against = "previous ${p.noun}"
    val spend = spendSummary(logs, items, snacks, range.start, range.endInclusive)
    val nutrition = totals(snacks.filter { it.date() in range })
    val prevWindow = p.comparisonWindow(today, first)
    val prevSpend = prevWindow?.let { spendSummary(logs, items, snacks, it.start, it.endInclusive) }
    val prevNutrition = prevWindow?.let { w -> totals(snacks.filter { it.date() in w }) }
    val skips = skipCounts(meals, range.start, range.endInclusive)
    val skipsDelta = prevWindow?.let {
      deltaOf(skips.values.sum().toDouble(), skipCounts(meals, it.start, it.endInclusive).values.sum().toDouble(), against)
    }
    val spent = spend.outsidePaise + spend.snackPaise
    val budget = (p as? Period.Month)?.let {
      val ahead = if (it == currentPeriod(PeriodKind.MONTH, today)) forecast(spent, today) else null
      Budget(s.budgetPaise, spent, ahead).takeIf { b -> b.limitPaise > 0 || b.forecastPaise != null }
    }
    val patterns = patternWindow(today, first)?.let { w ->
      Patterns(
        skips = skipsByWeekday(meals, w.start, w.endInclusive),
        occurrences = weekdayOccurrences(w.start, w.endInclusive),
        spend = spendByWeekday(items, snacks, w.start, w.endInclusive),
      )
    }
    val sugar = sugarWeeks(snacks, range, s.sugarLimitG)
    return InsightsState(
      loaded = true,
      today = today,
      symbol = s.symbol,
      sugarLimitG = s.sugarLimitG,
      logs = logs,
      items = items,
      snacks = snacks,
      byDay = meals.groupBy { it.date }.mapValues { (_, v) -> v.associate { it.type to it.status } },
      skips = skips,
      skipsDelta = skipsDelta,
      notLogged = notLoggedCounts(meals, range.start, range.endInclusive).values.sum(),
      consistency = loggingConsistency(meals, range.start, range.endInclusive).takeIf { it.days > 0 },
      streak = streak(meals, today),
      period = p,
      firstData = first,
      spend = spend,
      nutrition = nutrition,
      outsideDelta = deltaOf(spend.outsidePaise.toDouble(), prevSpend?.outsidePaise?.toDouble(), against),
      snackDelta = deltaOf(spend.snackPaise.toDouble(), prevSpend?.snackPaise?.toDouble(), against),
      // A partial total (a snack missing sugar or calories) would make the change meaningless.
      sugarDelta = if (nutrition.partial || prevNutrition?.partial == true) null else deltaOf(nutrition.sugarG, prevNutrition?.sugarG, against),
      kcalDelta = if (nutrition.partial || prevNutrition?.partial == true) null else deltaOf(nutrition.kcal, prevNutrition?.kcal, against),
      budget = budget,
      patterns = patterns,
      highlights = highlights(
        HighlightInput(
          noun = p.noun,
          budget = budget,
          skipsNow = skips.values.sum(),
          skipsUsual = usualSkips(meals, p, first),
          spendNow = spent,
          spendPrev = prevSpend?.let { it.outsidePaise + it.snackPaise },
          sugarWeeksOver = sugar.first,
          sugarWeeks = sugar.second,
          pattern = patterns?.skips?.entries
            ?.mapNotNull { (meal, days) -> peakWeekday(days)?.let { Triple(meal, it, days[it]) } }
            ?.maxByOrNull { it.third }?.let { it.first to it.second },
          streak = streak(meals, today),
          money = { formatMoney(it / 100 * 100, s.symbol) },
        ),
      ),
      bars = weeklyBars(items, snacks, today, 8),
      monthBars = monthlyBars(items, snacks, today, 12),
      spendByMeal = spendByMeal(items, range.start, range.endInclusive),
      bigDay = biggestSpendDay(items, snacks, range.start, range.endInclusive),
      weekSplit = weekdayVsWeekend(meals, items, snacks, range.start, range.endInclusive),
      yearReview = (p as? Period.Year)?.let { yearReview(logs, items, snacks, it.year, today) },
    )
  }
}
