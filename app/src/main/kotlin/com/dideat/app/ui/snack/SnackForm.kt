package com.dideat.app.ui.snack

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dideat.app.data.Product
import com.dideat.app.domain.parsePaise


/** Blank is "unknown" (null); anything else must be a non-negative number. */
private fun parseNum(text: String): Result<Double?> {
  val t = text.trim().replace(',', '.')
  if (t.isEmpty()) return Result.success(null)
  val v = t.toDoubleOrNull()
  return if (v == null || v < 0 || v.isNaN() || v.isInfinite()) Result.failure(IllegalArgumentException()) else Result.success(v)
}

@Composable
fun SnackForm(
  initial: SnackStep.Form,
  symbol: String,
  dateNote: String?,
  onBack: () -> Unit,
  onSave: (Product, Int, Long) -> Unit,
  search: NameSearch = NameSearch.Idle,
  onSearch: (String) -> Unit = {},
  onPick: (Product) -> Unit = {},
  onCloseSearch: () -> Unit = {},
) {
  BackHandler(onBack = onBack)
  val p0 = initial.product
  var name by rememberSaveable { mutableStateOf(p0.name) }
  var brand by rememberSaveable { mutableStateOf(p0.brand.orEmpty()) }
  var pack by rememberSaveable { mutableStateOf(show(p0.packSizeG)) }
  var sugar by rememberSaveable { mutableStateOf(show(p0.sugar)) }
  var kcal by rememberSaveable { mutableStateOf(show(p0.kcal)) }
  var fat by rememberSaveable { mutableStateOf(show(p0.fat)) }
  var salt by rememberSaveable { mutableStateOf(show(p0.salt)) }
  var satFat by rememberSaveable { mutableStateOf(show(p0.satFat)) }
  var protein by rememberSaveable { mutableStateOf(show(p0.protein)) }
  var carbs by rememberSaveable { mutableStateOf(show(p0.carbs)) }
  var more by rememberSaveable { mutableStateOf(false) }
  var qty by rememberSaveable { mutableIntStateOf(1) }
  var price by rememberSaveable { mutableStateOf("") }
  // A known product only needs today's price, so start there.
  val priceFocus = remember { FocusRequester() }
  LaunchedEffect(Unit) { if (initial.fromCache && p0.name.isNotBlank()) runCatching { priceFocus.requestFocus() } }

  val numbers = listOf(pack, sugar, kcal, fat, salt, satFat, protein, carbs).map(::parseNum)
  val numbersOk = numbers.all { it.isSuccess }
  val paise = parsePaise(price)
  val canSave = name.isNotBlank() && numbersOk && paise != null
  val product = if (numbersOk) p0.copy(
    name = name.trim(), brand = brand.trim().ifEmpty { null },
    packSizeG = numbers[0].getOrNull()?.takeIf { it > 0 }, sugar = numbers[1].getOrNull(), kcal = numbers[2].getOrNull(),
    fat = numbers[3].getOrNull(), salt = numbers[4].getOrNull(), satFat = numbers[5].getOrNull(),
    protein = numbers[6].getOrNull(), carbs = numbers[7].getOrNull(),
  ) else null

  Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface).statusBarsPadding()) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
      IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to scanner") }
      Text("Add snack", style = MaterialTheme.typography.titleLarge)
    }
    Column(
      Modifier
        .weight(1f)
        .verticalScroll(rememberScrollState())
        .imePadding()
        .padding(horizontal = 20.dp),
    ) {
      ProductCard(product ?: p0, fromCache = initial.fromCache)
      initial.note?.let { Note(it) }
      dateNote?.let { Note(it) }
      var searching by rememberSaveable { mutableStateOf(false) }
      if (initial.canSearch) {
        Spacer(Modifier.height(12.dp))
        FilledTonalButton(
          onClick = { searching = true },
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("search-by-name"),
        ) {
          Icon(Icons.Rounded.Search, contentDescription = null)
          Spacer(Modifier.width(8.dp))
          Text("Search Open Food Facts by name")
        }
      }
      if (searching) {
        NameSearchDialog(
          initialQuery = name,
          state = search,
          onSearch = onSearch,
          onPick = { searching = false; onPick(it) },
          onDismiss = { searching = false; onCloseSearch() },
        )
      }

      Spacer(Modifier.height(16.dp))
      OutlinedTextField(
        name, { name = it }, label = { Text("Name") }, singleLine = true, isError = name.isBlank(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth().testTag("snack-name"),
      )
      Spacer(Modifier.height(8.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          brand, { brand = it }, label = { Text("Brand") }, singleLine = true,
          keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
          modifier = Modifier.weight(1f).testTag("snack-brand"),
        )
        NumberField("Pack size", "g", pack, { pack = it }, Modifier.weight(0.8f), "snack-pack")
      }

      Spacer(Modifier.height(16.dp))
      Text("Per 100 g", style = MaterialTheme.typography.titleMedium)
      Spacer(Modifier.height(4.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField("Sugar", "g", sugar, { sugar = it }, Modifier.weight(1f), "snack-sugar")
        NumberField("Energy", "kcal", kcal, { kcal = it }, Modifier.weight(1f), "snack-kcal")
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField("Fat", "g", fat, { fat = it }, Modifier.weight(1f), "snack-fat")
        NumberField("Salt", "g", salt, { salt = it }, Modifier.weight(1f), "snack-salt")
      }
      AnimatedVisibility(more) {
        Column {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Saturated fat", "g", satFat, { satFat = it }, Modifier.weight(1f))
            NumberField("Protein", "g", protein, { protein = it }, Modifier.weight(1f))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField("Carbs", "g", carbs, { carbs = it }, Modifier.weight(1f))
            Spacer(Modifier.weight(1f))
          }
        }
      }
      TextButton(onClick = { more = !more }, modifier = Modifier.heightIn(min = 48.dp)) {
        Text(if (more) "Fewer nutrients" else "More nutrients")
      }

      Spacer(Modifier.height(8.dp))
      Text("This purchase", style = MaterialTheme.typography.titleMedium)
      Spacer(Modifier.height(8.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        Stepper(qty, { qty = it })
        Spacer(Modifier.width(16.dp))
        OutlinedTextField(
          price, { price = it }, label = { Text("Price paid") }, prefix = { Text(symbol) }, singleLine = true,
          isError = price.isNotBlank() && paise == null,
          supportingText = { Text(if (qty > 1) "Total for all $qty" else "What you paid") },
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f).testTag("snack-price").focusRequester(priceFocus),
        )
      }
      product?.let {
        Text(
          purchaseSummary(it, qty),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = 4.dp),
        )
      }
      Spacer(Modifier.height(24.dp))
    }
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
      Button(
        onClick = { onSave(product!!, qty, paise!!) },
        enabled = canSave,
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp).heightIn(min = 52.dp),
      ) { Text("Save snack") }
    }
  }
}

@Composable
private fun Note(text: String) {
  Row(
    Modifier.padding(top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
      .background(MaterialTheme.colorScheme.secondaryContainer).padding(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
    Spacer(Modifier.width(10.dp))
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
  }
}

@Composable
private fun NumberField(label: String, unit: String, value: String, onChange: (String) -> Unit, modifier: Modifier, tag: String = "") {
  OutlinedTextField(
    value, onChange, label = { Text(label) }, suffix = { Text(unit) }, singleLine = true,
    isError = parseNum(value).isFailure,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    modifier = modifier.padding(bottom = 4.dp).testTag(tag),
  )
}
