package com.dideat.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import com.dideat.app.domain.Delta
import com.dideat.app.ui.theme.LocalPalette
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
    shape = MaterialTheme.shapes.medium,
    colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = CardDefaults.outlinedCardBorder(),
  ) {
    Column(Modifier.padding(16.dp), content = content)
  }
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
  Column(modifier.semantics { heading() }) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    if (subtitle != null) {
      Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

/** A number on one line, shrunk until big totals (a year of spend, "12,450 kcal") fit. */
@Composable
fun FitText(value: Long, format: (Long) -> String, style: TextStyle, color: Color = Color.Unspecified) {
  BoxWithConstraints {
    val measurer = rememberTextMeasurer()
    val full = format(value)
    val fitted = remember(full, style, constraints.maxWidth) {
      if (!constraints.hasBoundedWidth) style
      else generateSequence(style) { s ->
        s.copy(fontSize = s.fontSize * 0.9f, lineHeight = if (s.lineHeight.isSpecified) s.lineHeight * 0.9f else s.lineHeight)
      }.take(8).firstOrNull { measurer.measure(full, it, maxLines = 1, softWrap = false).size.width <= constraints.maxWidth }
        ?: style.copy(fontSize = style.fontSize * 0.45f)
    }
    Text(full, style = fitted, color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
  }
}

@Composable
fun StatTile(
  label: String,
  value: Long,
  modifier: Modifier = Modifier,
  format: (Long) -> String = { it.toString() },
  sub: String? = null,
  delta: Delta? = null,
) {
  Column(
    modifier
      .clip(MaterialTheme.shapes.small)
      .background(MaterialTheme.colorScheme.surfaceContainer)
      .padding(12.dp),
  ) {
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    Spacer(Modifier.height(4.dp))
    FitText(value, format, MaterialTheme.typography.headlineSmall)
    if (sub != null) {
      Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
        overflow = TextOverflow.Ellipsis,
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
  /** When set, the label is a button (with a ▾) that opens a picker. */
  onLabelClick: (() -> Unit)? = null,
) {
  Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    IconButton(onClick = onBack, enabled = canBack) {
      Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous $noun")
    }
    if (onLabelClick == null) {
      Text(
        label,
        Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    } else {
      Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
        TextButton(
          onClick = onLabelClick,
          modifier = Modifier.heightIn(min = 48.dp).semantics {
            liveRegion = LiveRegionMode.Polite
            contentDescription = "$label. Choose $noun"
          },
        ) {
          Text(label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
          Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
        }
      }
    }
    IconButton(onClick = onForward, enabled = canForward) {
      Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next $noun")
    }
  }
}

/** A tab's frame: a standard top app bar with [title], and [content] filling the rest. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScreen(
  title: String,
  subtitle: String? = null,
  actions: @Composable RowScope.() -> Unit = {},
  content: @Composable (Modifier) -> Unit,
) {
  val scroll = TopAppBarDefaults.pinnedScrollBehavior()
  Column(Modifier.fillMaxSize().nestedScroll(scroll.nestedScrollConnection)) {
    TopAppBar(
      title = {
        Column {
          Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis)
          if (subtitle != null) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      },
      actions = actions,
      scrollBehavior = scroll,
    )
    content(Modifier.fillMaxWidth().weight(1f))
  }
}
