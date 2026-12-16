package com.dideat.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

// Bumping version? Add a Migration plus a MigrationTestHelper test against app/schemas.
// Never use fallbackToDestructiveMigration: it deletes the user's history.
@Database(
  entities = [MealLog::class, OutsideItem::class, FoodName::class, Place::class, Product::class, SnackPurchase::class],
  version = 1,
  exportSchema = true,
)
abstract class Db : RoomDatabase() {
  abstract fun dao(): AppDao

  companion object {
    fun open(context: Context) = Room.databaseBuilder(context, Db::class.java, "dideat.db").build()
  }
}
