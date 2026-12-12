package org.neteinstein.perfsentient.core.data.source

import android.app.usage.UsageStatsManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.neteinstein.perfsentient.core.model.StandbyBucket

class UsageStatsMappingTest {
    @Test
    fun `standby buckets map onto the domain buckets, including OEM values in between`() {
        assertNull(standbyBucketOf(0))
        assertEquals(StandbyBucket.ACTIVE, standbyBucketOf(5)) // exempt
        assertEquals(StandbyBucket.ACTIVE, standbyBucketOf(UsageStatsManager.STANDBY_BUCKET_ACTIVE))
        assertEquals(StandbyBucket.WORKING_SET, standbyBucketOf(UsageStatsManager.STANDBY_BUCKET_WORKING_SET))
        assertEquals(StandbyBucket.FREQUENT, standbyBucketOf(25))
        assertEquals(StandbyBucket.FREQUENT, standbyBucketOf(UsageStatsManager.STANDBY_BUCKET_FREQUENT))
        assertEquals(StandbyBucket.RARE, standbyBucketOf(UsageStatsManager.STANDBY_BUCKET_RARE))
        assertEquals(StandbyBucket.RESTRICTED, standbyBucketOf(UsageStatsManager.STANDBY_BUCKET_RESTRICTED))
        assertEquals(StandbyBucket.RESTRICTED, standbyBucketOf(50)) // never used
    }
}
