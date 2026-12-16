package com.dideat.app.domain

import com.dideat.app.data.SnackRow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class Tone { GOOD, WARN, INFO }

/** One plain sentence for the top of Insights. */
data class Highlight(val text: String, val tone: Tone)

/** Everything the highlights read, for the period on screen. */
data class HighlightInput(
  /** "week" or "month"; empty for All time. */
  val noun: String,
  val budget: Budget?,
  val skipsNow: Int,
  /** Mean skips over the previous few periods; null when there's no history. */
  val skipsUsual: Double?,
  val spendNow: Long,
  /** Spend over the matching days of the previous period; null when there's nothing to compare. */
  val spendPrev: Long?,
  /** Weeks in the period whose snack sugar went over the weekly limit; 0 of 0 with no limit. */
  val sugarWeeksOver: Int,
  val sugarWeeks: Int,
  /** The strongest skip pattern: a meal and a weekday index (Monday = 0). */
  val pattern: Pair<MealType, Int>?,
  val streak: Int,
  val money: (Long) -> String,
)

private const val MIN_SPEND_CHANGE_PERCENT = 20
private const val MIN_SPEND_CHANGE_PAISE = 10_000L // ₹100: smaller swings aren't worth a headline

/** At most three facts worth knowing, most important first. Empty when nothing stands out. */
fun highlights(input: HighlightInput): List<Highlight> = with(input) {
  listOfNotNull(budgetLine(), skipLine(), spendLine(), sugarLine(), patternLine(), streakLine()).take(3)
}

private fun HighlightInput.budgetLine(): Highlight? {
  val b = budget?.takeIf { it.limitPaise > 0 } ?: return null
  val ahead = b.forecastPaise
  return when {
    b.spentPaise > b.limitPaise -> Highlight("${money(b.spentPaise - b.limitPaise)} over your ${money(b.limitPaise)} budget.", Tone.WARN)
    ahead != null && ahead > b.limitPaise -> Highlight("On track for ${money(ahead)}, ${money(ahead - b.limitPaise)} over budget.", Tone.WARN)
    ahead != null -> Highlight("On track to stay ${money(b.limitPaise - ahead)} under budget.", Tone.GOOD)
    else -> null
  }
}

private fun HighlightInput.skipLine(): Highlight? {
  val usual = skipsUsual
  if (skipsNow < 3 || (usual != null && skipsNow < 2 * usual)) return null
  val span = if (noun.isEmpty()) "so far" else "this $noun"
  val tail = usual?.let { ", usually about ${it.roundToInt()}" }.orEmpty()
  return Highlight("Skipped $skipsNow meals $span$tail.", Tone.WARN)
}

private fun HighlightInput.spendLine(): Highlight? {
  val prev = spendPrev ?: return null
  val pct = percentChange(spendNow.toDouble(), prev.toDouble()) ?: return null
  if (abs(pct) < MIN_SPEND_CHANGE_PERCENT || abs(spendNow - prev) < MIN_SPEND_CHANGE_PAISE) return null
  val more = pct > 0
  return Highlight(
    "Spent ${abs(pct)}% ${if (more) "more" else "less"} than the same days last $noun.",
    if (more) Tone.WARN else Tone.GOOD,
  )
}

private fun HighlightInput.sugarLine(): Highlight? =
  if (sugarWeeksOver > 0) Highlight("Sugar was over your weekly limit in $sugarWeeksOver of $sugarWeeks weeks.", Tone.WARN) else null

private fun HighlightInput.patternLine(): Highlight? = pattern?.let { (meal, day) ->
  val weekday = DayOfWeek.of(day + 1).getDisplayName(TextStyle.FULL, Locale.ENGLISH)
  Highlight("${meal.label} is most often skipped on ${weekday}s.", Tone.INFO)
}

private fun HighlightInput.streakLine(): Highlight? =
  if (streak >= 7) Highlight("$streak days in a row with all three meals.", Tone.GOOD) else null

/** Mean skips over the [count] periods before [period] that overlap the user's history; null if none do. */
fun usualSkips(meals: List<Meal>, period: Period, first: LocalDate?, count: Int = 4): Double? {
  if (first == null) return null
  val earlier = generateSequence(period.previous()) { it.previous() }.take(count)
    .map { it.bounds(LocalDate.MAX, first) }
    .filter { !it.endInclusive.isBefore(first) }
    .toList()
  if (earlier.isEmpty()) return null
  return earlier.map { skipCounts(meals, it.start, it.endInclusive).values.sum() }.average()
}

/** Weeks touching [range] whose snack sugar went over [limitG], and how many weeks that is; 0 to 0 with no limit. */
fun sugarWeeks(snacks: List<SnackRow>, range: ClosedRange<LocalDate>, limitG: Int, zone: ZoneId = ZoneId.systemDefault()): Pair<Int, Int> {
  if (limitG <= 0) return 0 to 0
  val byWeek = snacks.groupBy { it.date(zone).weekStart() }
  val weeks = generateSequence(range.start.weekStart()) { it.plusWeeks(1) }.takeWhile { !it.isAfter(range.endInclusive) }.toList()
  return weeks.count { totals(byWeek[it].orEmpty()).sugarG > limitG } to weeks.size
}
