package com.dideat.app.data

import kotlinx.serialization.Serializable

/** No defaults on purpose: a file missing any table is rejected instead of wiping it. */
@Serializable
data class BackupData(
  val version: Int,
  val logs: List<MealLog>,
  val items: List<OutsideItem>,
  val foods: List<FoodName>,
  val places: List<Place>,
  val products: List<Product>,
  val snacks: List<SnackPurchase>,
)
