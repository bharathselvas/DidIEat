package com.dideat.app.data

import androidx.room.*
import com.dideat.app.domain.MealType
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
  @Query("SELECT * FROM MealLog ORDER BY date") fun logs(): Flow<List<MealLog>>
  @Query("SELECT * FROM OutsideItem ORDER BY date, id") fun items(): Flow<List<OutsideItem>>
  @Transaction @Query("SELECT * FROM SnackPurchase ORDER BY at DESC") fun snacks(): Flow<List<SnackRow>>
  @Query("SELECT name FROM FoodName ORDER BY useCount DESC, lastUsed DESC") fun foodNames(): Flow<List<String>>
  @Query("SELECT name FROM Place ORDER BY useCount DESC, lastUsed DESC") fun places(): Flow<List<String>>

  @Query("SELECT * FROM MealLog WHERE date = :date AND type = :type") suspend fun log(date: Long, type: MealType): MealLog?
  @Upsert suspend fun upsertLog(log: MealLog)
  @Query("DELETE FROM MealLog WHERE date = :date AND type = :type") suspend fun deleteLog(date: Long, type: MealType)
  @Query("DELETE FROM OutsideItem WHERE date = :date AND type = :type") suspend fun deleteItems(date: Long, type: MealType)
  @Insert suspend fun insertItems(items: List<OutsideItem>)

  @Query("SELECT * FROM FoodName WHERE `key` = :key") suspend fun foodName(key: String): FoodName?
  @Upsert suspend fun upsertFood(food: FoodName)
  @Query("DELETE FROM FoodName WHERE name = :name") suspend fun forgetFood(name: String)
  @Query("SELECT * FROM Place WHERE `key` = :key") suspend fun place(key: String): Place?
  @Upsert suspend fun upsertPlace(place: Place)
  @Query("DELETE FROM Place WHERE name = :name") suspend fun forgetPlace(name: String)

  @Query("SELECT * FROM Product WHERE barcode = :barcode") suspend fun product(barcode: String): Product?
  /** Hand-added products have no barcode, so they're matched by (already cleaned) name. */
  @Query("SELECT * FROM Product WHERE barcode IS NULL AND lower(name) = :key LIMIT 1")
  suspend fun productByName(key: String): Product?
  @Query(
    "SELECT Product.* FROM Product JOIN SnackPurchase ON SnackPurchase.productId = Product.id " +
      "GROUP BY Product.id ORDER BY MAX(SnackPurchase.at) DESC LIMIT :limit",
  )
  fun recentProducts(limit: Int): Flow<List<Product>>
  @Insert suspend fun insertProduct(product: Product): Long
  @Update suspend fun updateProduct(product: Product)
  @Insert suspend fun insertSnack(snack: SnackPurchase)
  @Query("DELETE FROM SnackPurchase WHERE id = :id") suspend fun deleteSnack(id: Long)
  @Query("UPDATE SnackPurchase SET quantity = :quantity, paise = :paise WHERE id = :id")
  suspend fun updateSnack(id: Long, quantity: Int, paise: Long)

  @Query("SELECT * FROM FoodName") suspend fun allFoods(): List<FoodName>
  @Query("SELECT * FROM Place") suspend fun allPlaces(): List<Place>
  @Query("SELECT * FROM Product") suspend fun allProducts(): List<Product>
  @Query("SELECT * FROM SnackPurchase") suspend fun allSnacks(): List<SnackPurchase>
  @Insert suspend fun insertLogs(rows: List<MealLog>)
  @Insert suspend fun insertFoods(rows: List<FoodName>)
  @Insert suspend fun insertPlaces(rows: List<Place>)
  @Insert suspend fun insertProducts(rows: List<Product>)
  @Insert suspend fun insertSnacks(rows: List<SnackPurchase>)
  @Query("DELETE FROM MealLog") suspend fun wipeLogs()
  @Query("DELETE FROM OutsideItem") suspend fun wipeItems()
  @Query("DELETE FROM FoodName") suspend fun wipeFoods()
  @Query("DELETE FROM Place") suspend fun wipePlaces()
  @Query("DELETE FROM Product") suspend fun wipeProducts()
  @Query("DELETE FROM SnackPurchase") suspend fun wipeSnacks()
}
