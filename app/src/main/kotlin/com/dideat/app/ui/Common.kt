package com.dideat.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dideat.app.domain.Delta
import com.dideat.app.ui.theme.LocalPalette
import com.dideat.app.ui.theme.LocalReduceMotion
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private val DAY = DateTimeFormatter.ofPattern("EEE, d MMM")
private val DAY_YEAR = DateTimeFormatter.ofPattern("EEE, d MMM yyyy")

fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
  today -> "Today"
  today.minusDays(1) -> "Yesterday"
  else -> date.format(if (date.year == today.year) DAY else DAY_YEAR)
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(28.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
  ) {
    Column(Modifier.padding(20.dp), content = content)
  }
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
  Column(modifier.semantics { heading() }) {
    Text(title, style = MaterialTheme.typography.titleLarge)
    if (subtitle != null) {
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

/** Big number that counts up from zero the first time it appears (instantly with reduce motion). */
@Composable
fun CountUpText(value: Long, format: (Long) -> String, style: TextStyle, color: Color = Color.Unspecified) {
  val reduce = LocalReduceMotion.current
  var played by rememberSaveable { mutableStateOf(reduce) }
  val anim = remember { Animatable(if (played) value.toFloat() else 0f) }
  LaunchedEffect(value) {
    if (played) anim.snapTo(value.toFloat())
    else {
      anim.animateTo(value.toFloat(), tween(900, easing = FastOutSlowInEasing))
      played = true
    }
  }
  val shown = if (anim.isRunning) anim.value.toLong() else value
  Text(format(shown), style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable
fun StatTile(
  label: String,
  value: Long,
  accent: Color,
  modifier: Modifier = Modifier,
  format: (Long) -> String = { it.toString() },
  sub: String? = null,
  delta: Delta? = null,
) {
  Column(
    modifier
      .clip(RoundedCornerShape(24.dp))
      .background(accent.copy(alpha = 0.14f))
      .padding(16.dp),
  ) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(Modifier.size(8.dp).clip(CircleShape).background(accent))
      Spacer(Modifier.size(8.dp))
      Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
    }
    Spacer(Modifier.height(8.dp))
    CountUpText(value, format, MaterialTheme.typography.headlineMedium)
    if (sub != null) {
      Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
    }
    if (delta != null) {
      val p = LocalPalette.current
      Text(
        delta.text,
        Modifier.padding(top = 4.dp).semantics { contentDescription = delta.spoken },
        style = MaterialTheme.typography.labelMedium,
        color = when {
          delta.improved -> p.home
          delta.worsened -> p.outside
          else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        maxLines = 2,
      )
    }
  }
}

@Composable
fun RankedList(rows: List<Pair<String, String>>, empty: String, accent: Color, fractions: List<Float>) {
  if (rows.isEmpty()) {
    Text(empty, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    return
  }
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    rows.forEachIndexed { i, (name, value) ->
      Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Text(value, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
          Box(Modifier.fillMaxWidth(fractions.getOrElse(i) { 0f }.coerceIn(0.02f, 1f)).height(6.dp).clip(CircleShape).background(accent))
        }
      }
    }
  }
}

/** A ◀ label ▶ row for stepping through periods or years; [noun] names them for TalkBack ("Previous month"). */
@Composable
fun ArrowSwitcher(
  label: String,
  noun: String,
  canBack: Boolean,
  canForward: Boolean,
  onBack: () -> Unit,
  onForward: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    IconButton(onClick = onBack, enabled = canBack) {
      Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous $noun")
    }
    Text(
      label,
      Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
      style = MaterialTheme.typography.titleMedium,
      textAlign = TextAlign.Center,
    )
    IconButton(onClick = onForward, enabled = canForward) {
      Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next $noun")
    }
  }
}
