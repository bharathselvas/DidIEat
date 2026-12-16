package com.dideat.app.ui.insights

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.dideat.app.domain.MealStatus
import com.dideat.app.domain.MealType
import com.dideat.app.domain.heatmapWeeks
import com.dideat.app.ui.theme.LocalPalette
import com.dideat.app.ui.theme.LocalReduceMotion
import com.dideat.app.ui.theme.Palette
import com.dideat.app.ui.theme.color
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** null = all meals combined. */
typealias HeatMode = MealType?

private val CELL = 15.dp
private val GAP = 4.dp
private val MONTH = DateTimeFormatter.ofPattern("MMM")

@Composable
fun Heatmap(
  byDay: Map<LocalDate, Map<MealType, MealStatus>>,
  today: LocalDate,
  mode: HeatMode,
  onTap: (LocalDate) -> Unit,
) {
  val weeks = remember(today) { heatmapWeeks(today, 53) }
  val palette = LocalPalette.current
  val surface = MaterialTheme.colorScheme.surfaceContainerLow
  val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
  val measurer = rememberTextMeasurer()
  val scroll = rememberScrollState()
  LaunchedEffect(scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
  val reduce = LocalReduceMotion.current
  val summary = remember(byDay, mode) { describe(byDay, mode) }

  Row {
    Column(Modifier.padding(top = 18.dp, end = 6.dp)) {
      listOf("Mon", "", "Wed", "", "Fri", "", "Sun").forEach {
        Box(Modifier.height(CELL + GAP), contentAlignment = Alignment.CenterStart) {
          Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
    }
    Box(Modifier.horizontalScroll(scroll)) {
      Crossfade(mode, animationSpec = tween(if (reduce) 0 else 300), label = "heatmap") { m ->
        Canvas(
          Modifier
            .size(width = (CELL + GAP) * weeks.size, height = 18.dp + (CELL + GAP) * 7)
            .semantics { contentDescription = summary }
            .pointerInput(weeks) {
              detectTapGestures { p ->
                val step = (CELL + GAP).toPx()
                val col = (p.x / step).toInt()
                val row = ((p.y - 18.dp.toPx()) / step).toInt()
                if (p.y >= 18.dp.toPx()) weeks.getOrNull(col)?.getOrNull(row)?.let(onTap)
              }
            },
        ) {
          val step = (CELL + GAP).toPx()
          val cell = CELL.toPx()
          val top = 18.dp.toPx()
          val radius = CornerRadius(4.dp.toPx())
          var lastMonth = -1
          weeks.forEachIndexed { c, week ->
            val first = week.firstOrNull { it != null && it.dayOfMonth <= 7 }
            if (first != null && first.monthValue != lastMonth && c < weeks.size - 1) {
              lastMonth = first.monthValue
              drawText(measurer.measure(first.format(MONTH), labelStyle), topLeft = Offset(c * step, 0f))
            }
            week.forEachIndexed { r, day ->
              if (day != null) {
                drawRoundRect(
                  color = if (m == null) combinedColor(byDay[day], palette, surface) else statusColor(byDay[day]?.get(m), palette),
                  topLeft = Offset(c * step, top + r * step),
                  size = Size(cell, cell),
                  cornerRadius = radius,
                )
                if (day == today) {
                  drawRoundRect(
                    color = Color.Black.copy(alpha = 0.35f),
                    topLeft = Offset(c * step, top + r * step),
                    size = Size(cell, cell),
                    cornerRadius = radius,
                    style = Stroke(1.5.dp.toPx()),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

private fun statusColor(status: MealStatus?, palette: Palette) = when (status) {
  MealStatus.HOME -> palette.home
  MealStatus.OUTSIDE -> palette.outside
  MealStatus.SKIPPED -> palette.skipped
  null -> palette.notLogged
}

/** Combined view: grey = nothing logged, slate = all logged meals skipped, green deepens with each meal eaten. */
private fun combinedColor(day: Map<MealType, MealStatus>?, p: Palette, surface: Color): Color {
  if (day.isNullOrEmpty()) return p.notLogged
  val n = day.values.count { it != MealStatus.SKIPPED }
  return if (n == 0) p.skipped else p.home.copy(alpha = listOf(0.4f, 0.7f, 1f)[n - 1]).compositeOver(surface)
}

private fun describe(byDay: Map<LocalDate, Map<MealType, MealStatus>>, mode: HeatMode): String {
  val days = byDay.size
  return if (mode == null) {
    val full = byDay.values.count { d -> d.size == 3 && d.values.none { it == MealStatus.SKIPPED } }
    "Meal heatmap for the past year. $days days logged, $full with all three meals eaten."
  } else {
    val skipped = byDay.values.count { it[mode] == MealStatus.SKIPPED }
    "${mode.label} heatmap for the past year. Skipped on $skipped days."
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HeatmapLegend(mode: HeatMode) {
  val p = LocalPalette.current
  val surface = MaterialTheme.colorScheme.surfaceContainerLow
  val entries = if (mode == null) listOf(
    "Not logged" to p.notLogged,
    "None eaten" to p.skipped,
    "1" to p.home.copy(alpha = 0.4f).compositeOver(surface),
    "2" to p.home.copy(alpha = 0.7f).compositeOver(surface),
    "3 meals" to p.home,
  ) else listOf(
    "Home" to MealStatus.HOME.color,
    "Outside" to MealStatus.OUTSIDE.color,
    "Skipped" to MealStatus.SKIPPED.color,
    "Not logged" to p.notLogged,
  )
  FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    entries.forEach { (label, color) ->
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
    }
  }
}
