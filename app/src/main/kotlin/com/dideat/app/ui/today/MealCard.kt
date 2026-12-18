package com.dideat.app.ui.today

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dideat.app.domain.MealStatus
import com.dideat.app.domain.MealType
import com.dideat.app.domain.formatMoney
import com.dideat.app.ui.theme.color
import com.dideat.app.ui.theme.icon

@Composable
fun MealCard(
  type: MealType,
  entry: MealEntry,
  symbol: String,
  onStatus: (MealStatus) -> Unit,
  onOutside: () -> Unit,
  onClear: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticFeedback.current
  val status = entry.status
  OutlinedCard(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
  ) {
    Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(type.icon, contentDescription = null, tint = type.color, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
          Text(type.label, style = MaterialTheme.typography.titleMedium)
          Text(
            summary(entry, symbol),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
          )
        }
        // Same height whether or not the clear button shows, so the card doesn't jump.
        if (status != null) {
          IconButton(onClick = onClear) {
            Icon(Icons.Rounded.Close, contentDescription = "Clear ${type.label.lowercase()}")
          }
        } else Spacer(Modifier.size(48.dp))
      }
      Spacer(Modifier.size(8.dp))
      SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(end = 8.dp)) {
        MealStatus.entries.forEachIndexed { i, option ->
          SegmentedButton(
            selected = status == option,
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.Confirm)
              if (option == MealStatus.OUTSIDE) onOutside() else onStatus(option)
            },
            shape = SegmentedButtonDefaults.itemShape(i, MealStatus.entries.size),
            icon = { Icon(option.icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
            label = { Text(option.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.semantics { contentDescription = "${type.label}: ${option.label}" },
          )
        }
      }
    }
  }
}

private fun summary(entry: MealEntry, symbol: String): String = when (entry.status) {
  null -> "Not logged yet"
  MealStatus.HOME -> "Ate at home"
  MealStatus.SKIPPED -> "Skipped"
  MealStatus.OUTSIDE -> buildList {
    if (entry.items.isNotEmpty()) add(entry.items.joinToString { it.name } + " · " + formatMoney(entry.totalPaise, symbol))
    entry.place?.let { add("at $it") }
    if (isEmpty()) add("Ate outside")
  }.joinToString(" ")
}
