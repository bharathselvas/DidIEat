package com.dideat.app.ui.snack

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dideat.app.data.Product
import com.dideat.app.data.SnackPurchase
import com.dideat.app.data.SnackRow
import com.dideat.app.domain.SugarLevel
import com.dideat.app.domain.sugarLevel
import com.dideat.app.domain.totals
import com.dideat.app.ui.theme.color
import com.dideat.app.ui.theme.onColor
import java.text.DecimalFormat
import kotlin.math.roundToLong

private val NUM = DecimalFormat("0.##")

/** 12.50 -> "12.5", null -> "". */
internal fun show(v: Double?) = v?.let { NUM.format(it) }.orEmpty()

private val SugarLevel.word get() = name.lowercase().replaceFirstChar { it.uppercase() }

/** "225 g sugar · 2156 kcal" for [qty] packs, or a hint when pack size or nutrition is missing. */
internal fun purchaseSummary(p: Product, qty: Int): String {
  if (p.packSizeG == null) return "Add the pack size to total up sugar and calories."
  val t = totals(listOf(SnackRow(SnackPurchase(productId = 0, quantity = qty, paise = 0, at = 0), p)))
  return buildList {
    if (p.sugar != null) add("${t.sugarG.roundToLong()} g sugar")
    if (p.kcal != null) add("${t.kcal.roundToLong()} kcal")
  }.joinToString(" · ").ifEmpty { "Add nutrition to see totals." }
}

@Composable
internal fun SugarBadge(per100g: Double?) {
  val level = sugarLevel(per100g) ?: return
  val c = level.color
  Box(
    Modifier
      .clip(MaterialTheme.shapes.small)
      .background(c)
      .padding(horizontal = 12.dp, vertical = 6.dp)
      .semantics { contentDescription = "${level.word} sugar, ${show(per100g)} grams per 100 grams" },
  ) {
    Text("${level.word} sugar · ${show(per100g)} g/100g", color = c.onColor(), style = MaterialTheme.typography.labelLarge)
  }
}

@Composable
private fun NutrientChip(label: String, value: Double?, unit: String) {
  Box(
    Modifier
      .clip(MaterialTheme.shapes.small)
      .background(MaterialTheme.colorScheme.surfaceContainerHighest)
      .padding(horizontal = 12.dp, vertical = 6.dp),
  ) {
    Text("$label ${value?.let { show(it) + unit } ?: "—"}", style = MaterialTheme.typography.labelLarge)
  }
}

/** Name, brand/size/barcode, sugar badge and per-100 g nutrient chips. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProductCard(p: Product, modifier: Modifier = Modifier, fromCache: Boolean = false) {
  Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp)) {
      Text(p.name.ifBlank { "New snack" }, style = MaterialTheme.typography.titleLarge)
      val sub = listOfNotNull(p.brand, p.packSizeG?.let { "${show(it)} g" }, p.barcode?.let { "#$it" }, "saved".takeIf { fromCache })
      if (sub.isNotEmpty()) {
        Text(sub.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Spacer(Modifier.height(12.dp))
      if (p.sugar != null) {
        SugarBadge(p.sugar)
        Spacer(Modifier.height(10.dp))
      }
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NutrientChip("kcal", p.kcal, "")
        NutrientChip("Fat", p.fat, " g")
        NutrientChip("Salt", p.salt, " g")
        if (p.protein != null) NutrientChip("Protein", p.protein, " g")
        if (p.carbs != null) NutrientChip("Carbs", p.carbs, " g")
      }
    }
  }
}

@Composable
internal fun Stepper(value: Int, onChange: (Int) -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    FilledTonalIconButton(onClick = { onChange(value - 1) }, enabled = value > 1) {
      Icon(Icons.Rounded.Remove, contentDescription = "One fewer")
    }
    Text(
      "$value",
      style = MaterialTheme.typography.titleLarge,
      textAlign = TextAlign.Center,
      modifier = Modifier.width(40.dp).semantics {
        liveRegion = LiveRegionMode.Polite
        contentDescription = "Quantity $value"
      },
    )
    FilledTonalIconButton(onClick = { onChange(value + 1) }, enabled = value < 99) {
      Icon(Icons.Rounded.Add, contentDescription = "One more")
    }
  }
}
