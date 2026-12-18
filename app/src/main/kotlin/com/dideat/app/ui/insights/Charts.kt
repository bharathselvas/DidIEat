package com.dideat.app.ui.insights

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.dideat.app.ui.theme.LocalReduceMotion

data class Bar(val label: String, val segments: List<Pair<Float, Color>>) {
  val total get() = segments.sumOf { it.first.toDouble() }.toFloat()
}

/** Stacked bars with rounded tops, labels underneath and an optional dashed limit line. */
@Composable
fun BarChart(
  bars: List<Bar>,
  description: String,
  valueLabel: (Float) -> String,
  modifier: Modifier = Modifier,
  limit: Float? = null,
  limitColor: Color = MaterialTheme.colorScheme.error,
) {
  val reduce = LocalReduceMotion.current
  val grow = remember { Animatable(if (reduce) 1f else 0f) }
  LaunchedEffect(Unit) { grow.animateTo(1f, tween(if (reduce) 0 else 700, easing = FastOutSlowInEasing)) }
  val measurer = rememberTextMeasurer()
  val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
  val valueStyle = MaterialTheme.typography.labelMedium.copy(color = MaterialTheme.colorScheme.onSurface)
  val grid = MaterialTheme.colorScheme.outlineVariant
  val empty = MaterialTheme.colorScheme.surfaceContainerHighest

  Canvas(modifier.fillMaxWidth().height(180.dp).semantics { contentDescription = description }) {
    val labelH = 20.dp.toPx()
    val topPad = 22.dp.toPx()
    val chartH = size.height - labelH - topPad
    val max = maxOf(bars.maxOfOrNull { it.total } ?: 0f, limit ?: 0f).takeIf { it > 0f } ?: 1f
    val slot = size.width / bars.size.coerceAtLeast(1)
    val barW = slot * 0.56f
    val radius = CornerRadius(barW / 2.6f)
    // Labels like "14 Dec" collide on narrow phones: then label every Nth bar, counted back from the newest.
    val labels = bars.map { measurer.measure(it.label, labelStyle) }
    val widest = labels.maxOfOrNull { it.size.width } ?: 0
    val every = if (widest <= slot * 0.9f) 1 else kotlin.math.ceil(widest / (slot * 0.9f)).toInt()

    drawLine(grid, Offset(0f, topPad + chartH), Offset(size.width, topPad + chartH), 1.dp.toPx())

    bars.forEachIndexed { i, bar ->
      val x = slot * i + (slot - barW) / 2
      var y = topPad + chartH
      if (bar.total <= 0f) {
        drawRoundRect(empty, Offset(x, y - 3.dp.toPx()), Size(barW, 3.dp.toPx()), CornerRadius(2.dp.toPx()))
      }
      val nonZero = bar.segments.filter { it.first > 0f }
      nonZero.forEachIndexed { s, (v, color) ->
        val h = chartH * (v / max) * grow.value
        y -= h
        roundedTop(color, x, y, barW, h, if (s == nonZero.lastIndex) radius.x else 0f)
      }
      if ((bars.lastIndex - i) % every == 0) {
        val text = labels[i]
        val lx = (slot * i + (slot - text.size.width) / 2).coerceIn(0f, (size.width - text.size.width).coerceAtLeast(0f))
        drawText(text, topLeft = Offset(lx, size.height - text.size.height))
      }
      if (i == bars.lastIndex && bar.total > 0f) {
        val v = measurer.measure(valueLabel(bar.total), valueStyle)
        val vx = (slot * i + (slot - v.size.width) / 2).coerceIn(0f, size.width - v.size.width)
        drawText(v, topLeft = Offset(vx, (y - v.size.height - 2.dp.toPx()).coerceAtLeast(0f)))
      }
    }

    if (limit != null && limit > 0f) {
      val ly = topPad + chartH - chartH * (limit / max)
      drawLine(
        limitColor, Offset(0f, ly), Offset(size.width, ly), 1.5.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx())),
      )
      val t = measurer.measure("limit ${valueLabel(limit)}", TextStyle(color = limitColor, fontSize = labelStyle.fontSize))
      drawText(t, topLeft = Offset(size.width - t.size.width, (ly - t.size.height - 2.dp.toPx()).coerceAtLeast(0f)))
    }
  }
}

private fun DrawScope.roundedTop(color: Color, x: Float, y: Float, w: Float, h: Float, r: Float) {
  if (h <= 0f) return
  val rr = minOf(r, h, w / 2)
  val path = Path().apply {
    moveTo(x, y + h)
    lineTo(x, y + rr)
    quadraticTo(x, y, x + rr, y)
    lineTo(x + w - rr, y)
    quadraticTo(x + w, y, x + w, y + rr)
    lineTo(x + w, y + h)
    close()
  }
  drawPath(path, color)
}
