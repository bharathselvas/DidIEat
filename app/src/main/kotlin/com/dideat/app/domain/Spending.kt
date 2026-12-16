package com.dideat.app.domain

import com.dideat.app.data.MealLog
import com.dideat.app.data.OutsideItem
import com.dideat.app.data.SnackRow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

fun SnackRow.date(zone: ZoneId = ZoneId.systemDefault()): LocalDate =
  Instant.ofEpochMilli(purchase.at).atZone(zone).toLocalDate()

data class SpendSummary(
  val outsidePaise: Long,
  val snackPaise: Long,
  val avgOutsideMealPaise: Long,
  val snackCount: Int,
  val topDishes: List<Pair<String, Int>>,
  val topPlaces: List<Pair<String, Long>>,
  val topSnacks: List<Pair<String, Int>>,
  val homeCount: Int,
  val outsideCount: Int,
)

fun spendSummary(
  logs: List<MealLog>,
  items: List<OutsideItem>,
  snacks: List<SnackRow>,
  from: LocalDate,
  to: LocalDate,
  zone: ZoneId = ZoneId.systemDefault(),
): SpendSummary {
  val days = from.toEpochDay()..to.toEpochDay()
  val meals = logs.filter { it.date in days }
  val dishes = items.filter { it.date in days }
  val bought = snacks.filter { it.date(zone) in from..to }
  val outside = dishes.sumOf { it.paise }
  val paidMeals = dishes.map { it.date to it.type }.distinct().size
  val perMeal = dishes.groupBy { it.date to it.type }.mapValues { (_, v) -> v.sumOf { it.paise } }
  return SpendSummary(
    outsidePaise = outside,
    snackPaise = bought.sumOf { it.purchase.paise },
    avgOutsideMealPaise = if (paidMeals == 0) 0 else outside / paidMeals,
    snackCount = bought.sumOf { it.purchase.quantity },
    topDishes = dishes.groupBy { it.name.lowercase() }
      .map { (_, v) -> v.first().name to v.size }.sortedByDescending { it.second }.take(5),
    topPlaces = meals.filter { it.place != null }.groupBy { it.place!!.lowercase() }
      .map { (_, v) -> v.first().place!! to v.sumOf { perMeal[it.date to it.type] ?: 0L } }
      .sortedByDescending { it.second }.take(5),
    // By name, not id: each hand-added (no barcode) purchase creates its own product row.
    topSnacks = bought.groupBy { it.product.name.trim().lowercase() }
      .map { (_, v) -> v.first().product.name.trim() to v.sumOf { it.purchase.quantity } }
      .sortedByDescending { it.second }.take(5),
    homeCount = meals.count { it.status == MealStatus.HOME },
    outsideCount = meals.count { it.status == MealStatus.OUTSIDE },
  )
}

/** This month's spend at the pace so far; null for the first two days, when the pace means little. */
fun forecast(spentPaise: Long, today: LocalDate): Long? {
  if (today.dayOfMonth < 3) return null
  return Math.round(spentPaise.toDouble() / today.dayOfMonth * today.lengthOfMonth())
}

/** A month's food spend (outside meals and snacks) against the user's budget; [limitPaise] 0 means none set. */
data class Budget(val limitPaise: Long, val spentPaise: Long, val forecastPaise: Long?) {
  val leftPaise: Long get() = limitPaise - spentPaise
  val fraction: Float get() = if (limitPaise <= 0) 0f else spentPaise.toFloat() / limitPaise
}
