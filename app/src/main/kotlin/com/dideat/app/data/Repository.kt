package com.dideat.app.data

import androidx.room.withTransaction
import com.dideat.app.domain.MealStatus
import com.dideat.app.domain.MealType
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

data class ItemDraft(val name: String, val paise: Long)

private fun clean(name: String) = name.trim().replace(Regex("\\s+"), " ")

class Repository(private val db: Db) {
  private val dao = db.dao()

  val logs = dao.logs()
  val items = dao.items()
  val snacks = dao.snacks()
  val foodNames = dao.foodNames()
  val places = dao.places()

  /** Products bought before, most recent first, for one-tap re-logging. */
  val recentProducts = dao.recentProducts(12)

  /** Items and place only apply to OUTSIDE; any other status removes what was there. */
  suspend fun setMeal(
    date: LocalDate,
    type: MealType,
    status: MealStatus,
    items: List<ItemDraft> = emptyList(),
    place: String? = null,
  ) = db.withTransaction {
    val day = date.toEpochDay()
    val outside = status == MealStatus.OUTSIDE
    val where = place?.let(::clean)?.takeIf { outside && it.isNotEmpty() }
    dao.upsertLog(MealLog(day, type, status, where))
    dao.deleteItems(day, type)
    if (outside) {
      val rows = items.map { OutsideItem(date = day, type = type, name = clean(it.name), paise = it.paise) }
      dao.insertItems(rows)
      rows.forEach { rememberFood(it.name) }
      where?.let { rememberPlace(it) }
    }
  }

  suspend fun status(date: LocalDate, type: MealType): MealStatus? = dao.log(date.toEpochDay(), type)?.status

  suspend fun clearMeal(date: LocalDate, type: MealType) = db.withTransaction {
    dao.deleteLog(date.toEpochDay(), type)
    dao.deleteItems(date.toEpochDay(), type)
  }

  private suspend fun rememberFood(name: String) {
    val key = name.lowercase()
    val old = dao.foodName(key)
    dao.upsertFood(FoodName(key, old?.name ?: name, (old?.useCount ?: 0) + 1, System.currentTimeMillis()))
  }

  private suspend fun rememberPlace(name: String) {
    val key = name.lowercase()
    val old = dao.place(key)
    dao.upsertPlace(Place(key, old?.name ?: name, (old?.useCount ?: 0) + 1, System.currentTimeMillis()))
  }

  suspend fun forgetFood(name: String) = dao.forgetFood(name)

  suspend fun forgetPlace(name: String) = dao.forgetPlace(name)

  suspend fun findProduct(barcode: String) = dao.product(barcode)

  /**
   * Saves the product with the purchase. A known product (same barcode, or same name when there is no barcode)
   * is updated in place, so corrections carry over to the next time it's logged.
   */
  suspend fun addSnack(product: Product, quantity: Int, paise: Long, at: Instant = Instant.now()) = db.withTransaction {
    val cleaned = product.copy(name = clean(product.name), brand = product.brand?.let(::clean)?.ifEmpty { null })
    val existing = if (cleaned.barcode != null) dao.product(cleaned.barcode) else dao.productByName(cleaned.name.lowercase())
    val id = if (existing != null) {
      val name = if (cleaned.barcode == null) existing.name else cleaned.name
      dao.updateProduct(cleaned.copy(id = existing.id, name = name))
      existing.id
    } else {
      dao.insertProduct(cleaned.copy(id = 0))
    }
    dao.insertSnack(SnackPurchase(productId = id, quantity = quantity, paise = paise, at = at.toEpochMilli()))
  }

  suspend fun updateSnack(id: Long, quantity: Int, paise: Long) = dao.updateSnack(id, quantity, paise)

  suspend fun deleteSnack(id: Long) = dao.deleteSnack(id)

  /** Everything in the database, plus [settings] (kept in DataStore, so the caller passes them in). */
  suspend fun exportJson(settings: BackupSettings?): String = db.withTransaction {
    Json.encodeToString(
      BackupData.serializer(),
      BackupData(
        BACKUP_VERSION, logs.first(), items.first(), dao.allFoods(), dao.allPlaces(), dao.allProducts(), dao.allSnacks(),
        settings,
      ),
    )
  }

  /**
   * Parses and validates everything before touching the database; a failed insert rolls back.
   * Returns the file's settings for the caller to apply, or null for a version 1 file.
   */
  suspend fun importJson(json: String): BackupSettings? {
    val data = Json.decodeFromString(BackupData.serializer(), json)
    require(data.version in 1..BACKUP_VERSION) { "Unsupported backup version ${data.version}" }
    db.withTransaction {
      wipe()
      dao.insertLogs(data.logs)
      dao.insertItems(data.items)
      dao.insertFoods(data.foods)
      dao.insertPlaces(data.places)
      dao.insertProducts(data.products)
      dao.insertSnacks(data.snacks)
    }
    return data.settings
  }

  suspend fun wipe() = db.withTransaction {
    dao.wipeSnacks(); dao.wipeProducts(); dao.wipeItems(); dao.wipeLogs(); dao.wipeFoods(); dao.wipePlaces()
  }
}
