package com.dideat.app.domain

import com.dideat.app.data.OutsideItem
import com.dideat.app.data.SnackRow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Headline and a one-line nudge for the Today screen. */
fun greeting(now: LocalTime, logged: Set<MealType>): Pair<String, String> {
  val hello = when {
    now.hour < 12 -> "Good morning"
    now.hour < 17 -> "Good afternoon"
    else -> "Good evening"
  }
  val current = when {
    now.hour < 11 -> MealType.BREAKFAST
    now.hour < 16 -> MealType.LUNCH
    else -> MealType.DINNER
  }
  val missed = MealType.entries.filter { it < current && it !in logged }
  val line = when {
    logged.containsAll(MealType.entries) -> "All three logged. Nice."
    current !in logged -> "${current.label} time?"
    missed.isNotEmpty() -> "Did you have ${missed.first().label.lowercase()}?"
    else -> "${MealType.entries.first { it !in logged }.label} is next."
  }
  return hello to line
}

fun LocalDate.weekStart(): LocalDate = with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

/** One chart bar: a week (starting Monday) or a calendar month (starting the 1st). */
data class PeriodBar(val start: LocalDate, val outsidePaise: Long, val snackPaise: Long, val sugarG: Double, val kcal: Double)

enum class ChartScale { WEEKLY, MONTHLY }

private fun bar(start: LocalDate, items: List<OutsideItem>, snacks: List<SnackRow>): PeriodBar {
  val n = totals(snacks)
  return PeriodBar(start, items.sumOf { it.paise }, snacks.sumOf { it.purchase.paise }, n.sugarG, n.kcal)
}

/** One bar per Monday-first week, oldest first, ending with the week of [today]. */
fun weeklyBars(
  items: List<OutsideItem>,
  snacks: List<SnackRow>,
  today: LocalDate,
  weeks: Int,
  zone: ZoneId = ZoneId.systemDefault(),
): List<PeriodBar> {
  val last = today.weekStart()
  val itemsByWeek = items.groupBy { LocalDate.ofEpochDay(it.date).weekStart() }
  val snacksByWeek = snacks.groupBy { it.date(zone).weekStart() }
  return (weeks - 1 downTo 0).map { back ->
    val start = last.minusWeeks(back.toLong())
    bar(start, itemsByWeek[start].orEmpty(), snacksByWeek[start].orEmpty())
  }
}

/** One bar per calendar month, oldest first, ending with the month of [today]. */
fun monthlyBars(
  items: List<OutsideItem>,
  snacks: List<SnackRow>,
  today: LocalDate,
  months: Int,
  zone: ZoneId = ZoneId.systemDefault(),
): List<PeriodBar> {
  val last = YearMonth.from(today)
  val itemsByMonth = items.groupBy { YearMonth.from(LocalDate.ofEpochDay(it.date)) }
  val snacksByMonth = snacks.groupBy { YearMonth.from(it.date(zone)) }
  return (months - 1 downTo 0).map { back ->
    val month = last.minusMonths(back.toLong())
    bar(month.atDay(1), itemsByMonth[month].orEmpty(), snacksByMonth[month].orEmpty())
  }
}

enum class PeriodKind { WEEK, MONTH, YEAR, ALL }

/** What Insights shows: one week, one calendar month, one calendar year, or everything. */
sealed interface Period {
  /** [start] is always a Monday. */
  data class Week(val start: LocalDate) : Period
  data class Month(val month: YearMonth) : Period
  data class Year(val year: Int) : Period
  data object All : Period
}

fun currentPeriod(kind: PeriodKind, today: LocalDate): Period = when (kind) {
  PeriodKind.WEEK -> Period.Week(today.weekStart())
  PeriodKind.MONTH -> Period.Month(YearMonth.from(today))
  PeriodKind.YEAR -> Period.Year(today.year)
  PeriodKind.ALL -> Period.All
}

val Period.kind: PeriodKind
  get() = when (this) {
    is Period.Week -> PeriodKind.WEEK
    is Period.Month -> PeriodKind.MONTH
    is Period.Year -> PeriodKind.YEAR
    Period.All -> PeriodKind.ALL
  }

val Period.first: LocalDate?
  get() = when (this) {
    is Period.Week -> start
    is Period.Month -> month.atDay(1)
    is Period.Year -> LocalDate.of(year, 1, 1)
    Period.All -> null
  }

val Period.last: LocalDate?
  get() = when (this) {
    is Period.Week -> start.plusDays(6)
    is Period.Month -> month.atEndOfMonth()
    is Period.Year -> LocalDate.of(year, 12, 31)
    Period.All -> null
  }

