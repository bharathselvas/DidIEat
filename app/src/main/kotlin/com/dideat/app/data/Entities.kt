package com.dideat.app.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.dideat.app.domain.Meal
import com.dideat.app.domain.MealStatus
import com.dideat.app.domain.MealType
import java.time.LocalDate
import kotlinx.serialization.Serializable

@Serializable
@Entity(primaryKeys = ["date", "type"])
data class MealLog(
  val date: Long,
  val type: MealType,
  val status: MealStatus,
  val place: String? = null,
  val loggedAt: Long = System.currentTimeMillis(),
) {
  fun toMeal() = Meal(LocalDate.ofEpochDay(date), type, status)
}

@Serializable
@Entity(indices = [Index("date", "type")])
data class OutsideItem(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val date: Long,
  val type: MealType,
  val name: String,
  val paise: Long,
)

/** Autocomplete suggestions. Deliberately no price. */
@Serializable
@Entity
data class FoodName(@PrimaryKey val key: String, val name: String, val useCount: Int, val lastUsed: Long)

@Serializable
@Entity
data class Place(@PrimaryKey val key: String, val name: String, val useCount: Int, val lastUsed: Long)

/** Nutrients are per 100 g; null means unknown. */
@Serializable
@Entity(indices = [Index("barcode", unique = true)])
data class Product(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val barcode: String? = null,
  val name: String,
  val brand: String? = null,
  val packSizeG: Double? = null,
  val sugar: Double? = null,
  val kcal: Double? = null,
  val fat: Double? = null,
  val satFat: Double? = null,
  val salt: Double? = null,
  val protein: Double? = null,
  val carbs: Double? = null,
)

@Serializable
@Entity
data class SnackPurchase(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val productId: Long,
  val quantity: Int,
  val paise: Long,
  val at: Long,
)

data class SnackRow(
  @Embedded val purchase: SnackPurchase,
  @Relation(parentColumn = "productId", entityColumn = "id") val product: Product,
)
