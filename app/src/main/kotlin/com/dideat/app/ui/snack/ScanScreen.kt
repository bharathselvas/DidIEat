package com.dideat.app.ui.snack

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.NoPhotography
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dideat.app.data.Product
import com.dideat.app.domain.sugarLevel
import com.dideat.app.ui.theme.LocalReduceMotion
import com.dideat.app.ui.theme.color
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode

@Composable
fun ScanScreen(
  looking: String?,
  onBarcode: (String) -> Unit,
  onManual: () -> Unit,
  onClose: () -> Unit,
  recent: List<Product> = emptyList(),
  onRecent: (Product) -> Unit = {},
) {
  val context = LocalContext.current
  var granted by remember {
    mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
  }
  var asked by remember { mutableStateOf(false) }
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it; asked = true }
  LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }

  Box(Modifier.fillMaxSize().background(Color.Black)) {
    Column(Modifier.fillMaxSize()) {
      Box(Modifier.weight(1f).fillMaxWidth()) {
        when {
          granted && looking == null -> {
            CameraPreview(onBarcode)
            ScanFrame(Modifier.align(Alignment.Center))
            Text(
              "Point at the barcode",
              color = Color.White,
              style = MaterialTheme.typography.titleMedium,
              modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp),
            )
          }
          looking != null -> LookingUp(looking, Modifier.align(Alignment.Center))
          else -> NoCamera(asked, Modifier.align(Alignment.Center))
        }
      }
      ManualPanel(enabled = looking == null, recent = recent, onRecent = onRecent, onBarcode = onBarcode, onManual = onManual)
    }
    IconButton(
      onClick = onClose,
      colors = IconButtonDefaults.iconButtonColors(containerColor = Color.Black.copy(alpha = 0.45f), contentColor = Color.White),
      modifier = Modifier.statusBarsPadding().padding(12.dp),
    ) { Icon(Icons.Rounded.Close, contentDescription = "Close scanner") }
  }
}

@Composable
private fun CameraPreview(onBarcode: (String) -> Unit) {
  val context = LocalContext.current
  val owner = LocalLifecycleOwner.current
  val controller = remember {
    LifecycleCameraController(context).apply { setEnabledUseCases(CameraController.IMAGE_ANALYSIS) }
  }
  DisposableEffect(owner) {
    val scanner = BarcodeScanning.getClient(
      BarcodeScannerOptions.Builder()
        .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
        .build(),
    )
    val executor = ContextCompat.getMainExecutor(context)
    controller.setImageAnalysisAnalyzer(
      executor,
      MlKitAnalyzer(listOf(scanner), ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED, executor) { result ->
        result?.getValue(scanner)?.firstNotNullOfOrNull { it.rawValue }?.let(onBarcode)
      },
    )
    controller.bindToLifecycle(owner)
    onDispose {
      controller.unbind()
      scanner.close()
    }
  }
  AndroidView(
    factory = { PreviewView(it).apply { this.controller = controller; scaleType = PreviewView.ScaleType.FILL_CENTER } },
    modifier = Modifier.fillMaxSize(),
  )
}

/** Four rounded corners with a sweeping line; still when reduce-motion is on. */
@Composable
private fun ScanFrame(modifier: Modifier) {
  val reduce = LocalReduceMotion.current
  val sweep = if (reduce) 0.5f else {
    val t = rememberInfiniteTransition(label = "scan")
    t.animateFloat(0.08f, 0.92f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Reverse), label = "line").value
  }
  val accent = MaterialTheme.colorScheme.primary
  Canvas(modifier.fillMaxWidth(0.78f).aspectRatio(1.5f)) {
    val w = size.width
    val h = size.height
    val len = 36.dp.toPx()
    val stroke = 5.dp.toPx()
    listOf(
      Offset(0f, 0f) to Pair(1, 1), Offset(w, 0f) to Pair(-1, 1),
      Offset(0f, h) to Pair(1, -1), Offset(w, h) to Pair(-1, -1),
    ).forEach { (o, d) ->
      drawLine(Color.White, o, Offset(o.x + d.first * len, o.y), stroke, StrokeCap.Round)
      drawLine(Color.White, o, Offset(o.x, o.y + d.second * len), stroke, StrokeCap.Round)
    }
    val y = h * sweep
    drawLine(accent, Offset(16.dp.toPx(), y), Offset(w - 16.dp.toPx(), y), 3.dp.toPx(), StrokeCap.Round)
  }
}

