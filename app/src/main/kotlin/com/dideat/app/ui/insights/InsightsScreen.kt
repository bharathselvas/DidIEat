package com.dideat.app.ui.insights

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dideat.app.app
import com.dideat.app.domain.Budget
import com.dideat.app.domain.ChartScale
import com.dideat.app.domain.Highlight
import com.dideat.app.domain.MealType
import com.dideat.app.domain.Patterns
import com.dideat.app.domain.Period
import com.dideat.app.domain.PeriodBar
import com.dideat.app.domain.PeriodKind
import com.dideat.app.domain.Tone
import com.dideat.app.domain.canGoBack
import com.dideat.app.domain.canGoForward
import com.dideat.app.domain.date
import com.dideat.app.domain.formatMoney
import com.dideat.app.domain.heatmapWeeks
import com.dideat.app.domain.heatmapYear
import com.dideat.app.domain.heatmapYears
import com.dideat.app.domain.kind
import com.dideat.app.domain.label
import com.dideat.app.domain.noun
import com.dideat.app.domain.peakWeekday
import com.dideat.app.ui.ArrowSwitcher
import com.dideat.app.ui.RankedList
import com.dideat.app.ui.SectionCard
import com.dideat.app.ui.SectionTitle
import com.dideat.app.ui.StatTile
import com.dideat.app.ui.dayLabel
import com.dideat.app.ui.theme.LocalPalette
import com.dideat.app.ui.theme.color
import com.dideat.app.ui.theme.icon
import com.dideat.app.ui.theme.onColor
import kotlin.math.roundToLong
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

private val WEEK = DateTimeFormatter.ofPattern("d MMM")
private val MONTH = DateTimeFormatter.ofPattern("MMM")

/** What the charts show for each scale: their bars, bar labels and wording. */
private class ChartView(val bars: List<PeriodBar>, val format: DateTimeFormatter, val per: String, val span: String)

private fun InsightsState.chartView(scale: ChartScale) = when (scale) {
  ChartScale.WEEKLY -> ChartView(bars, WEEK, "week", "last ${bars.size} weeks")
  ChartScale.MONTHLY -> ChartView(monthBars, MONTH, "month", "last ${monthBars.size} months")
}

@Composable
private fun ChartScaleRow(scale: ChartScale, onScale: (ChartScale) -> Unit) {
  val options = listOf(ChartScale.WEEKLY to "Weekly", ChartScale.MONTHLY to "Monthly")
  SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
    options.forEachIndexed { i, (value, label) ->
      SegmentedButton(
        selected = scale == value,
        onClick = { onScale(value) },
        shape = SegmentedButtonDefaults.itemShape(i, options.size),
        label = { Text(label, maxLines = 1) },
      )
    }
  }
}

@Composable
fun InsightsScreen(padding: PaddingValues, onOpenDay: (LocalDate) -> Unit) {
  val app = LocalContext.current.app
  val vm: InsightsViewModel = viewModel { InsightsViewModel(app.repository, app.settings.flow) }
  val s by vm.state.collectAsStateWithLifecycle()
  var mode by rememberSaveable { mutableStateOf<MealType?>(null) }
  var scale by rememberSaveable { mutableStateOf(ChartScale.WEEKLY) }
  var open by remember { mutableStateOf<LocalDate?>(null) }

  LazyColumn(
    Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 20.dp, bottom = padding.calculateBottomPadding() + 24.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item { Text("Insights", style = MaterialTheme.typography.headlineLarge) }
    if (s.loaded) {
      if (s.highlights.isNotEmpty()) item { HighlightsCard(s.highlights, s.period.label()) }
      item { MealsSection(s, mode, { mode = it }, onTap = { open = it }) }
      item { SkipSection(s) }
      s.patterns?.let { item { PatternsSection(it, s.symbol) } }
      item { PeriodRow(s, vm::setKind, vm::previous, vm::next) }
      item { SpendingSection(s, scale) { scale = it } }
      item { SnackSection(s, scale) { scale = it } }
    }
  }

  open?.let { day -> DaySheet(day, s, onDismiss = { open = null }, onEdit = { open = null; onOpenDay(day) }) }
}

