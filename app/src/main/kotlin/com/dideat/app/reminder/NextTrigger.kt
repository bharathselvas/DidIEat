package com.dideat.app.reminder

import java.time.LocalTime
import java.time.ZonedDateTime

fun nextTrigger(now: ZonedDateTime, time: LocalTime): ZonedDateTime {
  val today = now.with(time)
  return if (today.isAfter(now)) today else now.plusDays(1).with(time)
}