@Composable
private fun LookingUp(barcode: String, modifier: Modifier) {
  val reduce = LocalReduceMotion.current
  val alpha = if (reduce) 0.5f else {
    val t = rememberInfiniteTransition(label = "skeleton")
    t.animateFloat(0.25f, 0.6f, infiniteRepeatable(tween(700), RepeatMode.Reverse), label = "a").value
  }
  Surface(modifier.fillMaxWidth(0.86f), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
    Column(Modifier.padding(20.dp)) {
      Text("Looking up $barcode…", style = MaterialTheme.typography.titleMedium)
      Spacer(Modifier.height(16.dp))
      val bone = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha * 0.4f)
      Box(Modifier.fillMaxWidth(0.7f).height(22.dp).clip(RoundedCornerShape(8.dp)).background(bone))
      Spacer(Modifier.height(10.dp))
      Box(Modifier.fillMaxWidth(0.4f).height(16.dp).clip(RoundedCornerShape(8.dp)).background(bone))
      Spacer(Modifier.height(16.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(3) { Box(Modifier.size(width = 72.dp, height = 28.dp).clip(RoundedCornerShape(14.dp)).background(bone)) }
      }
    }
  }
}

@Composable
private fun NoCamera(asked: Boolean, modifier: Modifier) {
  Column(modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Icon(Icons.Rounded.NoPhotography, contentDescription = null, tint = Color.White, modifier = Modifier.size(48.dp))
    Spacer(Modifier.height(12.dp))
    Text(
      if (asked) "No camera access. Type the barcode below, or add the snack by hand." else "Waiting for camera permission…",
      color = Color.White,
      style = MaterialTheme.typography.bodyLarge,
    )
  }
}

@Composable
private fun ManualPanel(
  enabled: Boolean,
  recent: List<Product>,
  onRecent: (Product) -> Unit,
  onBarcode: (String) -> Unit,
  onManual: () -> Unit,
) {
  var code by remember { mutableStateOf("") }
  val valid = code.trim().matches(Regex("\\d{6,14}"))
  Surface(shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp), color = MaterialTheme.colorScheme.surface) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(20.dp)) {
      Text("Add a snack", style = MaterialTheme.typography.titleLarge)
      if (recent.isNotEmpty()) {
        Text(
          "Bought before",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = 12.dp, bottom = 6.dp),
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(recent, key = { it.id }) { p -> RecentChip(p, enabled) { onRecent(p) } }
        }
      }
      Spacer(Modifier.height(12.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
          value = code,
          onValueChange = { code = it.filter(Char::isDigit) },
          label = { Text("Enter barcode") },
          singleLine = true,
          enabled = enabled,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { if (valid) onBarcode(code) }),
          modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.size(8.dp))
        Button(onClick = { onBarcode(code) }, enabled = enabled && valid, modifier = Modifier.heightIn(min = 52.dp)) { Text("Look up") }
      }
      Spacer(Modifier.height(12.dp))
      FilledTonalButton(onClick = onManual, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Icon(Icons.Rounded.EditNote, contentDescription = null)
        Spacer(Modifier.size(8.dp))
        Text("No barcode? Add by hand")
      }
    }
  }
}

@Composable
private fun RecentChip(p: Product, enabled: Boolean, onClick: () -> Unit) {
  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceContainerHigh,
    modifier = Modifier.heightIn(min = 48.dp),
  ) {
    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
      val level = sugarLevel(p.sugar)
      if (level != null) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(level.color))
        Spacer(Modifier.size(8.dp))
      }
      Text(p.name, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
  }
}
