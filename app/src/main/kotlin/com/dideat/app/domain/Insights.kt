package com.dideat.app.domain

import com.dideat.app.data.OutsideItem
import com.dideat.app.data.SnackRow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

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

data class WeekBar(val start: LocalDate, val outsidePaise: Long, val snackPaise: Long, val sugarG: Double, val kcal: Double)

/** One bar per Monday-first week, oldest first, ending with the week of [today]. */
fun weeklyBars(
  items: List<OutsideItem>,
  snacks: List<SnackRow>,
  today: LocalDate,
  weeks: Int,
  zone: ZoneId = ZoneId.systemDefault(),
): List<WeekBar> {
  val last = today.weekStart()
  val itemsByWeek = items.groupBy { LocalDate.ofEpochDay(it.date).weekStart() }
  val snacksByWeek = snacks.groupBy { it.date(zone).weekStart() }
  return (weeks - 1 downTo 0).map { back ->
    val start = last.minusWeeks(back.toLong())
    val s = snacksByWeek[start].orEmpty()
    val n = totals(s)
    WeekBar(start, itemsByWeek[start].orEmpty().sumOf { it.paise }, s.sumOf { it.purchase.paise }, n.sugarG, n.kcal)
  }
}

enum class Range(val label: String) {
  WEEK("This week"), MONTH("This month"), ALL("All time");

  fun start(today: LocalDate, firstData: LocalDate?): LocalDate = when (this) {
    WEEK -> today.weekStart()
    MONTH -> today.withDayOfMonth(1)
    ALL -> firstData?.takeIf { it.isBefore(today) } ?: today
  }
}

enum class SugarLevel { LOW, MEDIUM, HIGH }

/** UK traffic-light bands for sugar per 100 g. */
fun sugarLevel(per100g: Double?): SugarLevel? = when {
  per100g == null -> null
  per100g < 5.0 -> SugarLevel.LOW
  per100g <= 22.5 -> SugarLevel.MEDIUM
  else -> SugarLevel.HIGH
}
