package com.dideat.app.reminder

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import com.dideat.app.MainActivity
import com.dideat.app.R
import com.dideat.app.app
import com.dideat.app.domain.MealStatus
import com.dideat.app.domain.MealType
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class OutsideRequest(val date: LocalDate, val type: MealType)

object Reminders {
  private const val CHANNEL = "meal_reminders"
  private const val EXTRA_TYPE = "type"
  private const val EXTRA_DATE = "date"
  private const val EXTRA_STATUS = "status"
  private const val EXTRA_OUTSIDE = "open_outside"

  fun createChannel(context: Context) {
    val channel = NotificationChannel(CHANNEL, "Meal reminders", NotificationManager.IMPORTANCE_DEFAULT).apply {
      description = "A nudge when a meal hasn't been logged yet"
    }
    context.getSystemService<NotificationManager>()!!.createNotificationChannel(channel)
  }

  /** (Re)sets one inexact alarm per enabled meal; disabled meals lose theirs. */
  suspend fun schedule(context: Context) {
    val settings = context.app.settings.flow.first()
    val alarms = context.getSystemService<AlarmManager>()!!
    val now = ZonedDateTime.now()
    for (type in MealType.entries) {
      val reminder = settings.reminders.getValue(type)
      val pending = remindIntent(context, type)
      if (reminder.enabled) {
        val at = nextTrigger(now, reminder.time).toInstant().toEpochMilli()
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
      } else {
        alarms.cancel(pending)
      }
    }
  }

  private fun remindIntent(context: Context, type: MealType) = PendingIntent.getBroadcast(
    context, type.ordinal,
    Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_TYPE, type.name),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
  )

  fun typeOf(intent: Intent): MealType? = intent.getStringExtra(EXTRA_TYPE)?.let { n -> MealType.entries.find { it.name == n } }

  fun canNotify(context: Context): Boolean =
    NotificationManagerCompat.from(context).areNotificationsEnabled() &&
      (Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

  private fun id(type: MealType) = 100 + type.ordinal

  fun cancel(context: Context, type: MealType) = NotificationManagerCompat.from(context).cancel(id(type))

  fun notify(context: Context, date: LocalDate, type: MealType) {
    if (!canNotify(context)) return
    fun action(status: MealStatus) = PendingIntent.getBroadcast(
      context, 10 + type.ordinal * 3 + status.ordinal,
      Intent(context, ActionReceiver::class.java)
        .putExtra(EXTRA_TYPE, type.name).putExtra(EXTRA_DATE, date.toEpochDay()).putExtra(EXTRA_STATUS, status.name),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val outside = PendingIntent.getActivity(
      context, 50 + type.ordinal,
      Intent(context, MainActivity::class.java)
        .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        .putExtra(EXTRA_OUTSIDE, true).putExtra(EXTRA_TYPE, type.name).putExtra(EXTRA_DATE, date.toEpochDay()),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val open = PendingIntent.getActivity(
      context, 60, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
    )
    val notification = NotificationCompat.Builder(context, CHANNEL)
      .setSmallIcon(R.drawable.ic_notification)
      .setContentTitle("Did you have ${type.label.lowercase()}?")
      .setContentText("Log it in one tap.")
      .setContentIntent(open)
      .setAutoCancel(true)
      .setCategory(NotificationCompat.CATEGORY_REMINDER)
      .addAction(0, "Home", action(MealStatus.HOME))
      .addAction(0, "Skipped", action(MealStatus.SKIPPED))
      .addAction(0, "Outside…", outside)
      .build()
    try {
      NotificationManagerCompat.from(context).notify(id(type), notification)
    } catch (_: SecurityException) {
      // Permission revoked between the check and the post.
    }
  }

  fun outsideRequest(intent: Intent?): OutsideRequest? {
    if (intent?.getBooleanExtra(EXTRA_OUTSIDE, false) != true) return null
    val type = typeOf(intent) ?: return null
    return OutsideRequest(LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_DATE, LocalDate.now().toEpochDay())), type)
  }

  internal fun action(intent: Intent): Triple<LocalDate, MealType, MealStatus>? {
    val type = typeOf(intent) ?: return null
    val status = intent.getStringExtra(EXTRA_STATUS)?.let { n -> MealStatus.entries.find { it.name == n } } ?: return null
    if (!intent.hasExtra(EXTRA_DATE)) return null
    return Triple(LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_DATE, 0)), type, status)
  }
}

/** Runs [block] off the main thread while keeping the receiver alive. */
internal fun BroadcastReceiver.runAsync(block: suspend () -> Unit) {
  val pending = goAsync()
  CoroutineScope(Dispatchers.IO).launch {
    try { block() } finally { pending.finish() }
  }
}
