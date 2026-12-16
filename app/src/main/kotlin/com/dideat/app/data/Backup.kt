package com.dideat.app.data

import com.dideat.app.domain.MealType
import kotlinx.serialization.Serializable

/** Current backup format. Version 1 files (no settings) still import. */
const val BACKUP_VERSION = 2

/**
 * No defaults on purpose: a file missing any table is rejected instead of wiping it.
 * The one exception is [settings], which version 1 files don't have.
 */
@Serializable
data class BackupData(
  val version: Int,
  val logs: List<MealLog>,
  val items: List<OutsideItem>,
  val foods: List<FoodName>,
  val places: List<Place>,
  val products: List<Product>,
  val snacks: List<SnackPurchase>,
  val settings: BackupSettings? = null,
)

@Serializable
data class BackupReminder(val enabled: Boolean, val minuteOfDay: Int)

/** Everything in Settings except the auto-backup folder, which only works on the phone that picked it. */
@Serializable
data class BackupSettings(
  val reminders: Map<MealType, BackupReminder>,
  val symbol: String,
  val sugarLimitG: Int,
  val budgetPaise: Long,
)
