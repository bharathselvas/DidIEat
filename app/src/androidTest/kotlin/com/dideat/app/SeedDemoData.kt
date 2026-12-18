package com.dideat.app

import androidx.test.platform.app.InstrumentationRegistry
import com.dideat.app.data.ItemDraft
import com.dideat.app.data.Product
import com.dideat.app.domain.MealStatus
import com.dideat.app.domain.MealType
import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Not a test: fills the installed app's real database with ~13 months of plausible data for screenshots.
 * Skipped unless run with `-e seed true`, so normal test runs never touch it.
 */
class SeedDemoData {
  @Test fun seed() = runBlocking {
    assumeTrue(InstrumentationRegistry.getArguments().getString("seed") == "true")
    val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as App
    val repo = app.repository
    repo.wipe()
    val rnd = Random(7)
    val today = LocalDate.now()
    val dishes = listOf("Masala dosa" to 8000L, "Filter coffee" to 3000L, "Veg thali" to 15000L, "Chicken biryani" to 22000L, "Paneer roll" to 12000L, "Idli vada" to 6000L)
    val places = listOf("Saravana Bhavan", "Meghana Foods", "Office canteen", "Rolls Corner")
    val snacks = listOf(
      Product(barcode = "8901491101837", name = "Classic salted chips", brand = "Crunchy", packSizeG = 52.0, sugar = 0.5, kcal = 544.0, fat = 33.0, salt = 1.3),
      Product(barcode = "7622201693053", name = "Milk chocolate", brand = "Cocoa Co", packSizeG = 50.0, sugar = 56.0, kcal = 534.0, fat = 30.0, salt = 0.2),
      Product(barcode = "8901719110016", name = "Glucose biscuits", brand = "Morning", packSizeG = 70.0, sugar = 25.0, kcal = 454.0, fat = 12.5, salt = 0.6),
      Product(name = "Samosa", packSizeG = 90.0, sugar = 2.0, kcal = 262.0),
    )
    for (back in 400 downTo 1) {
      val day = today.minusDays(back.toLong())
      if (rnd.nextInt(14) == 0) continue // a forgotten day
      repo.setMeal(day, MealType.BREAKFAST, if (rnd.nextInt(10) < 3) MealStatus.SKIPPED else MealStatus.HOME)
      if (rnd.nextInt(10) < 4) {
        val n = 1 + rnd.nextInt(2)
        val items = List(n) { dishes[rnd.nextInt(dishes.size)] }.distinctBy { it.first }.map { ItemDraft(it.first, it.second) }
        repo.setMeal(day, MealType.LUNCH, MealStatus.OUTSIDE, items, places[rnd.nextInt(places.size)])
      } else {
        repo.setMeal(day, MealType.LUNCH, if (rnd.nextInt(10) == 0) MealStatus.SKIPPED else MealStatus.HOME)
      }
      if (rnd.nextInt(12) != 0) {
        val dinnerOut = rnd.nextInt(8) == 0
        if (dinnerOut) repo.setMeal(day, MealType.DINNER, MealStatus.OUTSIDE, listOf(ItemDraft("Chicken biryani", 22000)), "Meghana Foods")
        else repo.setMeal(day, MealType.DINNER, if (rnd.nextInt(10) == 0) MealStatus.SKIPPED else MealStatus.HOME)
      }
      if (rnd.nextInt(3) == 0) {
        val p = snacks[rnd.nextInt(snacks.size)]
        val qty = 1 + rnd.nextInt(2)
        val price = when (p.name) { "Milk chocolate" -> 4000L; "Samosa" -> 2000L; else -> 2000L } * qty
        repo.addSnack(p, qty, price, day.atTime(17, 0).atZone(ZoneId.systemDefault()).toInstant())
      }
    }
    repo.setMeal(today, MealType.BREAKFAST, MealStatus.HOME)
    repo.addSnack(snacks[1], 1, 4000, java.time.Instant.now())
    app.settings.setSugarLimit(175)
    app.settings.setBudget(450000)
  }

  /** Fires the dinner reminder now (`-e remind true`), to check the notification and its actions by hand. */
  @Test fun fireDinnerReminder() {
    assumeTrue(InstrumentationRegistry.getArguments().getString("remind") == "true")
    val context = InstrumentationRegistry.getInstrumentation().targetContext
    context.sendBroadcast(
      android.content.Intent(context, com.dideat.app.reminder.ReminderReceiver::class.java).putExtra("type", "DINNER"),
    )
    Thread.sleep(3_000)
  }
}
