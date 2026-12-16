package com.dideat.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dideat.app.app
import com.dideat.app.data.Repository
import com.dideat.app.data.Settings
import com.dideat.app.domain.MealStatus
import com.dideat.app.domain.MealType
import com.dideat.app.domain.date
import com.dideat.app.domain.formatMoney
import com.dideat.app.ui.dayLabel
import com.dideat.app.ui.theme.LocalPalette
import com.dideat.app.ui.theme.color
import com.dideat.app.ui.theme.icon
import com.dideat.app.ui.theme.onColor
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class DayRow(
  val date: LocalDate,
  val meals: Map<MealType, MealStatus>,
  val spentPaise: Long,
  val snacks: Int,
)

data class HistoryState(val loaded: Boolean, val days: List<DayRow>, val symbol: String, val today: LocalDate)

class HistoryViewModel(repo: Repository, settings: Flow<Settings>) : ViewModel() {
  val state = combine(repo.logs, repo.items, repo.snacks, settings) { logs, items, snacks, s ->
    val logsByDay = logs.groupBy { LocalDate.ofEpochDay(it.date) }
    val itemsByDay = items.groupBy { LocalDate.ofEpochDay(it.date) }
    val snacksByDay = snacks.groupBy { it.date() }
    val days = (logsByDay.keys + snacksByDay.keys).sortedDescending().map { d ->
      DayRow(
        date = d,
        meals = logsByDay[d].orEmpty().associate { it.type to it.status },
        spentPaise = itemsByDay[d].orEmpty().sumOf { it.paise } + snacksByDay[d].orEmpty().sumOf { it.purchase.paise },
        snacks = snacksByDay[d].orEmpty().sumOf { it.purchase.quantity },
      )
    }
    HistoryState(true, days, s.symbol, LocalDate.now())
  }.flowOn(Dispatchers.Default)
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryState(false, emptyList(), "₹", LocalDate.now()))
}

private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy")

@Composable
fun HistoryScreen(padding: PaddingValues, onOpenDay: (LocalDate) -> Unit) {
  val app = LocalContext.current.app
  val vm: HistoryViewModel = viewModel { HistoryViewModel(app.repository, app.settings.flow) }
  val s by vm.state.collectAsStateWithLifecycle()

  LazyColumn(
    Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = padding.calculateBottomPadding() + 24.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    item { Text("History", style = MaterialTheme.typography.headlineLarge) }
    item {
      Text(
        "Tap a day to change it.",
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    if (s.loaded && s.days.isEmpty()) {
      item { EmptyHistory() }
    }
    s.days.groupBy { YearMonth.from(it.date) }.forEach { (month, days) ->
      item(key = "m$month") {
        Text(
          month.format(MONTH),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
        )
      }
      items(days, key = { it.date.toEpochDay() }) { day -> DayItem(day, s, onClick = { onOpenDay(day.date) }) }
    }
  }
}

@Composable
private fun DayItem(day: DayRow, s: HistoryState, onClick: () -> Unit) {
  val palette = LocalPalette.current
  val label = dayLabel(day.date, s.today)
  val spoken = MealType.entries.joinToString { "${it.label} ${day.meals[it]?.label ?: "not logged"}" }
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = "$label. $spoken" },
  ) {
    Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text(label, style = MaterialTheme.typography.titleMedium)
        val extra = buildList {
          if (day.spentPaise > 0) add(formatMoney(day.spentPaise, s.symbol) + " spent")
          if (day.snacks > 0) add("${day.snacks} snack" + if (day.snacks > 1) "s" else "")
        }
        if (extra.isNotEmpty()) {
          Text(extra.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        MealType.entries.forEach { type ->
          val status = day.meals[type]
          Box(
            Modifier
              .size(32.dp)
              .clip(CircleShape)
              .background(if (status == null) palette.notLogged.copy(alpha = 0.5f) else status.color)
              .then(if (status == null) Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              type.icon, contentDescription = null, modifier = Modifier.size(16.dp),
              tint = if (status == null) MaterialTheme.colorScheme.onSurfaceVariant else status.color.onColor(),
            )
          }
        }
      }
      Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun EmptyHistory() {
  Column(
    Modifier.fillMaxWidth().padding(top = 64.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(Icons.AutoMirrored.Rounded.EventNote, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.size(12.dp))
    Text("Nothing logged yet", style = MaterialTheme.typography.titleLarge)
    Text(
      "Days you log on the Today tab show up here.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
    )
  }
}
