package com.dideat.app

import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.dideat.app.data.*
import com.dideat.app.domain.MealStatus
import com.dideat.app.domain.MealType
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Test

class BackupTest {
  private val db = Room.inMemoryDatabaseBuilder(
    InstrumentationRegistry.getInstrumentation().targetContext, Db::class.java,
  ).build()
  private val repo = Repository(db)

  @After fun close() = db.close()

  private suspend fun seed() {
    repo.setMeal(LocalDate.of(2026, 3, 1), MealType.LUNCH, MealStatus.OUTSIDE, listOf(ItemDraft("Dosa", 6000)), "A")
    repo.addSnack(Product(barcode = "1", name = "Chips"), 2, 4000)
  }

  @Test fun exportWipeImportRestores() = runBlocking {
    seed()
    val json = repo.exportJson(null)
    repo.wipe()
    assertTrue(repo.logs.first().isEmpty())
    repo.importJson(json)
    assertEquals("Dosa", repo.items.first().single().name)
    assertEquals("Chips", repo.snacks.first().single().product.name)
    assertEquals(listOf("A"), repo.places.first())
  }

  @Test fun corruptImportLeavesDataAlone() = runBlocking {
    seed()
    for (bad in listOf("not json", "{}", """{"version":99,"logs":[]}""")) {
      assertTrue(bad, runCatching { repo.importJson(bad) }.isFailure)
    }
    assertEquals(1, repo.logs.first().size)
  }

  @Test fun exportIncludesSettings() = runBlocking {
    seed()
    val settings = Settings(symbol = "$", sugarLimitG = 120, budgetPaise = 400000).toBackup()
    assertEquals(settings, repo.importJson(repo.exportJson(settings)))
    assertEquals("Dosa", repo.items.first().single().name)
  }

  @Test fun v1ImportKeepsSettings() = runBlocking {
    seed()
    val v1 = """{"version":1,"logs":[],"items":[],"foods":[],"places":[],"products":[],"snacks":[]}"""
    assertNull(repo.importJson(v1))
    assertTrue(repo.items.first().isEmpty())
  }
}
