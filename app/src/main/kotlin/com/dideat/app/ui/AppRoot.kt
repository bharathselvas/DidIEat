package com.dideat.app.ui

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.core.content.edit
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dideat.app.app
import com.dideat.app.reminder.OutsideRequest
import com.dideat.app.reminder.Reminders
import com.dideat.app.ui.history.HistoryScreen
import com.dideat.app.ui.insights.InsightsScreen
import com.dideat.app.ui.settings.SettingsScreen
import com.dideat.app.ui.snack.SnackFlow
import com.dideat.app.ui.theme.LocalReduceMotion
import com.dideat.app.ui.today.TodayScreen
import com.dideat.app.ui.today.TodayViewModel
import java.time.LocalDate

enum class Tab(val label: String, val icon: ImageVector) {
  TODAY("Today", Icons.Rounded.Restaurant),
  INSIGHTS("Insights", Icons.Rounded.Insights),
  HISTORY("History", Icons.Rounded.CalendarMonth),
  SETTINGS("Settings", Icons.Rounded.Settings),
}

@Composable
fun AppRoot(outsideRequest: OutsideRequest?, onOutsideHandled: () -> Unit) {
  val context = LocalContext.current
  val app = context.app
  val todayVm: TodayViewModel = viewModel { TodayViewModel(app.repository, app.settings.flow) }
  var tab by rememberSaveable { mutableStateOf(Tab.TODAY) }
  var addingSnack by rememberSaveable { mutableStateOf(false) }
  val reduce = LocalReduceMotion.current

  AskForNotificationsOnce(context)

  LaunchedEffect(outsideRequest) {
    if (outsideRequest != null) {
      addingSnack = false
      tab = Tab.TODAY
    }
  }

  val openDay: (LocalDate) -> Unit = {
    todayVm.select(it)
    tab = Tab.TODAY
  }

  if (addingSnack) {
    val date by todayVm.selectedDate.collectAsStateWithLifecycle()
    BackHandler { addingSnack = false }
    SnackFlow(date = date, onClose = { addingSnack = false })
    return
  }

  BackHandler(enabled = tab != Tab.TODAY) { tab = Tab.TODAY }

  Scaffold(
    bottomBar = {
      NavigationBar {
        Tab.entries.forEach { t ->
          NavigationBarItem(
            selected = tab == t,
            onClick = {
              if (t == Tab.TODAY) todayVm.selectToday()
              tab = t
            },
            icon = { Icon(t.icon, contentDescription = null) },
            label = { Text(t.label) },
          )
        }
      }
    },
  ) { padding ->
    AnimatedContent(
      targetState = tab,
      transitionSpec = { fadeIn(tween(if (reduce) 0 else 220)) togetherWith fadeOut(tween(if (reduce) 0 else 120)) },
      modifier = Modifier.fillMaxSize(),
      label = "tab",
    ) { t ->
      when (t) {
        Tab.TODAY -> TodayScreen(todayVm, padding, onAddSnack = { addingSnack = true }, outsideRequest, onOutsideHandled)
        Tab.INSIGHTS -> InsightsScreen(padding, onOpenDay = openDay)
        Tab.HISTORY -> HistoryScreen(padding, onOpenDay = openDay)
        Tab.SETTINGS -> SettingsScreen(padding)
      }
    }
  }
}

/** Reminders are the reason for the permission, so ask on first launch only. */
@Composable
private fun AskForNotificationsOnce(context: Context) {
  if (Build.VERSION.SDK_INT < 33) return
  val prefs = context.getSharedPreferences("app", Context.MODE_PRIVATE)
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
  LaunchedEffect(Unit) {
    if (!prefs.getBoolean("asked_notifications", false) && !Reminders.canNotify(context)) {
      prefs.edit { putBoolean("asked_notifications", true) }
      launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
  }
}
