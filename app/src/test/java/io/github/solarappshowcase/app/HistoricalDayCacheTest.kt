package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.data.local.HistoricalDayLruCache
import io.github.solarappshowcase.app.data.local.SolarCacheManager
import io.github.solarappshowcase.app.data.local.decodeHistoricalDays
import io.github.solarappshowcase.app.data.local.encodeHistoricalDays
import io.github.solarappshowcase.app.data.local.writeTextAtomically
import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.domain.model.HistoricalSolarDay
import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlinx.serialization.json.Json
import java.nio.file.Files
import java.time.Instant
import java.time.LocalDate

class HistoricalDayCacheTest {

    @Test
    fun corruptedHistoryJsonIsReplacedWithWritableEmptyCache() {
        val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
        var repairedContent: String? = null
        val recoveredDays = decodeHistoricalDays("{ malformed", json) {
            repairedContent = encodeHistoricalDays(HistoricalDayLruCache(), json)
        }

        assertEquals(emptyList<HistoricalSolarDay>(), recoveredDays)
        val restoredCache = HistoricalDayLruCache().apply {
            restore(decodeHistoricalDays(requireNotNull(repairedContent), json) {
                throw AssertionError("Repaired JSON should decode successfully")
            })
        }
        val day = HistoricalSolarDay(LocalDate.of(2026, 1, 1), emptyList(), null, null, null)
        restoredCache.put(day)
        val savedContent = encodeHistoricalDays(restoredCache, json)
        assertEquals(listOf(day), decodeHistoricalDays(savedContent, json) {
            throw AssertionError("Saved JSON should decode successfully")
        })
    }

    @Test
    fun cacheSupportsHitMissAndEvictsLeastRecentlyUsedAtSixtyDays() {
        val cache = HistoricalDayLruCache()
        val firstDate = LocalDate.of(2026, 1, 1)
        val days = (0 until 60).map { offset ->
            HistoricalSolarDay(
                date = firstDate.plusDays(offset.toLong()),
                powerPoints = listOf(DataPoint(offset.toLong(), offset.toDouble())),
                yieldKwh = offset / 1000.0,
                peakWatt = offset.toDouble(),
                peakTimestampMillis = offset.toLong()
            )
        }
        days.forEach(cache::put)

        assertNull(cache.get(firstDate.minusDays(1)))
        assertEquals(days.first(), cache.get(firstDate))
        cache.put(
            HistoricalSolarDay(
                date = firstDate.plusDays(60),
                powerPoints = emptyList(),
                yieldKwh = 0.0,
                peakWatt = null,
                peakTimestampMillis = null
            )
        )

        assertNotNull(cache.get(firstDate))
        assertNull(cache.get(firstDate.plusDays(1)))
        assertEquals(60, cache.snapshot().size)
    }

    @Test
    fun restoreKeepsOnlyMostRecentSixtyEntriesInStoredOrder() {
        val cache = HistoricalDayLruCache()
        val date = LocalDate.of(2026, 1, 1)
        val days = (0..60).map { offset ->
            HistoricalSolarDay(date.plusDays(offset.toLong()), emptyList(), null, null, null)
        }

        cache.restore(days)

        assertNull(cache.get(date))
        assertNotNull(cache.get(date.plusDays(60)))
        assertEquals(60, cache.snapshot().size)
    }

    @Test
    fun atomicWriteReplacesTargetWithoutLeavingTempFilesAndCacheRoundTrips() = runBlocking {
        val tempDir = Files.createTempDirectory("solar_cache_test").toFile()
        try {
            val targetFile = tempDir.resolve("dashboard_cache.json")
            writeTextAtomically(targetFile, """{"initial":true}""")
            writeTextAtomically(targetFile, """{"updated":true}""")

            assertEquals("""{"updated":true}""", targetFile.readText())
            assertEquals(listOf("dashboard_cache.json"), tempDir.list()?.toList())

            val manager = SolarCacheManager(tempDir)
            val saved = SolarDashboardData(
                power = 210.5,
                yieldDay = 890.0,
                lastUpdated = Instant.ofEpochMilli(1_764_000_000_000L)
            )
            manager.saveDashboard(saved)
            val loaded = manager.loadDashboard()
            assertEquals(210.5, requireNotNull(loaded?.power), 0.001)
            assertEquals(890.0, requireNotNull(loaded?.yieldDay), 0.001)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun cacheManagerPropagatesCancellationException() = runBlocking {
        val tempDir = Files.createTempDirectory("solar_cache_cancel_test").toFile()
        try {
            val manager = SolarCacheManager(tempDir)
            val cancelledJob = Job().apply { cancel() }
            var cancellationThrown = false
            try {
                kotlinx.coroutines.withContext(cancelledJob) {
                    manager.loadDashboard()
                }
            } catch (_: CancellationException) {
                cancellationThrown = true
            }
            assertTrue(cancellationThrown)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
