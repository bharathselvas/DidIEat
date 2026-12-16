package com.dideat.app.ui.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.first
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dideat.app.data.SnackRow
import com.dideat.app.domain.MealType
import com.dideat.app.domain.formatMoney
import com.dideat.app.domain.greeting
import com.dideat.app.domain.sugarLevel
import com.dideat.app.domain.totals
import com.dideat.app.ui.snack.SnackSheet
import kotlin.math.roundToLong
import com.dideat.app.reminder.OutsideRequest
import com.dideat.app.ui.SectionTitle
import com.dideat.app.ui.dayLabel
import com.dideat.app.ui.theme.LocalPalette
import com.dideat.app.ui.theme.LocalReduceMotion
import com.dideat.app.ui.theme.color
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

@Composable
fun TodayScreen(
  vm: TodayViewModel,
  padding: PaddingValues,
  onAddSnack: () -> Unit,
  outsideRequest: OutsideRequest? = null,
  onOutsideHandled: () -> Unit = {},
) {
  val state by vm.state.collectAsStateWithLifecycle()
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshToday() }
  var sheetFor by remember { mutableStateOf<MealType?>(null) }
  var picking by remember { mutableStateOf(false) }
  var openSnack by remember { mutableStateOf<Long?>(null) }

  LaunchedEffect(outsideRequest) {
    if (outsideRequest != null) {
      vm.select(outsideRequest.date)
      sheetFor = outsideRequest.type
      onOutsideHandled()
    }
  }

  val list = rememberLazyListState()
  // Hoisted so the strip keeps its scroll position when its lazy item is recomposed (e.g. keyboard resize).
  val strip = rememberLazyListState(initialFirstVisibleItemIndex = 29)
  // The FAB would cover the last snack's delete button, so it only shows while the Snacks header (with its own Add) is off-screen.
  val showFab by remember { derivedStateOf { list.layoutInfo.visibleItemsInfo.none { it.key == "snacks" } } }

  Box(Modifier.fillMaxSize()) {
    LazyColumn(
      Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
      state = list,
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = padding.calculateBottomPadding() + 96.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item(key = "header") { Header(state) }
      item(key = "strip") { DateStrip(state, strip, settled = sheetFor == null && !picking, onSelect = vm::select, onPick = { picking = true }) }
      MealType.entries.forEach { type ->
        item(key = type.name) {
          MealCard(
            type = type,
            entry = state.meals.getValue(type),
            symbol = state.symbol,
            onStatus = { vm.set(type, it) },
            onOutside = { sheetFor = type },
            onClear = { vm.clear(type) },
          )
        }
      }
      item(key = "snacks") { SnackList(state.snacks, state.symbol, onAdd = onAddSnack, onOpen = { openSnack = it.purchase.id }) }
    }

    AnimatedVisibility(
      visible = showFab,
      enter = scaleIn() + fadeIn(),
      exit = scaleOut() + fadeOut(),
      modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = padding.calculateBottomPadding() + 16.dp),
    ) {
      ExtendedFloatingActionButton(
        onClick = onAddSnack,
        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
        text = { Text("Snack") },
      )
    }
  }

  sheetFor?.let { type ->
    val date = state.date
    OutsideSheet(
      date = date,
      today = state.today,
      type = type,
      initial = state.meals.getValue(type),
      foodNames = state.foodNames,
      places = state.places,
      symbol = state.symbol,
      onDismiss = { sheetFor = null },
      onSave = { items, place ->
        vm.saveOutside(date, type, items, place)
        sheetFor = null
      },
    )
  }

  // Looked up by id so the sheet closes by itself once the snack is deleted.
  state.snacks.find { it.purchase.id == openSnack }?.let { row ->
    SnackSheet(
      row = row,
      symbol = state.symbol,
      onDismiss = { openSnack = null },
      onSave = { qty, paise -> vm.updateSnack(row.purchase.id, qty, paise); openSnack = null },
      onDelete = { vm.deleteSnack(row.purchase.id); openSnack = null },
    )
  }

  if (picking) PastDatePicker(state.date, state.today, onPick = { vm.select(it); picking = false }, onDismiss = { picking = false })
}

@Composable
private fun Header(state: TodayState) {
  val isToday = state.date == state.today
  val (hello, nudge) = greeting(LocalTime.now(), state.meals.filterValues { it.status != null }.keys)
  Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
      Text(
        if (isToday) hello else dayLabel(state.date, state.today),
        style = MaterialTheme.typography.headlineLarge,
      )
      Text(
        when {
          !state.loaded -> " "
          isToday -> nudge
          else -> "Fill in this day. Unlogged meals never count as skipped."
        },
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Spacer(Modifier.width(12.dp))
    ProgressRing(state.loggedCount)
  }
}

