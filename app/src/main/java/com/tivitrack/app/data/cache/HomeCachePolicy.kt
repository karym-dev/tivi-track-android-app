package com.tivitrack.app.data.cache

import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

object HomeCachePolicy {
    private const val DAILY_REFRESH_HOUR = 18
    private const val DAILY_REFRESH_MINUTE = 0
    private val WEEKLY_REFRESH_DAY = DayOfWeek.SUNDAY

    private fun lastDailyCutoffMillis(nowMillis: Long): Long {
        val zoneId = ZoneId.systemDefault()
        val nowZdt = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val todayCutoff = nowZdt.toLocalDate()
            .atTime(DAILY_REFRESH_HOUR, DAILY_REFRESH_MINUTE)
            .atZone(zoneId)
        val effectiveCutoff = if (!nowZdt.isBefore(todayCutoff)) {
            todayCutoff
        } else {
            todayCutoff.minusDays(1)
        }
        return effectiveCutoff.toInstant().toEpochMilli()
    }

    private fun lastWeeklyCutoffMillis(nowMillis: Long): Long {
        val zoneId = ZoneId.systemDefault()
        val nowZdt = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val candidateDate = nowZdt.toLocalDate()
            .with(TemporalAdjusters.previousOrSame(WEEKLY_REFRESH_DAY))
        val candidateCutoff = candidateDate
            .atTime(DAILY_REFRESH_HOUR, DAILY_REFRESH_MINUTE)
            .atZone(zoneId)
        val effectiveCutoff = if (!nowZdt.isBefore(candidateCutoff)) {
            candidateCutoff
        } else {
            candidateCutoff.minusWeeks(1)
        }
        return effectiveCutoff.toInstant().toEpochMilli()
    }

    fun needsDailyRefresh(
        lastDailySyncMillis: Long,
        nowMillis: Long
    ): Boolean = lastDailySyncMillis > nowMillis ||
        lastDailySyncMillis < lastDailyCutoffMillis(nowMillis)

    fun needsWeeklyRefresh(
        lastWeeklySyncMillis: Long,
        nowMillis: Long
    ): Boolean = lastWeeklySyncMillis > nowMillis ||
        lastWeeklySyncMillis < lastWeeklyCutoffMillis(nowMillis)
}
