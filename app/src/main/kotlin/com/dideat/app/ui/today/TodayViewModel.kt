package com.dideat.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.dideat.app.data.ItemDraft
import com.dideat.app.data.OutsideItem
import com.dideat.app.data.Repository
import com.dideat.app.data.Settings
import com.dideat.app.data.SnackRow
import com.dideat.app.domain.MealStatus
import com.dideat.app.domain.MealType
import com.dideat.app.domain.date
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MealEntry(val status: MealStatus?, val place: String?, val items: List<OutsideItem>) {
  val totalPaise get() = items.sumOf { it.paise }
}

data class TodayState(
  val date: LocalDate,
  val today: LocalDate,
  val meals: Map<MealType, MealEntry>,
  val snacks: List<SnackRow>,
  val symbol: String,
  /** Logged-meal count per day for the date strip; absent = nothing logged. */
  val loggedPerDay: Map<LocalDate, Int>,
  val foodNames: List<String>,
  val places: List<String>,
  val loaded: Boolean,
) {
  val loggedCount get() = meals.values.count { it.status != null }
}

class TodayViewModel(
  private val repo: Repository,
  settings: Flow<Settings>,
  private val clock: () -> LocalDate = LocalDate::now,
) : ViewModel() {
  private val today = MutableStateFlow(clock())
  private val selected = MutableStateFlow(today.value)
  val selectedDate: StateFlow<LocalDate> = selected.asStateFlow()

  private val empty = MealType.entries.associateWith { MealEntry(null, null, emptyList()) }

  private val base = combine(today, selected, repo.logs, repo.items, repo.snacks) { today, date, logs, items, snacks ->
    val day = date.toEpochDay()
    val meals = MealType.entries.associateWith { type ->
      val log = logs.find { it.date == day && it.type == type }
      MealEntry(log?.status, log?.place, items.filter { it.date == day && it.type == type })
    }
    val perDay = logs.groupBy { LocalDate.ofEpochDay(it.date) }.mapValues { it.value.size }
    TodayState(date, today, meals, snacks.filter { it.date() == date }, "₹", perDay, emptyList(), emptyList(), true)
  }

  val state: StateFlow<TodayState> = combine(base, settings, repo.foodNames, repo.places) { s, settings, foods, places ->
    s.copy(symbol = settings.symbol, foodNames = foods, places = places)
  }.stateIn(
    viewModelScope, SharingStarted.WhileSubscribed(5_000),
    TodayState(selected.value, today.value, empty, emptyList(), "₹", emptyMap(), emptyList(), emptyList(), false),
  )

  fun select(date: LocalDate) {
    if (!date.isAfter(today.value)) selected.value = date
  }

  fun selectToday() {
    refreshToday()
    selected.value = today.value
  }

  /** Called on resume: if the day rolled over while we were away, follow it. */
  fun refreshToday() {
    val now = clock()
    val old = today.value
    if (now == old) return
    today.value = now
    if (selected.value == old || selected.value.isAfter(now)) selected.value = now
  }

  fun set(type: MealType, status: MealStatus) = viewModelScope.launch { repo.setMeal(selected.value, type, status) }

  fun clear(type: MealType) = viewModelScope.launch { repo.clearMeal(selected.value, type) }

  fun saveOutside(date: LocalDate, type: MealType, items: List<ItemDraft>, place: String?) =
    viewModelScope.launch { repo.setMeal(date, type, MealStatus.OUTSIDE, items, place) }

  fun deleteSnack(id: Long) = viewModelScope.launch { repo.deleteSnack(id) }

  fun updateSnack(id: Long, quantity: Int, paise: Long) = viewModelScope.launch { repo.updateSnack(id, quantity, paise) }
}