/** The days covered, never past [today]. All time starts at the first logged day. */
fun Period.bounds(today: LocalDate, firstData: LocalDate?): ClosedRange<LocalDate> {
  val from = first ?: firstData?.takeIf { it.isBefore(today) } ?: today
  val to = last?.let { minOf(it, today) } ?: today
  return from..to
}

fun Period.previous(): Period? = when (this) {
  is Period.Week -> Period.Week(start.minusWeeks(1))
  is Period.Month -> Period.Month(month.minusMonths(1))
  is Period.Year -> Period.Year(year - 1)
  Period.All -> null
}

fun Period.next(): Period? = when (this) {
  is Period.Week -> Period.Week(start.plusWeeks(1))
  is Period.Month -> Period.Month(month.plusMonths(1))
  is Period.Year -> Period.Year(year + 1)
  Period.All -> null
}

/** Only back to the period holding the first log; there is nothing to see before it. */
fun Period.canGoBack(firstData: LocalDate?): Boolean {
  val end = previous()?.last ?: return false
  return firstData != null && !end.isBefore(firstData)
}

fun Period.canGoForward(today: LocalDate): Boolean {
  val start = next()?.first ?: return false
  return !start.isAfter(today)
}

/**
 * The previous period's matching days: the same number of days from its start while [this] is
 * still running (Dec 1–16 vs Nov 1–16), the whole previous period once [this] is over. Null for
 * All time, or when less than half of those days come after the first log.
 */
fun Period.comparisonWindow(today: LocalDate, firstData: LocalDate?): ClosedRange<LocalDate>? {
  val prev = previous() ?: return null
  val start = prev.first ?: return null
  val prevEnd = prev.last ?: return null
  val end = if (last!!.isAfter(today)) minOf(start.plusDays(ChronoUnit.DAYS.between(first, today)), prevEnd) else prevEnd
  if (firstData == null || !mostlyLogged(start..end, firstData)) return null
  return start..end
}

/**
 * Whether at least half of [window] falls on or after the first log. A year whose last six weeks
 * hold the only data would otherwise make this year look 1000% up.
 */
fun mostlyLogged(window: ClosedRange<LocalDate>, firstData: LocalDate): Boolean {
  if (window.endInclusive.isBefore(firstData)) return false
  val days = ChronoUnit.DAYS.between(window.start, window.endInclusive) + 1
  val covered = ChronoUnit.DAYS.between(maxOf(window.start, firstData), window.endInclusive) + 1
  return covered * 2 >= days
}

/** Whole-number percent change, or null when there is nothing to compare against. */
fun percentChange(current: Double, previous: Double): Int? =
  if (previous == 0.0) null else Math.round((current - previous) / previous * 100).toInt()

/** A tile's change since the previous period. [goodWhenDown]: less spend, sugar or skipping is better. */
data class Delta(val percent: Int, val against: String, val goodWhenDown: Boolean = true) {
  val improved: Boolean get() = percent != 0 && (percent < 0) == goodWhenDown
  val worsened: Boolean get() = percent != 0 && !improved
  val text: String
    get() = when {
      percent > 0 -> "▲ $percent% vs $against"
      percent < 0 -> "▼ ${-percent}% vs $against"
      else -> "Same as $against"
    }
  val spoken: String
    get() = when {
      percent > 0 -> "up $percent percent vs $against"
      percent < 0 -> "down ${-percent} percent vs $against"
      else -> "same as $against"
    }
}

/** Null when there's no previous value to compare with, or it was zero. */
fun deltaOf(current: Double, previous: Double?, against: String, goodWhenDown: Boolean = true): Delta? =
  previous?.let { percentChange(current, it) }?.let { Delta(it, against, goodWhenDown) }

private val DAY_MONTH = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

fun Period.label(): String = when (this) {
  is Period.Week -> "${start.format(DAY_MONTH)} – ${start.plusDays(6).format(DAY_MONTH)}"
  is Period.Month -> month.format(MONTH_YEAR)
  is Period.Year -> year.toString()
  Period.All -> "All time"
}

/** "week", "month" or "year", for phrases like "vs previous month"; empty for All time. */
val Period.noun: String
  get() = when (this) {
    is Period.Week -> "week"
    is Period.Month -> "month"
    is Period.Year -> "year"
    Period.All -> ""
  }

enum class SugarLevel { LOW, MEDIUM, HIGH }

/** UK traffic-light bands for sugar per 100 g. */
fun sugarLevel(per100g: Double?): SugarLevel? = when {
  per100g == null -> null
  per100g < 5.0 -> SugarLevel.LOW
  per100g <= 22.5 -> SugarLevel.MEDIUM
  else -> SugarLevel.HIGH
}
