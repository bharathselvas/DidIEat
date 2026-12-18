package com.dideat.app.domain

import com.dideat.app.data.Product
import com.dideat.app.data.SnackRow

/**
 * [partial] means a snack lacked sugar, calories or pack size, so those totals are a lower bound.
 * [extrasPartial] is the same for fat, saturated fat, salt and protein.
 */
data class NutritionTotals(
  val sugarG: Double,
  val kcal: Double,
  val fatG: Double,
  val saltG: Double,
  val partial: Boolean,
  val satFatG: Double = 0.0,
  val proteinG: Double = 0.0,
  val extrasPartial: Boolean = false,
)

fun totals(snacks: List<SnackRow>): NutritionTotals {
  var partial = false
  var extrasPartial = false
  /** Gaps in fat, salt and the like don't make the headline sugar and calories "partial". */
  fun sum(flagsPartial: Boolean, per100: (Product) -> Double?) = snacks.sumOf { row ->
    val value = per100(row.product)
    val pack = row.product.packSizeG
    if (value == null || pack == null) {
      if (flagsPartial) partial = true else extrasPartial = true
      0.0
    } else value * pack / 100 * row.purchase.quantity
  }
  return NutritionTotals(
    sugarG = sum(true) { it.sugar },
    kcal = sum(true) { it.kcal },
    fatG = sum(false) { it.fat },
    saltG = sum(false) { it.salt },
    satFatG = sum(false) { it.satFat },
    proteinG = sum(false) { it.protein },
    partial = partial,
    extrasPartial = extrasPartial,
  )
}
