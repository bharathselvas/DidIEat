package com.dideat.app.ui.insights

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.dideat.app.domain.Period
import com.dideat.app.domain.weekStart
import com.dideat.app.ui.ArrowSwitcher
import java.time.Instant
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.ZoneOffset
import java.time.format.TextStyle
import java.util.Locale

/**
 * Lets the user jump straight to any week, month or year between the first log and [today].
 * Calls [onPick] with the chosen period; nothing for All time, which has no choices.
 */
@Composable
fun PeriodPicker(current: Period, firstData: LocalDate?, today: LocalDate, onPick: (Period) -> Unit, onDismiss: () -> Unit) {
  val earliest = firstData?.takeIf { it.isBefore(today) } ?: today
  when (current) {
    is Period.Week -> WeekPicker(current, earliest, today, onPick, onDismiss)
    is Period.Month -> MonthPicker(current, earliest, today, onPick, onDismiss)
    is Period.Year -> YearPicker(current, earliest, today, onPick, onDismiss)
    Period.All -> {} // All time has nothing to choose; the caller never opens the picker for it.
  }
}

// The date picker works in UTC midnight millis, whatever the device's zone.
private fun LocalDate.utcMillis() = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.utcDate() = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeekPicker(current: Period.Week, earliest: LocalDate, today: LocalDate, onPick: (Period) -> Unit, onDismiss: () -> Unit) {
  val state = rememberDatePickerState(
    initialSelectedDateMillis = minOf(current.start, today).utcMillis(),
    yearRange = earliest.year..today.year,
    selectableDates = object : SelectableDates {
      override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis.utcDate().let { !it.isBefore(earliest) && !it.isAfter(today) }
      override fun isSelectableYear(year: Int) = year in earliest.year..today.year
    },
  )
  DatePickerDialog(
    onDismissRequest = onDismiss,
    confirmButton = {
      TextButton(
        onClick = { state.selectedDateMillis?.let { onPick(Period.Week(it.utcDate().weekStart())) }; onDismiss() },
        enabled = state.selectedDateMillis != null,
      ) { Text("Show week") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  ) {
    DatePicker(
      state,
      title = { Text("Pick any day of the week", Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)) },
    )
  }
}

@Composable
private fun MonthPicker(current: Period.Month, earliest: LocalDate, today: LocalDate, onPick: (Period) -> Unit, onDismiss: () -> Unit) {
  var year by remember { mutableIntStateOf(current.month.year) }
  val first = YearMonth.from(earliest)
  val last = YearMonth.from(today)
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Choose a month") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ArrowSwitcher(
          label = year.toString(),
          noun = "year",
          canBack = year > first.year,
          canForward = year < last.year,
          onBack = { year-- },
          onForward = { year++ },
        )
        Month.entries.chunked(3).forEach { row ->
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { m ->
              val ym = YearMonth.of(year, m)
              val name = m.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)
              val pick = { onPick(Period.Month(ym)); onDismiss() }
              val mod = Modifier.weight(1f).heightIn(min = 48.dp).testTag("month-$ym")
              val enabled = ym in first..last
              if (ym == current.month) Button(onClick = pick, modifier = mod) { Text(name, maxLines = 1) }
              else OutlinedButton(onClick = pick, enabled = enabled, modifier = mod) { Text(name, maxLines = 1) }
            }
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
private fun YearPicker(current: Period.Year, earliest: LocalDate, today: LocalDate, onPick: (Period) -> Unit, onDismiss: () -> Unit) {
  val years = (today.year downTo earliest.year).toList()
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Choose a year") },
    text = {
      LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(years) { y ->
          val pick = { onPick(Period.Year(y)); onDismiss() }
          val mod = Modifier.fillMaxWidth().heightIn(min = 48.dp)
          if (y == current.year) Button(onClick = pick, modifier = mod) { Text(y.toString()) }
          else OutlinedButton(onClick = pick, modifier = mod) { Text(y.toString()) }
        }
      }
    },
    confirmButton = {},
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}
