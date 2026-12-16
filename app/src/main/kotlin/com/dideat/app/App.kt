package com.dideat.app

import android.app.Application
import android.content.Context
import androidx.glance.appwidget.updateAll
import com.dideat.app.data.Db
import com.dideat.app.data.Repository
import com.dideat.app.data.SettingsStore
import com.dideat.app.reminder.Reminders
import com.dideat.app.widget.TodayWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/** Manual DI: one database, repository and settings store per process. */
class App : Application() {
  val db by lazy { Db.open(this) }
  val repository by lazy { Repository(db) }
  val settings by lazy { SettingsStore(this) }
  val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

  override fun onCreate() {
    super.onCreate()
    Reminders.createChannel(this)
    scope.launch { Reminders.schedule(this@App) }
    // Every write happens in this process, so watching the table keeps the widget current.
    scope.launch { repository.logs.drop(1).collect { runCatching { TodayWidget().updateAll(this@App) } } }
  }
}

val Context.app: App get() = applicationContext as App
