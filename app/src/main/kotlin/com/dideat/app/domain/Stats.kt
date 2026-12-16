package com.dideat.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

private fun days(from: LocalDate, to: LocalDate) =
  generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }

fun skipCounts(meals: List<Meal>, from: LocalDate, to: LocalDate): Map<MealType, Int> =
  MealType.entries.associateWith { type ->
    meals.count { it.type == type && it.status == MealStatus.SKIPPED && it.date in from..to }
  }

/** Days before the first ever log are not the user's fault, so [from] is clamped to it. */
fun notLoggedCounts(meals: List<Meal>, from: LocalDate, to: LocalDate): Map<MealType, Int> {
  val first = meals.minOfOrNull { it.date } ?: return MealType.entries.associateWith { 0 }
  val start = maxOf(from, first)
  val total = days(start, to).count()
  return MealType.entries.associateWith { type ->
    total - meals.count { it.type == type && it.date in start..to }
  }
}

/** Consecutive days with all three meals eaten. An unfinished today doesn't break the run. */
fun streak(meals: List<Meal>, today: LocalDate): Int {
  val full = meals.filter { it.status != MealStatus.SKIPPED }
    .groupBy { it.date }
    .filterValues { list -> list.map { it.type }.toSet().size == MealType.entries.size }
    .keys
  var day = if (today in full) today else today.minusDays(1)
  var n = 0
  while (day in full) { n++; day = day.minusDays(1) }
  return n
}

/** Meals eaten that day, or null if nothing was logged. */
fun eatenCount(meals: List<Meal>, date: LocalDate): Int? {
  val logged = meals.filter { it.date == date }
  return if (logged.isEmpty()) null else logged.count { it.status != MealStatus.SKIPPED }
}

/** Monday-first week columns ending with the week of [today]; future days are null. */
fun heatmapWeeks(today: LocalDate, weeks: Int): List<List<LocalDate?>> {
  val lastMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
  return (weeks - 1 downTo 0).map { back ->
    val monday = lastMonday.minusWeeks(back.toLong())
    (0L..6L).map { monday.plusDays(it).takeUnless { d -> d.isAfter(today) } }
  }
}

/** Monday-first week columns covering calendar [year]; days outside it, or after [today], are null. */
fun heatmapYear(year: Int, today: LocalDate): List<List<LocalDate?>> {
  val jan1 = LocalDate.of(year, 1, 1)
  val dec31 = LocalDate.of(year, 12, 31)
  val firstMonday = jan1.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
  val lastMonday = dec31.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
  return generateSequence(firstMonday) { it.plusWeeks(1) }.takeWhile { !it.isAfter(lastMonday) }.map { monday ->
    (0L..6L).map { monday.plusDays(it).takeIf { d -> d.year == year && !d.isAfter(today) } }
  }.toList()
}

/** Calendar years that can hold logs, newest first. */
fun heatmapYears(firstData: LocalDate?, today: LocalDate): List<Int> =
  (today.year downTo minOf(firstData?.year ?: today.year, today.year)).toList()
