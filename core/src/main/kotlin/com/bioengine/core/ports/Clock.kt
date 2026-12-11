package com.bioengine.core.ports

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

interface Clock {
    fun nowEpochMillis(): Long
    fun todayIso(): String
    fun currentMinuteOfDay(): Int
}

class SystemClock(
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

class FixedClock(
    private var epochMillis: Long,
    private val zoneId: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
) : Clock {
    override fun nowEpochMillis(): Long = epochMillis

    override fun todayIso(): String =
        Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate().toString()

    override fun currentMinuteOfDay(): Int {
        val zdt = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        return zdt.hour * 60 + zdt.minute
    }

    fun setDateTime(dateIso: String, hour: Int, minute: Int) {
        val date = LocalDate.parse(dateIso)
        epochMillis = ZonedDateTime.of(
            date.year, date.monthValue, date.dayOfMonth, hour, minute, 0, 0, zoneId
        ).toInstant().toEpochMilli()
    }

    fun advanceMillis(deltaMs: Long) {
        epochMillis += deltaMs
    }
}
