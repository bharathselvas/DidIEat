package com.dideat.app

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.dideat.app.data.*
import com.dideat.app.domain.MealStatus
import com.dideat.app.domain.MealType
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class RepositoryTest {
  private val db = Room.inMemoryDatabaseBuilder(
    InstrumentationRegistry.getInstrumentation().targetContext, Db::class.java,
  ).build()
  private val repo = Repository(db)
  private val day = LocalDate.of(2026, 3, 1)

  @After fun close() = db.close()

  private suspend fun outside(vararg items: ItemDraft, place: String? = null) =
    repo.setMeal(day, MealType.LUNCH, MealStatus.OUTSIDE, items.toList(), place)

  @Test fun multipleItems_stored() = runBlocking {
    outside(ItemDraft("Dosa", 6000), ItemDraft("Coffee", 2000), place = "Saravana")
    assertEquals(8000L, repo.items.first().sumOf { it.paise })
    assertEquals("Saravana", repo.logs.first().single().place)
    assertEquals(listOf("Saravana"), repo.places.first())
  }

  @Test fun outsideToHome_deletesItems() = runBlocking {
    outside(ItemDraft("Dosa", 6000), place = "Saravana")
    repo.setMeal(day, MealType.LUNCH, MealStatus.HOME)
    assertTrue(repo.items.first().isEmpty())
    assertNull(repo.logs.first().single().place)
  }

  @Test fun editingOutsideMeal_replacesItems() = runBlocking {
    outside(ItemDraft("Dosa", 6000))
    outside(ItemDraft("Idli", 3000))
    assertEquals(listOf("Idli"), repo.items.first().map { it.name })
  }

  @Test fun clearMeal_removesLogAndItems() = runBlocking {
    outside(ItemDraft("Dosa", 6000))
    repo.clearMeal(day, MealType.LUNCH)
    assertTrue(repo.logs.first().isEmpty()); assertTrue(repo.items.first().isEmpty())
  }

  @Test fun foodNames_dedupedIgnoringCaseAndSpaces() = runBlocking {
    outside(ItemDraft("Dosa", 1), ItemDraft("  dosa ", 2))
    assertEquals(listOf("Dosa"), repo.foodNames.first())
    assertEquals(2, db.dao().foodName("dosa")!!.useCount)
  }

  @Test fun handAddedSnack_sameNameReusesProductWithLatestInfo() = runBlocking {
    repo.addSnack(Product(name = "Samosa", sugar = 2.0), 1, 2000)
    repo.addSnack(Product(name = " samosa ", sugar = 2.0, kcal = 262.0, packSizeG = 90.0), 2, 4000)
    val snacks = repo.snacks.first()
    assertEquals(2, snacks.size)
    assertEquals(1, snacks.map { it.product.id }.toSet().size)
    assertEquals(262.0, snacks.first().product.kcal!!, 0.0)
    assertEquals("Samosa", snacks.first().product.name)
  }

  @Test fun recentProducts_newestFirstAndDistinct() = runBlocking {
    repo.addSnack(Product(barcode = "1", name = "A"), 1, 100, Instant.ofEpochMilli(1_000))
    repo.addSnack(Product(name = "B"), 1, 100, Instant.ofEpochMilli(2_000))
    repo.addSnack(Product(barcode = "1", name = "A"), 1, 100, Instant.ofEpochMilli(3_000))
    assertEquals(listOf("A", "B"), repo.recentProducts.first().map { it.name })
  }

  @Test fun updateSnack_changesQuantityAndPriceOnly() = runBlocking {
    val at = Instant.ofEpochMilli(5_000)
    repo.addSnack(Product(name = "Chips"), 1, 2000, at)
    val id = repo.snacks.first().single().purchase.id
    repo.updateSnack(id, 3, 6000)
    val p = repo.snacks.first().single().purchase
    assertEquals(3, p.quantity); assertEquals(6000L, p.paise); assertEquals(at.toEpochMilli(), p.at)
  }

  @Test fun sameBarcode_reusesProduct() = runBlocking {
    repo.addSnack(Product(barcode = "123", name = "Chips"), 1, 2000)
    repo.addSnack(Product(barcode = "123", name = "Chips", sugar = 2.0), 3, 6000)
    val snacks = repo.snacks.first()
    assertEquals(1, snacks.map { it.product.id }.toSet().size)
    assertEquals(2.0, repo.findProduct("123")!!.sugar!!, 0.0)
  }
}