@Composable
private fun MealsSection(s: InsightsState, mode: MealType?, setMode: (MealType?) -> Unit, onTap: (LocalDate) -> Unit) {
  SectionCard {
    // null = the past 12 months; otherwise a calendar year, so every year of history stays viewable.
    var year by rememberSaveable { mutableStateOf<Int?>(null) }
    val views = remember(s.firstData, s.today) { listOf<Int?>(null) + heatmapYears(s.firstData, s.today) }
    val at = views.indexOf(year).coerceAtLeast(0)
    val weeks = remember(year, s.today) { year?.let { heatmapYear(it, s.today) } ?: heatmapWeeks(s.today, 53) }
    SectionTitle("Meals", subtitle = "${year ?: "The past year"}. Tap a day for details.")
    // Older years are to the right of "Past 12 months" in the list, so ◀ steps back in time.
    ArrowSwitcher(
      label = year?.toString() ?: "Past 12 months",
      noun = "year",
      canBack = at < views.lastIndex,
      canForward = at > 0,
      onBack = { year = views[at + 1] },
      onForward = { year = views[at - 1] },
    )
    Spacer(Modifier.height(4.dp))
    val options = listOf<MealType?>(null) + MealType.entries
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
      options.forEachIndexed { i, m ->
        SegmentedButton(
          selected = mode == m,
          onClick = { setMode(m) },
          shape = SegmentedButtonDefaults.itemShape(i, options.size),
          icon = {},
          label = {
            if (m == null) Text("All", maxLines = 1)
            else Icon(m.icon, contentDescription = m.label, tint = if (mode == m) m.color else LocalContentColor.current)
          },
        )
      }
    }
    Spacer(Modifier.height(16.dp))
    Heatmap(s.byDay, s.today, weeks, mode, onTap, scrollToEnd = year == null || year == s.today.year)
    Spacer(Modifier.height(12.dp))
    HeatmapLegend(mode)
  }
}

private fun breakdown(m: Map<MealType, Int>) =
  MealType.entries.joinToString(" · ") { "${it.label.first()} ${m[it] ?: 0}" }

