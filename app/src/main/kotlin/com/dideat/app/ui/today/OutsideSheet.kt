package com.dideat.app.ui.today

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dideat.app.data.ItemDraft
import com.dideat.app.domain.MealType
import com.dideat.app.domain.formatMoney
import com.dideat.app.domain.parsePaise
import com.dideat.app.domain.plainAmount
import com.dideat.app.ui.dayLabel
import java.time.LocalDate

private class ItemRow(name: String = "", price: String = "") {
  var name by mutableStateOf(name)
  var price by mutableStateOf(price)
  val priceFocus = FocusRequester()
  val blank get() = name.isBlank() && price.isBlank()
  val paise get() = parsePaise(price)
  val valid get() = blank || (name.isNotBlank() && paise != null)
}

/** Suggestions that start with or contain [query], best matches first, excluding an exact match. */
internal fun suggest(all: List<String>, query: String, limit: Int = 6): List<String> {
  val q = query.trim().lowercase()
  if (q.isEmpty()) return all.take(limit)
  return all.filter { it.lowercase() != q && it.lowercase().contains(q) }
    .sortedBy { if (it.lowercase().startsWith(q)) 0 else 1 }
    .take(limit)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OutsideSheet(
  date: LocalDate,
  today: LocalDate,
  type: MealType,
  initial: MealEntry,
  foodNames: List<String>,
  places: List<String>,
  symbol: String,
  onDismiss: () -> Unit,
  onSave: (List<ItemDraft>, String?) -> Unit,
) {
  val rows = remember {
    mutableStateListOf<ItemRow>().apply {
      initial.items.forEach { add(ItemRow(it.name, plainAmount(it.paise))) }
      if (isEmpty()) add(ItemRow())
    }
  }
  var place by remember { mutableStateOf(initial.place.orEmpty()) }
  var focused by remember { mutableIntStateOf(-1) }
  var placeFocused by remember { mutableStateOf(false) }
  val firstField = remember { FocusRequester() }
  val focusManager = LocalFocusManager.current
  // A fresh outside meal starts typing straight away; editing an existing one doesn't pop the keyboard.
  LaunchedEffect(Unit) { if (initial.items.isEmpty()) runCatching { firstField.requestFocus() } }
  val canSave = rows.all { it.valid }
  val total = rows.sumOf { it.paise ?: 0L }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
    Column(
      Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .imePadding()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp)
        .padding(bottom = 16.dp),
    ) {
      Text("${type.label} outside", style = MaterialTheme.typography.headlineSmall)
      Text(
        dayLabel(date, today) + " · what did you have?",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(16.dp))

      rows.forEachIndexed { i, row ->
        Row(verticalAlignment = Alignment.Top) {
          OutlinedTextField(
            value = row.name,
            onValueChange = { row.name = it },
            label = { Text("Item") },
            singleLine = true,
            isError = row.name.isBlank() && row.paise != null,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            modifier = Modifier.weight(1.5f).testTag("item-name-$i")
              .then(if (i == 0) Modifier.focusRequester(firstField) else Modifier)
              .onFocusChanged { if (it.isFocused) focused = i },
          )
          Spacer(Modifier.padding(4.dp))
          OutlinedTextField(
            value = row.price,
            onValueChange = { row.price = it },
            label = { Text("Price") },
            prefix = { Text(symbol) },
            singleLine = true,
            isError = row.price.isNotBlank() && row.paise == null,
            supportingText = if (row.price.isNotBlank() && row.paise == null) ({ Text("e.g. 60 or 12.50") }) else null,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            modifier = Modifier.weight(1f).testTag("item-price-$i").focusRequester(row.priceFocus),
          )
          if (rows.size > 1) {
            IconButton(onClick = { rows.removeAt(i); focused = -1 }, modifier = Modifier.padding(top = 8.dp)) {
              Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = "Remove item ${i + 1}")
            }
          }
        }
        val chips = if (focused == i) suggest(foodNames, row.name) else emptyList()
        AnimatedVisibility(chips.isNotEmpty()) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            chips.forEach { name ->
              SuggestionChip(
                // Move focus first: removing a focused chip would send focus to the screen behind the sheet.
                onClick = { runCatching { row.priceFocus.requestFocus() }; row.name = name },
                label = { Text(name) },
              )
            }
          }
        }
        Spacer(Modifier.height(8.dp))
      }

      TextButton(onClick = { rows.add(ItemRow()) }, modifier = Modifier.heightIn(min = 48.dp)) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Spacer(Modifier.padding(4.dp))
        Text("Add item")
      }

      Spacer(Modifier.height(8.dp))
      OutlinedTextField(
        value = place,
        onValueChange = { place = it },
        label = { Text("Place (optional)") },
        leadingIcon = { Icon(Icons.Rounded.Place, contentDescription = null) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().testTag("place").onFocusChanged { placeFocused = it.isFocused },
      )
      val placeChips = if (placeFocused) suggest(places, place) else emptyList()
      AnimatedVisibility(placeChips.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          placeChips.forEach { name -> SuggestionChip(onClick = { focusManager.clearFocus(); place = name }, label = { Text(name) }) }
        }
      }

      Spacer(Modifier.height(20.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Total ${formatMoney(total, symbol)}", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
        Button(
          onClick = {
            onSave(rows.filterNot { it.blank }.map { ItemDraft(it.name, it.paise!!) }, place.ifBlank { null })
          },
          enabled = canSave,
          modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Save") }
      }
      if (!canSave) {
        Text(
          "Each item needs a name and a price.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
