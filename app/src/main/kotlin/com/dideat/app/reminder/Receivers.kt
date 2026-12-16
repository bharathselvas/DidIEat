package com.dideat.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dideat.app.app
import java.time.LocalDate

/** Fires at a meal's reminder time; only nags if that meal is still unlogged. */
class ReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) = runAsync {
    val type = Reminders.typeOf(intent)
    if (type != null) {
      val today = LocalDate.now()
      if (context.app.repository.status(today, type) == null) Reminders.notify(context, today, type)
    }
    Reminders.schedule(context)
  }
}

/** The Home / Skipped buttons on a reminder. */
class ActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) = runAsync {
    val (date, type, status) = Reminders.action(intent) ?: return@runAsync
    context.app.repository.setMeal(date, type, status)
    Reminders.cancel(context, type)
  }
}

/** Alarms are lost on reboot and drift on clock or zone changes. */
class RescheduleReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action !in ACTIONS) return
    runAsync { Reminders.schedule(context) }
  }

  private companion object {
    val ACTIONS = setOf(
      Intent.ACTION_BOOT_COMPLETED,
      Intent.ACTION_TIME_CHANGED,
      Intent.ACTION_TIMEZONE_CHANGED,
      Intent.ACTION_MY_PACKAGE_REPLACED,
    )
  }
}
