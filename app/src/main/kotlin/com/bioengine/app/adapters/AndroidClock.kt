package com.bioengine.app.adapters

import com.bioengine.core.ports.Clock
import java.time.Instant
import java.time.ZoneId

class AndroidClock(
    private val zoneId: ZoneId = ZoneId.systemDefault()
) : Clock {
    override fun nowEpochMillis(): Long = System.currentTimeMillis()

    override fun todayIso(): String =
        Instant.ofEpochMilli(nowEpochMillis()).atZone(zoneId).toLocalDate().toString()

    override fun currentMinuteOfDay(): Int {
        val zdt = Instant.ofEpochMilli(nowEpochMillis()).atZone(zoneId)
        return zdt.hour * 60 + zdt.minute
    }
}
