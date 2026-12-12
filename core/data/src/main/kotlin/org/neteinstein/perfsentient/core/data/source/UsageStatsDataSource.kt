package org.neteinstein.perfsentient.core.data.source

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import org.neteinstein.perfsentient.core.model.AppUsage
import org.neteinstein.perfsentient.core.model.StandbyBucket
import org.neteinstein.perfsentient.core.model.UsageEventRecord
import org.neteinstein.perfsentient.core.model.UsageEventType

/** Thin wrapper over [UsageStatsManager]; requires the Usage access special permission. */
class UsageStatsDataSource(private val usageStatsManager: UsageStatsManager) {

    fun appUsage(startMs: Long, endMs: Long): List<AppUsage> = runCatching {
        usageStatsManager.queryAndAggregateUsageStats(startMs, endMs).values.map { stats ->
            AppUsage(
                packageName = stats.packageName,
                foregroundTimeMs = stats.totalTimeInForeground,
                foregroundServiceTimeMs = stats.totalTimeForegroundServiceUsed,
                lastTimeUsed = stats.lastTimeUsed,
            )
        }
    }.getOrDefault(emptyList())

    /** Last time each app was used in the range; apps with no recorded use are left out. */
    fun lastUsed(startMs: Long, endMs: Long): Map<String, Long> = runCatching {
        usageStatsManager.queryAndAggregateUsageStats(startMs, endMs)
            .mapValues { (_, stats) -> stats.lastTimeUsed }
            .filterValues { it > 0L }
    }.getOrDefault(emptyMap())

    fun events(startMs: Long, endMs: Long): List<UsageEventRecord> {
        val events = runCatching { usageStatsManager.queryEvents(startMs, endMs) }.getOrNull() ?: return emptyList()
        val result = ArrayList<UsageEventRecord>(INITIAL_CAPACITY)
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val type = mapType(event.eventType) ?: continue
            val bucket = if (type == UsageEventType.STANDBY_BUCKET_CHANGED) standbyBucketOf(event.appStandbyBucket) else null
            result += UsageEventRecord(event.packageName, type, event.timeStamp, bucket)
        }
        return result
    }

    private fun mapType(type: Int): UsageEventType? = when (type) {
        UsageEvents.Event.ACTIVITY_RESUMED -> UsageEventType.ACTIVITY_RESUMED
        UsageEvents.Event.ACTIVITY_PAUSED -> UsageEventType.ACTIVITY_PAUSED
        UsageEvents.Event.FOREGROUND_SERVICE_START -> UsageEventType.FOREGROUND_SERVICE_START
        UsageEvents.Event.FOREGROUND_SERVICE_STOP -> UsageEventType.FOREGROUND_SERVICE_STOP
        UsageEvents.Event.SCREEN_INTERACTIVE -> UsageEventType.SCREEN_INTERACTIVE
        UsageEvents.Event.SCREEN_NON_INTERACTIVE -> UsageEventType.SCREEN_NON_INTERACTIVE
        UsageEvents.Event.KEYGUARD_SHOWN -> UsageEventType.KEYGUARD_SHOWN
        UsageEvents.Event.KEYGUARD_HIDDEN -> UsageEventType.KEYGUARD_HIDDEN
        UsageEvents.Event.STANDBY_BUCKET_CHANGED -> UsageEventType.STANDBY_BUCKET_CHANGED
        else -> null
    }

    private companion object {
        const val INITIAL_CAPACITY = 4_096
    }
}

/**
 * Maps UsageStatsManager.STANDBY_BUCKET_* onto [StandbyBucket]. The values are spaced so OEMs can
 * add buckets in between, hence ranges; "exempt" (5) counts as active and "never" (50) as restricted.
 */
internal fun standbyBucketOf(bucket: Int): StandbyBucket? = when {
    bucket <= 0 -> null
    bucket <= UsageStatsManager.STANDBY_BUCKET_ACTIVE -> StandbyBucket.ACTIVE
    bucket <= UsageStatsManager.STANDBY_BUCKET_WORKING_SET -> StandbyBucket.WORKING_SET
    bucket <= UsageStatsManager.STANDBY_BUCKET_FREQUENT -> StandbyBucket.FREQUENT
    bucket <= UsageStatsManager.STANDBY_BUCKET_RARE -> StandbyBucket.RARE
    else -> StandbyBucket.RESTRICTED
}
