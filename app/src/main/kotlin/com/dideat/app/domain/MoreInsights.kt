package com.dideat.app.domain

import com.dideat.app.data.MealLog
import com.dideat.app.data.OutsideItem
import com.dideat.app.data.SnackRow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Outside-meal spend per meal type in [from]..[to]; every type is present, 0 when nothing was spent. */
fun spendByMeal(items: List<OutsideItem>, from: LocalDate, to: LocalDate): Map<MealType, Long> {
  val days = from.toEpochDay()..to.toEpochDay()
  val inRange = items.filter { it.date in days }
  return MealType.entries.associateWith { type -> inRange.filter { it.type == type }.sumOf { it.paise } }
}

/** The day with the most food spend, and that day's priciest outside meal (null if it was all snacks). */
data class BigDay(val date: LocalDate, val totalPaise: Long, val topMeal: MealType?, val topMealPaise: Long)

/** Null when nothing was spent in [from]..[to]. Ties go to the most recent day. */
fun biggestSpendDay(
  items: List<OutsideItem>,
  snacks: List<SnackRow>,
  from: LocalDate,
  to: LocalDate,
  zone: ZoneId = ZoneId.systemDefault(),
): BigDay? {
  val byDay = HashMap<LocalDate, Long>()
  items.forEach { val d = LocalDate.ofEpochDay(it.date); if (d in from..to) byDay.merge(d, it.paise, Long::plus) }
  snacks.forEach { val d = it.date(zone); if (d in from..to) byDay.merge(d, it.purchase.paise, Long::plus) }
  val (day, total) = byDay.entries.filter { it.value > 0 }
    .maxWithOrNull(compareBy<Map.Entry<LocalDate, Long>> { it.value }.thenBy { it.key }) ?: return null
  val top = items.filter { it.date == day.toEpochDay() }.groupBy { it.type }
    .mapValues { (_, v) -> v.sumOf { it.paise } }.maxByOrNull { it.value }
  return BigDay(day, total, top?.key, top?.value ?: 0)
}

private val WEEKEND = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)

/** Average spend and skipped meals per day, Monday–Friday against Saturday–Sunday. */
data class WeekSplit(
  val weekdaySpendPerDay: Long,
  val weekendSpendPerDay: Long,
  val weekdaySkipsPerDay: Double,
  val weekendSkipsPerDay: Double,
)

/** Null unless [from]..[to] holds at least one weekday and one weekend day to compare. */
fun weekdayVsWeekend(
  meals: List<Meal>,
  items: List<OutsideItem>,
  snacks: List<SnackRow>,
  from: LocalDate,
  to: LocalDate,
  zone: ZoneId = ZoneId.systemDefault(),
): WeekSplit? {
  val occurrences = weekdayOccurrences(from, to) // Monday first
  val weekendDays = occurrences[5] + occurrences[6]
  val weekDays = occurrences.sum() - weekendDays
  if (weekDays == 0 || weekendDays == 0) return null
  var weekSpend = 0L
  var weekendSpend = 0L
  fun add(date: LocalDate, paise: Long) {
    if (date !in from..to) return
    if (date.dayOfWeek in WEEKEND) weekendSpend += paise else weekSpend += paise
  }
  items.forEach { add(LocalDate.ofEpochDay(it.date), it.paise) }
  snacks.forEach { add(it.date(zone), it.purchase.paise) }
  val skips = meals.filter { it.status == MealStatus.SKIPPED && it.date in from..to }
  val weekendSkips = skips.count { it.date.dayOfWeek in WEEKEND }
  return WeekSplit(
    weekdaySpendPerDay = weekSpend / weekDays,
    weekendSpendPerDay = weekendSpend / weekendDays,
    weekdaySkipsPerDay = (skips.size - weekendSkips).toDouble() / weekDays,
    weekendSkipsPerDay = weekendSkips.toDouble() / weekendDays,
  )
}

/** Days with all three meals logged (eaten or skipped), out of the days in the range. */
data class Consistency(val fullDays: Int, val days: Int) {
  val percent: Int get() = if (days == 0) 0 else Math.round(fullDays * 100f / days)
}

/** Days before the first ever log don't count against the user, the same as [notLoggedCounts]. */
fun loggingConsistency(meals: List<Meal>, from: LocalDate, to: LocalDate): Consistency {
  val first = meals.minOfOrNull { it.date } ?: return Consistency(0, 0)
  val start = maxOf(from, first)
  if (start.isAfter(to)) return Consistency(0, 0)
  val days = (to.toEpochDay() - start.toEpochDay() + 1).toInt()
  val full = meals.filter { it.date in start..to }.groupBy { it.date }
    .count { (_, v) -> v.map { it.type }.toSet().size == MealType.entries.size }
  return Consistency(full, days)
}

/** A recap of one calendar year, up to [today] for the current one. */
data class YearReview(
  val year: Int,
  val home: Int,
  val outside: Int,
  val skipped: Int,
  val spendPaise: Long,
  val topDish: String?,
  val topPlace: String?,
  /** The month with the most meals eaten at home. */
  val bestMonth: YearMonth?,
  val priciestMonth: YearMonth?,
  val priciestMonthPaise: Long,
  val soFar: Boolean,
)

fun yearReview(
  logs: List<MealLog>,
  items: List<OutsideItem>,
  snacks: List<SnackRow>,
  year: Int,
  today: LocalDate,
  zone: ZoneId = ZoneId.systemDefault(),
): YearReview {
  val from = LocalDate.of(year, 1, 1)
  val to = minOf(LocalDate.of(year, 12, 31), today)
  val summary = spendSummary(logs, items, snacks, from, to, zone)
  val meals = logs.map { it.toMeal() }.filter { it.date in from..to }
  val homeByMonth = meals.filter { it.status == MealStatus.HOME }.groupingBy { YearMonth.from(it.date) }.eachCount()
  val spendByMonth = HashMap<YearMonth, Long>()
  items.forEach { val d = LocalDate.ofEpochDay(it.date); if (d in from..to) spendByMonth.merge(YearMonth.from(d), it.paise, Long::plus) }
  snacks.forEach { val d = it.date(zone); if (d in from..to) spendByMonth.merge(YearMonth.from(d), it.purchase.paise, Long::plus) }
  val pricey = spendByMonth.entries.filter { it.value > 0 }.maxByOrNull { it.value }
  return YearReview(
    year = year,
    home = meals.count { it.status == MealStatus.HOME },
    outside = meals.count { it.status == MealStatus.OUTSIDE },
    skipped = meals.count { it.status == MealStatus.SKIPPED },
    spendPaise = summary.outsidePaise + summary.snackPaise,
    topDish = summary.topDishes.firstOrNull()?.first,
    topPlace = summary.topPlaces.firstOrNull()?.first,
    bestMonth = homeByMonth.entries.maxByOrNull { it.value }?.key,
    priciestMonth = pricey?.key,
    priciestMonthPaise = pricey?.value ?: 0,
    soFar = to == today && today.year == year && !(today.monthValue == 12 && today.dayOfMonth == 31),
  )
}
