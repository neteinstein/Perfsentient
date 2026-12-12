package org.neteinstein.perfsentient.core.data

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.neteinstein.perfsentient.core.data.local.ALL_MIGRATIONS
import org.neteinstein.perfsentient.core.data.local.PerfsentienceDatabase
import org.neteinstein.perfsentient.core.data.local.entity.NotificationCountEntity
import org.neteinstein.perfsentient.core.data.local.entity.ResponsivenessSampleEntity
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Builds a real version-1 database from the exported schema, then lets Room open it with the
 * migrations. Room validates the migrated schema against the entities and throws if they differ.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class DatabaseMigrationTest {
    private val context = RuntimeEnvironment.getApplication()
    private val dbFile: File get() = context.getDatabasePath(PerfsentienceDatabase.NAME)

    @After
    fun tearDown() {
        context.deleteDatabase(PerfsentienceDatabase.NAME)
    }

    @Test
    fun `migrating from 1 keeps reports and moves daily notification counts to hourly buckets`() = runTest {
        createDatabase(version = 1) { db ->
            db.execSQL("INSERT INTO notification_counts(day, packageName, count) VALUES('2026-11-16', 'spam', 42)")
            db.execSQL("INSERT INTO reports(day, generatedAt, score, payload) VALUES('2026-11-16', 1, 90, '{}')")
        }

        val database = openWithMigrations()
        try {
            val dayStart = LocalDate.of(2026, 11, 16).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            assertEquals(
                listOf(NotificationCountEntity(dayStart, "spam", 42)),
                database.notificationCountDao().between(dayStart, dayStart),
            )
            assertEquals("2026-11-16", database.reportDao().observeLatest().first()?.day)
        } finally {
            database.close()
        }
    }

    @Test
    fun `migration 2 to 3 keeps vital samples and adds an empty charge counter`() = runTest {
        createDatabase(version = 2) { db ->
            db.execSQL(
                "INSERT INTO vital_samples(timestamp, batteryPercent, isCharging, batteryTemperatureC, isScreenOn, thermalStatus, " +
                    "availableMemoryBytes, totalMemoryBytes, isLowMemory) VALUES(1000, 80, 0, 30.5, 1, 0, 2000, 8000, 0)",
            )
        }

        val database = openWithMigrations()
        try {
            val dao = database.vitalSampleDao()
            val migrated = dao.between(0, 2_000).single()
            assertEquals(80, migrated.batteryPercent)
            assertNull(migrated.chargeCounterUah)

            dao.insert(migrated.copy(timestamp = 1_500, chargeCounterUah = 3_000_000))
            assertEquals(3_000_000L, dao.between(1_500, 1_500).single().chargeCounterUah)
        } finally {
            database.close()
        }
    }

    @Test
    fun `migration 3 to 4 keeps vital samples and adds the responsiveness table`() = runTest {
        createDatabase(version = 3) { db ->
            db.execSQL(
                "INSERT INTO vital_samples(timestamp, batteryPercent, isCharging, batteryTemperatureC, isScreenOn, thermalStatus, " +
                    "availableMemoryBytes, totalMemoryBytes, isLowMemory, chargeCounterUah) " +
                    "VALUES(1000, 80, 0, 30.5, 1, 0, 2000, 8000, 0, 3000000)",
            )
        }

        val database = openWithMigrations()
        try {
            assertEquals(3_000_000L, database.vitalSampleDao().between(0, 2_000).single().chargeCounterUah)

            val dao = database.responsivenessSampleDao()
            dao.insert(ResponsivenessSampleEntity(timestamp = 1_000, frameCount = 400, jankyFrameCount = 12, startupMs = 900))
            dao.insert(ResponsivenessSampleEntity(timestamp = 2_000, frameCount = 50, jankyFrameCount = 0, startupMs = null))
            assertEquals(listOf(900L, null), dao.between(0, 3_000).map { it.startupMs })

            dao.deleteOlderThan(1_500)
            assertEquals(listOf(2_000L), dao.between(0, 3_000).map { it.timestamp })
        } finally {
            database.close()
        }
    }

    private fun openWithMigrations(): PerfsentienceDatabase =
        Room.databaseBuilder(context, PerfsentienceDatabase::class.java, PerfsentienceDatabase.NAME)
            .addMigrations(*ALL_MIGRATIONS)
            .allowMainThreadQueries()
            .build()

    private fun createDatabase(version: Int, seed: (SQLiteDatabase) -> Unit) {
        val schema = Json.parseToJsonElement(File("$SCHEMAS/$version.json").readText()).jsonObject.getValue("database").jsonObject
        dbFile.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { db ->
            schema.getValue("entities").jsonArray.map { it.jsonObject }.forEach { entity ->
                val table = entity.string("tableName")
                db.execSQL(entity.string("createSql").replace(TABLE_PLACEHOLDER, table))
                entity["indices"]?.jsonArray?.forEach { index ->
                    db.execSQL(index.jsonObject.string("createSql").replace(TABLE_PLACEHOLDER, table))
                }
            }
            schema.getValue("setupQueries").jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            seed(db)
            db.version = version
        }
    }

    private fun JsonObject.string(key: String): String = getValue(key).jsonPrimitive.content

    private companion object {
        const val SCHEMAS = "schemas/org.neteinstein.perfsentient.core.data.local.PerfsentienceDatabase"
        const val TABLE_PLACEHOLDER = "\${TABLE_NAME}"
    }
}
