package com.dideat.app.ui.snack

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dideat.app.data.SnackRow
import com.dideat.app.domain.parsePaise
import com.dideat.app.domain.plainAmount
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val TIME = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)

/** A logged snack: its saved product info, plus quantity and price that can still be corrected. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SnackSheet(
  row: SnackRow,
  symbol: String,
  onDismiss: () -> Unit,
  onSave: (quantity: Int, paise: Long) -> Unit,
  onDelete: () -> Unit,
) {
  var qty by remember(row.purchase.id) { mutableIntStateOf(row.purchase.quantity) }
  var price by remember(row.purchase.id) { mutableStateOf(plainAmount(row.purchase.paise)) }
  val paise = parsePaise(price)
  val changed = qty != row.purchase.quantity || paise != row.purchase.paise
  val at = Instant.ofEpochMilli(row.purchase.at).atZone(ZoneId.systemDefault()).toLocalTime()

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
      ProductCard(row.product)
      Text(
        "Logged at ${at.format(TIME)}",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp),
      )
      Spacer(Modifier.height(16.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        Stepper(qty, { qty = it })
        Spacer(Modifier.width(16.dp))
        OutlinedTextField(
          price, { price = it },
          label = { Text("Price paid") },
          prefix = { Text(symbol) },
          singleLine = true,
          isError = paise == null,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier.weight(1f).testTag("sheet-price"),
        )
      }
      Text(
        purchaseSummary(row.product, qty),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
      )
      Spacer(Modifier.height(20.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        TextButton(
          onClick = onDelete,
          colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text("Delete")
        }
        Spacer(Modifier.weight(1f))
        Button(
          onClick = { onSave(qty, paise!!) },
          enabled = changed && paise != null,
          modifier = Modifier.heightIn(min = 48.dp),
        ) { Text("Save changes") }
      }
    }
  }
}
