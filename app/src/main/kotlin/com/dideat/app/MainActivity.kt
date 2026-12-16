package com.dideat.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.dideat.app.reminder.OutsideRequest
import com.dideat.app.reminder.Reminders
import com.dideat.app.ui.AppRoot
import com.dideat.app.ui.theme.DidIEatTheme

class MainActivity : ComponentActivity() {
  /** Set when the "Outside" action of a reminder opened the app. */
  private val outsideRequest = mutableStateOf<OutsideRequest?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    if (savedInstanceState == null) handle(intent)
    setContent {
      DidIEatTheme {
        AppRoot(outsideRequest = outsideRequest.value, onOutsideHandled = { outsideRequest.value = null })
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    handle(intent)
  }

  private fun handle(intent: Intent?) {
    Reminders.outsideRequest(intent)?.let {
      Reminders.cancel(this, it.type)
      outsideRequest.value = it
    }
  }
}
