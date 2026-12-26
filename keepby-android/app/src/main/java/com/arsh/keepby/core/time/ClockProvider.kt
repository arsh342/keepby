package com.arsh.keepby.core.time

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

interface ClockProvider {
    fun nowEpochMs(): Long
    fun today(zoneId: ZoneId = ZoneId.systemDefault()): LocalDate
}

class SystemClockProvider : ClockProvider {
    override fun nowEpochMs(): Long = System.currentTimeMillis()
    override fun today(zoneId: ZoneId): LocalDate = Instant.ofEpochMilli(nowEpochMs()).atZone(zoneId).toLocalDate()
}