@Composable
private fun SkipSection(s: InsightsState) {
  val p = LocalPalette.current
  SectionCard {
    SectionTitle("Skipped meals")
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      StatTile("This week", s.skipWeek.values.sum().toLong(), p.skipped, Modifier.weight(1f), sub = breakdown(s.skipWeek), delta = s.skipWeekDelta)
      StatTile("This month", s.skipMonth.values.sum().toLong(), p.skipped, Modifier.weight(1f), sub = breakdown(s.skipMonth), delta = s.skipMonthDelta)
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      StatTile("All time", s.skipAll.values.sum().toLong(), p.skipped, Modifier.weight(1f), sub = breakdown(s.skipAll))
      StatTile(
        "Full-day streak", s.streak.toLong(), p.home, Modifier.weight(1f),
        sub = if (s.streak == 1) "day with all 3 eaten" else "days with all 3 eaten",
      )
    }
    if (s.notLoggedMonth > 0) {
      Spacer(Modifier.height(12.dp))
      Text(
        "${s.notLoggedMonth} meals this month aren't logged. They don't count as skipped.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

private val WEEKDAYS = DayOfWeek.entries.map { it.getDisplayName(TextStyle.FULL, Locale.ENGLISH) }

@Composable
private fun PatternsSection(pt: Patterns, symbol: String) {
  val p = LocalPalette.current
  val max = pt.skips.values.maxOf { it.max() }.coerceAtLeast(1)
  val described = MealType.entries.flatMap { m ->
    pt.skips.getValue(m).withIndex().filter { it.value > 0 }.map { "${m.label} ${WEEKDAYS[it.index]} ${it.value}" }
  }
  SectionCard {
    SectionTitle("Patterns", subtitle = "Last 12 weeks")
    Spacer(Modifier.height(12.dp))
    Text("Skips by weekday", style = MaterialTheme.typography.titleMedium)
    Column(
      Modifier.padding(top = 8.dp).semantics(mergeDescendants = true) {
        contentDescription = if (described.isEmpty()) "No skipped meals in the last 12 weeks" else "Skips by weekday: " + described.joinToString()
      },
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Spacer(Modifier.width(28.dp))
        WEEKDAYS.forEach {
          Text(it.take(1), Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }
      MealType.entries.forEach { m ->
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
          Icon(m.icon, contentDescription = null, tint = m.color, modifier = Modifier.width(28.dp).height(20.dp))
          pt.skips.getValue(m).forEach { n ->
            Box(
              Modifier.weight(1f).height(32.dp).clip(RoundedCornerShape(8.dp))
                .background(if (n == 0) MaterialTheme.colorScheme.surfaceContainerHighest else p.skipped.copy(alpha = 0.25f + 0.75f * n / max)),
              contentAlignment = Alignment.Center,
            ) {
              if (n > 0) Text("$n", style = MaterialTheme.typography.labelMedium, color = if (n * 2 > max) p.skipped.onColor() else MaterialTheme.colorScheme.onSurface)
            }
          }
        }
      }
    }
    val peaks = MealType.entries.mapNotNull { m -> peakWeekday(pt.skips.getValue(m))?.let { m to it } }
    peaks.forEach { (m, day) ->
      Text(
        "${m.label}: mostly skipped on ${WEEKDAYS[day]}s (${pt.skips.getValue(m)[day]} of ${pt.occurrences[day]})",
        Modifier.padding(top = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
      )
    }
    if (pt.spend.any { it > 0 }) {
      Spacer(Modifier.height(20.dp))
      Text("Average spend by weekday", style = MaterialTheme.typography.titleMedium)
      BarChart(
        bars = pt.spend.mapIndexed { i, v -> Bar(WEEKDAYS[i].take(3), listOf(v.toFloat() to p.outside)) },
        description = "Average spend by weekday: " + pt.spend.mapIndexed { i, v -> "${WEEKDAYS[i]} ${formatMoney(v, symbol)}" }.joinToString(),
        valueLabel = { formatMoney(it.toLong() / 100 * 100, symbol) },
        modifier = Modifier.padding(top = 8.dp),
      )
    }
  }
}

/** Where the month is heading and, with a budget set, how much of it is left. */
@Composable
private fun BudgetCard(b: Budget, money: (Long) -> String) {
  val p = LocalPalette.current
  val over = b.limitPaise > 0 && b.leftPaise < 0
  val accent = if (over) p.outside else p.home
  Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(accent.copy(alpha = 0.14f)).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Text("Budget", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    val headline = when {
      b.forecastPaise != null -> "On track for ${money(b.forecastPaise)}"
      else -> "Spent ${money(b.spentPaise)} of ${money(b.limitPaise)}"
    }
    Text(headline, style = MaterialTheme.typography.titleLarge)
    if (b.limitPaise > 0) {
      LinearProgressIndicator(
        progress = { b.fraction.coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
        color = accent,
        trackColor = accent.copy(alpha = 0.2f),
        drawStopIndicator = {},
      )
      val left = if (over) "${money(-b.leftPaise)} over" else "${money(b.leftPaise)} left"
      Text(
        "$left · ${money(b.limitPaise)} budget",
        style = MaterialTheme.typography.bodyMedium,
        color = if (over) p.outside else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    } else {
      Text("Set a monthly budget in Settings to track it here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

@Composable
private fun HighlightsCard(items: List<Highlight>, period: String) {
  val p = LocalPalette.current
  SectionCard {
    SectionTitle("Highlights", subtitle = period)
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      items.forEach { h ->
        Row(verticalAlignment = Alignment.Top) {
          val tone = when (h.tone) {
            Tone.GOOD -> p.home
            Tone.WARN -> p.outside
            Tone.INFO -> p.dinner
          }
          Box(Modifier.padding(top = 7.dp).size(10.dp).clip(CircleShape).background(tone))
          Spacer(Modifier.width(12.dp))
          Text(h.text, style = MaterialTheme.typography.bodyLarge)
        }
      }
    }
  }
}

@Composable
private fun PeriodRow(s: InsightsState, onKind: (PeriodKind) -> Unit, onBack: () -> Unit, onForward: () -> Unit) {
  val kinds = listOf(PeriodKind.WEEK to "Week", PeriodKind.MONTH to "Month", PeriodKind.ALL to "All time")
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
      kinds.forEachIndexed { i, (kind, label) ->
        SegmentedButton(
          selected = s.period.kind == kind,
          onClick = { onKind(kind) },
          shape = SegmentedButtonDefaults.itemShape(i, kinds.size),
          label = { Text(label, maxLines = 1) },
        )
      }
    }
    if (s.period != Period.All) {
      ArrowSwitcher(
        label = s.period.label(),
        noun = s.period.noun,
        canBack = s.period.canGoBack(s.firstData),
        canForward = s.period.canGoForward(s.today),
        onBack = onBack,
        onForward = onForward,
      )
    }
  }
}

@Composable
private fun SpendingSection(s: InsightsState, scale: ChartScale, onScale: (ChartScale) -> Unit) {
  val c = s.chartView(scale)
  val p = LocalPalette.current
  val spend = s.spend ?: return
  val money = { v: Long -> formatMoney(v, s.symbol) }
  val roundMoney = { v: Long -> formatMoney(v / 100 * 100, s.symbol) }
  SectionCard {
    SectionTitle("Spending", subtitle = s.period.label())
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      StatTile("Eating out", spend.outsidePaise, p.outside, Modifier.weight(1f), roundMoney, delta = s.outsideDelta)
      StatTile("Snacks", spend.snackPaise, p.snack, Modifier.weight(1f), roundMoney, delta = s.snackDelta)
    }
    Spacer(Modifier.height(10.dp))
    StatTile(
      "Average outside meal", spend.avgOutsideMealPaise, p.lunch, Modifier.fillMaxWidth(), roundMoney,
      sub = "Total ${money(spend.outsidePaise + spend.snackPaise)}",
    )
    s.budget?.let {
      Spacer(Modifier.height(10.dp))
      BudgetCard(it, money)
    }

    Spacer(Modifier.height(20.dp))
    Text("Spend per ${c.per}", style = MaterialTheme.typography.titleMedium)
    ChartScaleRow(scale, onScale)
    BarChart(
      bars = c.bars.map { Bar(it.start.format(c.format), listOf(it.outsidePaise.toFloat() to p.outside, it.snackPaise.toFloat() to p.snack)) },
      description = "Spend per ${c.per}, ${c.span}: " + c.bars.joinToString { "${it.start.format(c.format)} ${money(it.outsidePaise + it.snackPaise)}" },
      valueLabel = { roundMoney(it.toLong()) },
      modifier = Modifier.padding(top = 8.dp),
    )
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(top = 4.dp)) {
      LegendDot("Eating out", p.outside)
      LegendDot("Snacks", p.snack)
    }

    Spacer(Modifier.height(20.dp))
    Text("Home vs outside", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    SplitBar(spend.homeCount, spend.outsideCount)

    Spacer(Modifier.height(20.dp))
    Text("Top dishes", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    val topDish = spend.topDishes.firstOrNull()?.second ?: 1
    RankedList(
      spend.topDishes.map { it.first to "${it.second}×" }, "No outside meals with items yet.", p.lunch,
      spend.topDishes.map { it.second / topDish.toFloat() },
    )
    Spacer(Modifier.height(20.dp))
    Text("Top places", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    val topPlace = spend.topPlaces.firstOrNull()?.second?.coerceAtLeast(1) ?: 1
    RankedList(
      spend.topPlaces.map { it.first to money(it.second) }, "Add a place to an outside meal to see it here.", p.outside,
      spend.topPlaces.map { it.second / topPlace.toFloat() },
    )
  }
}

@Composable
private fun SplitBar(home: Int, outside: Int) {
  val p = LocalPalette.current
  val total = home + outside
  if (total == 0) {
    Text("No meals eaten in this period yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    return
  }
  val homePct = (home * 100f / total).roundToLong()
  Column(Modifier.semantics(mergeDescendants = true) { contentDescription = "$home at home, $outside outside, $homePct percent home" }) {
    Row(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape)) {
      if (home > 0) Box(Modifier.weight(home.toFloat()).fillMaxWidth().height(14.dp).background(p.home))
      if (outside > 0) Box(Modifier.weight(outside.toFloat()).fillMaxWidth().height(14.dp).background(p.outside))
    }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
      Text("Home $home · $homePct%", style = MaterialTheme.typography.labelLarge, color = p.home, modifier = Modifier.weight(1f))
      Text("Outside $outside", style = MaterialTheme.typography.labelLarge, color = p.outside)
    }
  }
}

@Composable
private fun SnackSection(s: InsightsState, scale: ChartScale, onScale: (ChartScale) -> Unit) {
  val c = s.chartView(scale)
  val p = LocalPalette.current
  val spend = s.spend ?: return
  val n = s.nutrition ?: return
  SectionCard {
    SectionTitle("Snacks & sugar", subtitle = s.period.label())
    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      StatTile("Bought", spend.snackCount.toLong(), p.snack, Modifier.weight(1f))
      StatTile("Sugar", n.sugarG.roundToLong(), p.sugarMedium, Modifier.weight(1f), { "$it g" }, delta = s.sugarDelta)
      StatTile("Calories", n.kcal.roundToLong(), p.breakfast, Modifier.weight(1f), { "$it" }, sub = "kcal", delta = s.kcalDelta)
    }
    if (n.partial) {
      Spacer(Modifier.height(8.dp))
      Text(
        "Some snacks are missing pack size or nutrition, so these totals are a minimum.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Spacer(Modifier.height(20.dp))
    Text("Sugar per ${c.per}", style = MaterialTheme.typography.titleMedium)
    ChartScaleRow(scale, onScale)
    BarChart(
      bars = c.bars.map { Bar(it.start.format(c.format), listOf(it.sugarG.toFloat() to p.sugarMedium)) },
      description = "Sugar per ${c.per}, ${c.span}: " + c.bars.joinToString { "${it.start.format(c.format)} ${it.sugarG.roundToLong()} grams" },
      valueLabel = { "${it.roundToLong()} g" },
      // The limit is per week, so it only applies to weekly bars.
      limit = s.sugarLimitG.takeIf { it > 0 && scale == ChartScale.WEEKLY }?.toFloat(),
      limitColor = p.sugarHigh,
      modifier = Modifier.padding(top = 8.dp),
    )
    if (s.sugarLimitG == 0) {
      Text(
        "Set a weekly sugar limit in Settings to see it here.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Spacer(Modifier.height(20.dp))
    Text("Calories per ${c.per}", style = MaterialTheme.typography.titleMedium)
    BarChart(
      bars = c.bars.map { Bar(it.start.format(c.format), listOf(it.kcal.toFloat() to p.breakfast)) },
      description = "Snack calories per ${c.per}, ${c.span}: " + c.bars.joinToString { "${it.start.format(c.format)} ${it.kcal.roundToLong()} kcal" },
      valueLabel = { "${it.roundToLong()} kcal" },
      modifier = Modifier.padding(top = 8.dp),
    )

    Spacer(Modifier.height(20.dp))
    Text("Top snacks", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(8.dp))
    val top = spend.topSnacks.firstOrNull()?.second ?: 1
    RankedList(spend.topSnacks.map { it.first to "${it.second}×" }, "No snacks in this period.", p.snack, spend.topSnacks.map { it.second / top.toFloat() })
  }
}

@Composable
private fun LegendDot(label: String, color: Color) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.size(10.dp).clip(CircleShape).background(color))
    Spacer(Modifier.width(6.dp))
    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DaySheet(day: LocalDate, s: InsightsState, onDismiss: () -> Unit, onEdit: () -> Unit) {
  val statuses = s.byDay[day].orEmpty()
  val items = s.items.filter { it.date == day.toEpochDay() }
  ModalBottomSheet(onDismissRequest = onDismiss) {
    Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 16.dp).navigationBarsPadding()) {
      Text(dayLabel(day, s.today), style = MaterialTheme.typography.headlineSmall)
      Spacer(Modifier.height(12.dp))
      MealType.entries.forEach { type ->
        val status = statuses[type]
        val mealItems = items.filter { it.type == type }
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
          Box(Modifier.size(40.dp).clip(CircleShape).background(type.color.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
            Icon(type.icon, contentDescription = null, tint = type.color)
          }
          Spacer(Modifier.width(12.dp))
          Column(Modifier.weight(1f)) {
            Text(type.label, style = MaterialTheme.typography.titleMedium)
            if (mealItems.isNotEmpty()) {
              Text(
                mealItems.joinToString { it.name } + " · " + formatMoney(mealItems.sumOf { it.paise }, s.symbol),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Box(
            Modifier.clip(RoundedCornerShape(12.dp)).background(status.color.copy(alpha = 0.2f)).padding(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text(status?.label ?: "Not logged", style = MaterialTheme.typography.labelLarge)
          }
        }
      }
      val daySnacks = s.snacks.filter { it.date() == day }
      if (daySnacks.isNotEmpty()) {
        Spacer(Modifier.height(8.dp))
        Text("Snacks", style = MaterialTheme.typography.titleMedium)
        daySnacks.forEach { row ->
          Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${row.product.name} ×${row.purchase.quantity}", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(formatMoney(row.purchase.paise, s.symbol), style = MaterialTheme.typography.labelLarge)
          }
        }
      }
      Spacer(Modifier.height(16.dp))
      Button(onClick = onEdit, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Edit this day") }
    }
  }
}
