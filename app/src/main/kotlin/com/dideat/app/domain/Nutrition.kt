package com.dideat.app.domain

import com.dideat.app.data.Product
import com.dideat.app.data.SnackRow

/** [partial] means a snack lacked sugar, calories or pack size, so those totals are a lower bound. */
data class NutritionTotals(val sugarG: Double, val kcal: Double, val fatG: Double, val saltG: Double, val partial: Boolean)

fun totals(snacks: List<SnackRow>): NutritionTotals {
  var partial = false
  /** Fat and salt aren't shown as totals, so gaps there don't make the headline numbers "partial". */
  fun sum(flagsPartial: Boolean, per100: (Product) -> Double?) = snacks.sumOf { row ->
    val value = per100(row.product)
    val pack = row.product.packSizeG
    if (value == null || pack == null) {
      if (flagsPartial) partial = true
      0.0
    } else value * pack / 100 * row.purchase.quantity
  }
  return NutritionTotals(
    sugarG = sum(true) { it.sugar },
    kcal = sum(true) { it.kcal },
    fatG = sum(false) { it.fat },
    saltG = sum(false) { it.salt },
    partial = partial,
  )
}
