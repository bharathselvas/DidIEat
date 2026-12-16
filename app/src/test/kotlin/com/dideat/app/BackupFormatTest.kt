package com.dideat.app

import com.dideat.app.data.*
import com.dideat.app.domain.MealType
import java.time.LocalTime
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackupFormatTest {
  @Test fun decodesV1WithoutSettings() {
    val v1 = """{"version":1,"logs":[],"items":[],"foods":[],"places":[],"products":[],"snacks":[]}"""
    assertNull(Json.decodeFromString(BackupData.serializer(), v1).settings)
  }

  @Test fun v2RoundTrip() {
    val data = BackupData(
      2, emptyList(), emptyList(), emptyList(), emptyList(), emptyList(), emptyList(),
      BackupSettings(mapOf(MealType.LUNCH to BackupReminder(false, 14 * 60 + 30)), "$", 200, 500000),
    )
    val json = Json.encodeToString(BackupData.serializer(), data)
    assertEquals(data, Json.decodeFromString(BackupData.serializer(), json))
  }

  @Test fun settingsToBackupAndBack() {
    val s = Settings(symbol = "€", sugarLimitG = 150, budgetPaise = 123400)
    val b = s.toBackup()
    assertEquals(MealType.entries.size, b.reminders.size)
    assertEquals(BackupReminder(true, 15 * 60), b.reminders[MealType.LUNCH])
    assertEquals(s, b.toSettings())
    assertEquals(LocalTime.of(14, 30), BackupSettings(mapOf(MealType.LUNCH to BackupReminder(false, 870)), "$", 0, 0).toSettings().reminders.getValue(MealType.LUNCH).time)
  }
}
