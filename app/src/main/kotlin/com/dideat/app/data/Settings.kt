package com.dideat.app.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.dideat.app.domain.MealType
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Reminder(val enabled: Boolean, val time: LocalTime)

data class Settings(
  val reminders: Map<MealType, Reminder> = MealType.entries.associateWith { Reminder(true, defaultTime(it)) },
  val symbol: String = "₹",
  /** Grams of sugar per week; 0 means no limit. */
  val sugarLimitG: Int = 0,
  /** Monthly food budget (outside meals and snacks together); 0 means none. */
  val budgetPaise: Long = 0,
)

private fun defaultTime(type: MealType) = when (type) {
  MealType.BREAKFAST -> LocalTime.of(10, 0)
  MealType.LUNCH -> LocalTime.of(15, 0)
  MealType.DINNER -> LocalTime.of(22, 0)
}

private val Context.store by preferencesDataStore("settings")
private fun onKey(t: MealType) = booleanPreferencesKey("${t.name}_on")
private fun minuteKey(t: MealType) = intPreferencesKey("${t.name}_minute")
private val SYMBOL = stringPreferencesKey("symbol")
private val SUGAR = intPreferencesKey("sugar_limit")
private val BUDGET = longPreferencesKey("budget_paise")

fun Settings.toBackup() = BackupSettings(
  reminders = reminders.mapValues { (_, r) -> BackupReminder(r.enabled, r.time.hour * 60 + r.time.minute) },
  symbol = symbol,
  sugarLimitG = sugarLimitG,
  budgetPaise = budgetPaise,
)

/** Meals missing from an older file keep their default reminder. */
fun BackupSettings.toSettings(): Settings {
  val base = Settings()
  return base.copy(
    reminders = base.reminders.mapValues { (t, d) ->
      reminders[t]?.let { Reminder(it.enabled, LocalTime.of(it.minuteOfDay / 60 % 24, it.minuteOfDay % 60)) } ?: d
    },
    symbol = symbol,
    sugarLimitG = sugarLimitG,
    budgetPaise = budgetPaise,
  )
}

class SettingsStore(private val context: Context) {
  val flow: Flow<Settings> = context.store.data.map { p ->
    val base = Settings()
    Settings(
      reminders = base.reminders.mapValues { (t, d) ->
        Reminder(p[onKey(t)] ?: d.enabled, p[minuteKey(t)]?.let { LocalTime.of(it / 60, it % 60) } ?: d.time)
      },
      symbol = p[SYMBOL] ?: base.symbol,
      sugarLimitG = p[SUGAR] ?: 0,
      budgetPaise = p[BUDGET] ?: 0,
    )
  }

  suspend fun setReminder(type: MealType, reminder: Reminder) {
    context.store.edit {
      it[onKey(type)] = reminder.enabled
      it[minuteKey(type)] = reminder.time.hour * 60 + reminder.time.minute
    }
  }

  suspend fun setSymbol(symbol: String) { context.store.edit { it[SYMBOL] = symbol } }

  suspend fun setSugarLimit(grams: Int) { context.store.edit { it[SUGAR] = grams } }

  suspend fun setBudget(paise: Long) { context.store.edit { it[BUDGET] = paise } }

  /** Applies restored settings in one write. */
  suspend fun restore(backup: BackupSettings) {
    val s = backup.toSettings()
    context.store.edit { p ->
      s.reminders.forEach { (t, r) ->
        p[onKey(t)] = r.enabled
        p[minuteKey(t)] = r.time.hour * 60 + r.time.minute
      }
      p[SYMBOL] = s.symbol
      p[SUGAR] = s.sugarLimitG
      p[BUDGET] = s.budgetPaise
    }
  }
}
