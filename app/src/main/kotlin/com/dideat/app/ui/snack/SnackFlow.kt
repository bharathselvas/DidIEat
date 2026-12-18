package com.dideat.app.ui.snack

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dideat.app.app
import com.dideat.app.data.Settings
import com.dideat.app.ui.dayLabel
import com.dideat.app.ui.theme.LocalReduceMotion
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** Scanner, then the confirm/manual form. Logged against [date] (today unless a past day is open). */
@Composable
fun SnackFlow(date: LocalDate, onClose: () -> Unit) {
  val app = LocalContext.current.app
  val vm: SnackViewModel = viewModel { SnackViewModel(app.repository) }
  val step by vm.step.collectAsStateWithLifecycle()
  val recent by vm.recent.collectAsStateWithLifecycle()
  val search by vm.search.collectAsStateWithLifecycle()
  val settings by app.settings.flow.collectAsStateWithLifecycle(Settings())
  val reduce = LocalReduceMotion.current
  val today = LocalDate.now()

  // Start fresh each time the flow opens, but keep the step across rotation.
  var started by rememberSaveable { mutableStateOf(false) }
  if (!started) {
    vm.back()
    started = true
  }

  val close = {
    vm.back()
    onClose()
  }

  AnimatedContent(
    targetState = step,
    contentKey = { it is SnackStep.Form },
    transitionSpec = {
      if (reduce) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
      else (slideInVertically(tween(320)) { it / 3 } + fadeIn(tween(320))) togetherWith fadeOut(tween(150))
    },
    label = "snack",
  ) { s ->
    when (s) {
      // Keyed by the form so a search result refills the fields instead of keeping what was typed.
      is SnackStep.Form -> key(s) {
        SnackForm(
          initial = s,
          symbol = settings.symbol,
          dateNote = if (date != today) "This will be logged on ${dayLabel(date, today)}." else null,
          onBack = vm::back,
          onSave = { product, qty, paise ->
            val at = date.atTime(if (date == today) LocalTime.now() else LocalTime.NOON).atZone(ZoneId.systemDefault()).toInstant()
            vm.save(product, qty, paise, at, onDone = onClose)
          },
          search = search,
          onSearch = vm::searchName,
          onPick = vm::useMatch,
          onCloseSearch = vm::clearSearch,
        )
      }
      else -> ScanScreen(
        looking = (s as? SnackStep.Looking)?.barcode,
        onBarcode = vm::onBarcode,
        onManual = vm::manual,
        recent = recent,
        onRecent = vm::reuse,
        onClose = close,
      )
    }
  }
}
