package com.arsh.keepby.data.db

import com.arsh.keepby.domain.reminder.RepeatSchedule
import com.arsh.keepby.domain.reminder.RepeatUnit
import java.time.LocalDate

fun CaptureEntity.schedule(): RepeatSchedule? {
    val unit = RepeatUnit.entries.find { it.name == repeatUnit } ?: return null
    val interval = repeatInterval?.takeIf { it in 1..365 } ?: return null
    return RepeatSchedule(LocalDate.ofEpochDay(anchorDay ?: return null), unit, interval)
}
