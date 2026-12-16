package com.dideat.app.ui.today

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dideat.app.domain.MealStatus
import com.dideat.app.domain.MealType
import com.dideat.app.domain.formatMoney
import com.dideat.app.ui.theme.LocalReduceMotion
import com.dideat.app.ui.theme.color
import com.dideat.app.ui.theme.icon
import com.dideat.app.ui.theme.onColor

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
  val reduce = LocalReduceMotion.current
  val status = entry.status
  val base = MaterialTheme.colorScheme.surfaceContainerLow
  val tint by animateColorAsState(
    if (status == null) base else status.color.copy(alpha = 0.16f).compositeOver(base),
    animationSpec = tween(if (reduce) 0 else 350), label = "tint",
  )
  val scale = remember { Animatable(1f) }
  // Bounce only when the status changes while on screen, not when cards first appear already logged.
  var shown by remember { mutableStateOf(status) }
  LaunchedEffect(status) {
    val changed = status != shown
    shown = status
    if (changed && !reduce && status != null) {
      scale.snapTo(0.96f)
      scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
    }
  }

  Surface(
    modifier = modifier.fillMaxWidth().graphicsLayer { scaleX = scale.value; scaleY = scale.value },
    shape = RoundedCornerShape(28.dp),
    color = tint,
  ) {
    Column(Modifier.padding(16.dp).animateContentSize()) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          Modifier.size(48.dp).clip(CircleShape).background(type.color.copy(alpha = 0.22f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(type.icon, contentDescription = null, tint = type.color, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
          Text(type.label, style = MaterialTheme.typography.titleLarge)
          Text(
            summary(entry, symbol),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
          )
        }
        if (status != null) {
          IconButton(onClick = onClear) {
            Icon(Icons.Rounded.Close, contentDescription = "Clear ${type.label.lowercase()}")
          }
        }
      }
      Spacer(Modifier.size(14.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MealStatus.entries.forEach { option ->
          StatusButton(
            type = type,
            option = option,
            selected = status == option,
            modifier = Modifier.weight(1f),
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.Confirm)
              if (option == MealStatus.OUTSIDE) onOutside() else onStatus(option)
            },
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

@Composable
private fun StatusButton(type: MealType, option: MealStatus, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
  val reduce = LocalReduceMotion.current
  val fill by animateColorAsState(
    if (selected) option.color else MaterialTheme.colorScheme.surfaceContainerHighest,
    animationSpec = tween(if (reduce) 0 else 250), label = "fill",
  )
  val content = if (selected) option.color.onColor() else MaterialTheme.colorScheme.onSurface
  Surface(
    onClick = onClick,
    modifier = modifier
      .heightIn(min = 52.dp)
      .semantics {
        contentDescription = "${type.label}: ${option.label}"
        this.selected = selected
      },
    shape = RoundedCornerShape(18.dp),
    color = fill,
    contentColor = content,
  ) {
    Column(
      Modifier.padding(vertical = 8.dp).clearAndSetSemantics { },
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Icon(option.icon, contentDescription = null, modifier = Modifier.size(20.dp))
      Text(option.label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
  }
}
