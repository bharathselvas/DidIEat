package com.dideat.app

import com.dideat.app.backup.*
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AutoBackupTest {
  @get:Rule val tmp = TemporaryFolder()
  private val dec16 = LocalDate.of(2026, 12, 16)

  @Test fun autoName_isDated() {
    assertEquals("did-i-eat-auto-2026-12-16.json", autoName(dec16))
  }

  @Test fun filesToPrune_keepsNewestFourAutoOnly() {
    val autos = (1..6).map { autoName(dec16.minusWeeks(it.toLong())) }
    val names = autos.shuffled() + "did-i-eat-2026-12-01.json" + "notes.txt"
    assertEquals(autos.takeLast(2).toSet(), filesToPrune(names, keep = 4).toSet())
  }

  @Test fun writeRotated_sameDayOverwrites() {
    val dir = FileBackupDir(tmp.root)
    writeRotated(dir, "first", dec16)
    writeRotated(dir, "second", dec16)
    assertEquals(listOf(autoName(dec16)), dir.names())
    assertEquals("second", tmp.root.resolve(autoName(dec16)).readText())
  }

  @Test fun writeRotated_prunesAndLeavesManualExports() {
    val dir = FileBackupDir(tmp.root)
    dir.write("did-i-eat-2026-01-01.json", "manual")
    (0L..4L).forEach { writeRotated(dir, "w$it", dec16.plusWeeks(it)) }
    val left = dir.names()
    assertEquals(5, left.size)
    assertTrue("did-i-eat-2026-01-01.json" in left)
    assertFalse(autoName(dec16) in left)
  }

  @Test fun backupNow_missingFolder_recordsFailure() = runTest {
    assertFalse(backupNow({ "{}" }, folder = null, dirFor = { FileBackupDir(tmp.root) }, today = dec16))
    assertFalse(backupNow({ "{}" }, folder = "gone", dirFor = { throw IllegalStateException("revoked") }, today = dec16))
    assertTrue(backupNow({ "{}" }, folder = "ok", dirFor = { FileBackupDir(tmp.root) }, today = dec16))
    assertEquals(listOf(autoName(dec16)), FileBackupDir(tmp.root).names())
  }
}
