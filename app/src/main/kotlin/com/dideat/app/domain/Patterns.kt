package com.dideat.app.domain

import com.dideat.app.data.OutsideItem
import com.dideat.app.data.SnackRow
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Weekday tables below are indexed Monday = 0 … Sunday = 6. */
private val LocalDate.weekdayIndex get() = dayOfWeek.value - 1

/** Weekday patterns, over [patternWindow]. */
data class Patterns(val skips: Map<MealType, IntArray>, val occurrences: IntArray, val spend: LongArray)

/** The last 12 weeks, from the first log on; null until there are 14 days of logs to read a pattern from. */
fun patternWindow(today: LocalDate, firstLog: LocalDate?): ClosedRange<LocalDate>? {
  if (firstLog == null || ChronoUnit.DAYS.between(firstLog, today) < 13) return null
  return maxOf(firstLog, today.minusDays(83))..today
}

/** Skips per weekday. Only SKIPPED counts: a day with nothing logged is never a skip. */
fun skipsByWeekday(meals: List<Meal>, from: LocalDate, to: LocalDate): Map<MealType, IntArray> {
  val out = MealType.entries.associateWith { IntArray(7) }
  meals.filter { it.status == MealStatus.SKIPPED && it.date in from..to }
    .forEach { out.getValue(it.type)[it.date.weekdayIndex]++ }
  return out
}

/** How many of each weekday fall in [from]..[to]. */
fun weekdayOccurrences(from: LocalDate, to: LocalDate): IntArray {
  val out = IntArray(7)
  generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.forEach { out[it.weekdayIndex]++ }
  return out
}

/** The weekday that clearly stands out: at least 2, and more than every other day. */
fun peakWeekday(counts: IntArray): Int? {
  val max = counts.maxOrNull() ?: return null
  if (max < 2 || counts.count { it == max } > 1) return null
  return counts.indexOf(max)
}

/** Average spend (outside meals and snacks) on each weekday in [from]..[to]. */
fun spendByWeekday(
  items: List<OutsideItem>,
  snacks: List<SnackRow>,
  from: LocalDate,
  to: LocalDate,
  zone: ZoneId = ZoneId.systemDefault(),
): LongArray {
  val totals = LongArray(7)
  items.map { LocalDate.ofEpochDay(it.date) to it.paise }
    .plus(snacks.map { it.date(zone) to it.purchase.paise })
    .filter { (date, _) -> date in from..to }
    .forEach { (date, paise) -> totals[date.weekdayIndex] += paise }
  val days = weekdayOccurrences(from, to)
  return LongArray(7) { if (days[it] == 0) 0 else totals[it] / days[it] }
}