@Composable
fun ProgressRing(count: Int, modifier: Modifier = Modifier) {
  val reduce = LocalReduceMotion.current
  val sweep by animateFloatAsState(count / 3f, tween(if (reduce) 0 else 600), label = "ring")
  val track = MaterialTheme.colorScheme.surfaceContainerHighest
  val fill = if (count == 3) LocalPalette.current.home else MaterialTheme.colorScheme.primary
  Box(
    modifier.size(84.dp).semantics(mergeDescendants = true) { contentDescription = "$count of 3 meals logged" },
    contentAlignment = Alignment.Center,
  ) {
    Canvas(Modifier.fillMaxSize()) {
      val stroke = 10.dp.toPx()
      val inset = stroke / 2
      val arcSize = Size(size.width - stroke, size.height - stroke)
      drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(stroke))
      if (sweep > 0f) {
        drawArc(fill, -90f, 360f * sweep, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
      }
    }
    Text("$count/3", style = MaterialTheme.typography.titleLarge)
  }
}

private val WEEKDAY = DateTimeFormatter.ofPattern("EEE")

@Composable
private fun DateStrip(state: TodayState, list: LazyListState, settled: Boolean, onSelect: (LocalDate) -> Unit, onPick: () -> Unit) {
  val days = remember(state.today) { (29 downTo 0).map { state.today.minusDays(it.toLong()) } }
  val chipPx = with(LocalDensity.current) { 52.dp.roundToPx() }
  // Also re-checked when a sheet closes: keyboard focus moves can scroll the strip while it is covered.
  LaunchedEffect(state.date, settled) {
    val i = days.indexOf(state.date)
    if (i < 0 || !settled) return@LaunchedEffect
    snapshotFlow { list.layoutInfo.viewportEndOffset }.first { it > 0 }
    val info = list.layoutInfo
    val shown = info.visibleItemsInfo.find { it.index == i }
    val fully = shown != null && shown.offset >= info.viewportStartOffset && shown.offset + shown.size <= info.viewportEndOffset
    // Bring the chip in at the right edge so the days before it stay in view.
    if (!fully) list.animateScrollToItem(i, -(info.viewportEndOffset - info.viewportStartOffset - chipPx))
  }
  Row(verticalAlignment = Alignment.CenterVertically) {
    LazyRow(Modifier.weight(1f), state = list, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      items(days, key = { it.toEpochDay() }) { day ->
        val selected = day == state.date
        val logged = state.loggedPerDay[day] ?: 0
        Surface(
          onClick = { onSelect(day) },
          shape = RoundedCornerShape(18.dp),
          color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
          contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.width(52.dp).semantics {
            contentDescription = "${dayLabel(day, state.today)}, $logged of 3 logged"
            this.selected = selected
          },
        ) {
          Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(day.format(WEEKDAY), style = MaterialTheme.typography.labelMedium)
            Text(day.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 2.dp)) {
              repeat(3) { i ->
                Box(
                  Modifier.size(5.dp).clip(CircleShape).background(
                    if (i < logged) (if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                    else (if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.3f) else MaterialTheme.colorScheme.outlineVariant),
                  ),
                )
              }
            }
          }
        }
      }
    }
    IconButton(onClick = onPick) { Icon(Icons.Rounded.CalendarMonth, contentDescription = "Pick an earlier date") }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PastDatePicker(current: LocalDate, today: LocalDate, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
  val todayMillis = today.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
  val picker = rememberDatePickerState(
    initialSelectedDateMillis = current.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
    yearRange = (today.year - 5)..today.year,
    selectableDates = object : SelectableDates {
      override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis
      override fun isSelectableYear(year: Int) = year <= today.year
    },
  )
  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton(onClick = {
        picker.selectedDateMillis?.let { onPick(LocalDate.ofEpochDay(Math.floorDiv(it, 86_400_000L))) } ?: onDismiss()
      }) { Text("Open day") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  ) { DatePicker(picker) }
}

@Composable
private fun SnackList(snacks: List<SnackRow>, symbol: String, onAdd: () -> Unit, onOpen: (SnackRow) -> Unit) {
  val palette = LocalPalette.current
  val summary = if (snacks.isEmpty()) "None logged yet." else {
    val count = snacks.sumOf { it.purchase.quantity }
    val sugar = totals(snacks).sugarG.roundToLong()
    buildList {
      add("$count bought · ${formatMoney(snacks.sumOf { it.purchase.paise }, symbol)}")
      if (sugar > 0) add("$sugar g sugar")
    }.joinToString(" · ")
  }
  Column(Modifier.padding(top = 8.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      SectionTitle("Snacks", Modifier.weight(1f), subtitle = summary)
      FilledTonalButton(onClick = onAdd, modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text("Add snack")
      }
    }
    Spacer(Modifier.height(8.dp))
    snacks.forEach { row ->
      val level = sugarLevel(row.product.sugar)
      Surface(
        onClick = { onOpen(row) },
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
      ) {
        Row(Modifier.padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
          Box(Modifier.size(40.dp).clip(CircleShape).background(palette.snack.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Cookie, contentDescription = null, tint = palette.snack)
          }
          Spacer(Modifier.width(12.dp))
          Column(Modifier.weight(1f)) {
            Text(row.product.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
              "×${row.purchase.quantity} · ${formatMoney(row.purchase.paise, symbol)}",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (level != null) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(level.color))
            Spacer(Modifier.width(8.dp))
          }
          Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }
  }
}
