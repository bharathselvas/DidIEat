package com.dideat.app.backup

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dideat.app.app
import com.dideat.app.data.toBackup
import java.time.LocalDate
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/** A folder the user picked through the system picker; throws if it's gone or no longer writable. */
class DocumentBackupDir(private val context: Context, tree: Uri) : BackupDir {
  private val root = DocumentFile.fromTreeUri(context, tree)?.takeIf { it.exists() && it.canWrite() }
    ?: error("Backup folder is missing or not writable")

  override fun names() = root.listFiles().mapNotNull { it.name }

  override fun write(name: String, text: String) {
    val file = root.findFile(name) ?: root.createFile("application/json", name) ?: error("Couldn't create $name")
    context.contentResolver.openOutputStream(file.uri, "wt")!!.use { it.write(text.toByteArray()) }
  }

  override fun delete(name: String) { root.findFile(name)?.delete() }
}

object AutoBackup {
  private const val WEEKLY = "auto-backup"
  private const val NOW = "auto-backup-now"

  /** Weekly from now on, plus one run straight away so the user sees the first file. */
  fun schedule(context: Context) {
    val work = WorkManager.getInstance(context)
    work.enqueueUniquePeriodicWork(WEEKLY, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<AutoBackupWorker>(7, TimeUnit.DAYS).build())
    work.enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<AutoBackupWorker>().build())
  }

  fun cancel(context: Context) {
    WorkManager.getInstance(context).apply { cancelUniqueWork(WEEKLY); cancelUniqueWork(NOW) }
  }

  /** Backs up everything, settings included, and records the outcome for the Settings screen. */
  suspend fun runOnce(context: Context): Boolean {
    val app = context.app
    val settings = app.settings.flow.first()
    if (!settings.autoBackup.enabled) return true
    val ok = backupNow(
      json = { app.repository.exportJson(settings.toBackup()) },
      folder = settings.autoBackup.folder,
      dirFor = { DocumentBackupDir(context, it.toUri()) },
      today = LocalDate.now(),
    )
    app.settings.recordAutoBackup(ok, System.currentTimeMillis())
    return ok
  }
}

class AutoBackupWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result = if (AutoBackup.runOnce(applicationContext)) Result.success() else Result.failure()
}
