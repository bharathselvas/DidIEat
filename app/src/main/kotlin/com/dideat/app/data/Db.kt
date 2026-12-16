package com.dideat.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [MealLog::class, OutsideItem::class, FoodName::class, Place::class, Product::class, SnackPurchase::class],
  version = 1,
  exportSchema = false,
)
abstract class Db : RoomDatabase() {
  abstract fun dao(): AppDao

  companion object {
    fun open(context: Context) = Room.databaseBuilder(context, Db::class.java, "dideat.db").build()
  }
}
