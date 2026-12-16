package com.dideat.app.backup

import java.io.File
import kotlin.coroutines.cancellation.CancellationException
import java.time.LocalDate

/** The few file operations a rotating backup needs, so the rotation can be tested without Android. */
interface BackupDir {
  fun names(): List<String>
  fun write(name: String, text: String)
  fun delete(name: String)
}

class FileBackupDir(private val dir: File) : BackupDir {
  override fun names() = dir.list()?.sorted().orEmpty()
  override fun write(name: String, text: String) = dir.resolve(name).writeText(text)
  override fun delete(name: String) { dir.resolve(name).delete() }
}

private val AUTO = Regex("""did-i-eat-auto-\d{4}-\d{2}-\d{2}\.json""")

fun autoName(date: LocalDate) = "did-i-eat-auto-$date.json"

/** The automatic backups beyond the newest [keep]. Other files, manual exports included, are never touched. */
fun filesToPrune(names: List<String>, keep: Int = 4): List<String> =
  names.filter { AUTO.matches(it) }.sortedDescending().drop(keep)

/** Writes today's backup (replacing one already made today), then removes the oldest beyond [keep]. */
fun writeRotated(dir: BackupDir, json: String, today: LocalDate, keep: Int = 4) {
  dir.write(autoName(today), json)
  filesToPrune(dir.names(), keep).forEach(dir::delete)
}

/** One backup run. False, never an exception, when there's no folder or it can't be written. */
suspend fun backupNow(json: suspend () -> String, folder: String?, dirFor: (String) -> BackupDir, today: LocalDate): Boolean {
  if (folder == null) return false
  return try {
    writeRotated(dirFor(folder), json(), today)
    true
  } catch (e: CancellationException) {
    throw e
  } catch (e: Exception) {
    false
  }
}
