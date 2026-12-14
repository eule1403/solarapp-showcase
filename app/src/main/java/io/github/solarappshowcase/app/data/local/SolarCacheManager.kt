package io.github.solarappshowcase.app.data.local

import android.content.Context
import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.domain.model.HistoricalSolarDay
import io.github.solarappshowcase.app.domain.model.SystemStatus
import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import io.github.solarappshowcase.app.domain.model.SolarHistoryData
import io.github.solarappshowcase.app.util.TimeUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.LinkedHashMap
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Serializable
data class CachedDataPoint(
    val timestamp: Long,
    val value: Double
)

@Serializable
data class CachedDashboard(
    val dateIso: String,
    val power: Double? = null,
    val lastPacTimestampMillis: Long? = null,
    val yieldDay: Double? = null,
    val yieldTotal: Double? = null,
    val temp: Double? = null,
    val tempMin: Double? = null,
    val tempMinTimestampMillis: Long? = null,
    val tempMax: Double? = null,
    val tempMaxTimestampMillis: Long? = null,
    val efficiency: Double? = null,
    val efficiencyHistory: List<CachedDataPoint> = emptyList(),
    val curveActual: List<CachedDataPoint> = emptyList(),
    val curveForecast: List<CachedDataPoint> = emptyList(),
    val gridVoltage: List<CachedDataPoint> = emptyList(),
    val gridFrequency: List<CachedDataPoint> = emptyList(),
    val systemStatusCode: Int? = null,
    val systemStatusTimestampMillis: Long? = null,
    val alarmTimestampMs: Long? = null,
    val lastUpdatedMillis: Long? = null
)

@Serializable
data class CachedHistory(
    val historyMonth: List<CachedDataPoint> = emptyList(),
    val historyYear: List<CachedDataPoint> = emptyList(),
    val systemVersion: String? = null,
    val gridProfileVersion: String? = null
)

@Serializable
private data class CachedHistoricalSolarDay(
    val dateIso: String,
    val powerPoints: List<CachedDataPoint>,
    val yieldKwh: Double?,
    val peakWatt: Double?,
    val peakTimestampMillis: Long?
) {
    fun toDomain(): HistoricalSolarDay = HistoricalSolarDay(
        date = LocalDate.parse(dateIso),
        powerPoints = powerPoints.map { DataPoint(it.timestamp, it.value) },
        yieldKwh = yieldKwh,
        peakWatt = peakWatt,
        peakTimestampMillis = peakTimestampMillis
    )

    companion object {
        fun fromDomain(day: HistoricalSolarDay) = CachedHistoricalSolarDay(
            dateIso = day.date.toString(),
            powerPoints = day.powerPoints.map { CachedDataPoint(it.timestamp, it.value) },
            yieldKwh = day.yieldKwh,
            peakWatt = day.peakWatt,
            peakTimestampMillis = day.peakTimestampMillis
        )
    }
}

@Serializable
private data class CachedHistoricalSolarDays(
    val days: List<CachedHistoricalSolarDay> = emptyList()
)

internal class HistoricalDayLruCache(private val maxEntries: Int = 60) {
    private val entries = LinkedHashMap<LocalDate, HistoricalSolarDay>(16, 0.75f, true)

    fun get(date: LocalDate): HistoricalSolarDay? = entries[date]

    fun put(day: HistoricalSolarDay) {
        entries[day.date] = day
        while (entries.size > maxEntries) {
            entries.remove(entries.keys.first())
        }
    }

    fun restore(days: List<HistoricalSolarDay>) {
        entries.clear()
        days.takeLast(maxEntries).forEach(::put)
    }

    fun snapshot(): List<HistoricalSolarDay> = entries.values.toList()
}

class SolarCacheManager internal constructor(
    private val filesDir: File,
    clock: Clock = Clock.system(TimeUtils.LONDON_ZONE)
) {
    private val londonClock: Clock = clock.withZone(TimeUtils.LONDON_ZONE)

    @JvmOverloads
    constructor(
        context: Context,
        clock: Clock = Clock.system(TimeUtils.LONDON_ZONE)
    ) : this(context.filesDir, clock)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val dashboardCacheFile = File(filesDir, "dashboard_cache.json")
    private val historyCacheFile = File(filesDir, "history_cache.json")
    private val historicalDaysCacheFile = File(filesDir, "historical_days_cache.json")

    suspend fun loadHistoricalDay(date: LocalDate): HistoricalSolarDay? = withContext(Dispatchers.IO) {
        val today = LocalDate.now(londonClock)
        if (!date.isBefore(today)) return@withContext null

        historicalDaysMutex.withLock {
            try {
                val cache = readHistoricalDaysCache()
                val day = cache.get(date) ?: return@withLock null
                writeHistoricalDaysCache(cache)
                day
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                null
            }
        }
    }

    suspend fun saveHistoricalDay(day: HistoricalSolarDay) = withContext(Dispatchers.IO) {
        val today = LocalDate.now(londonClock)
        if (!day.date.isBefore(today)) return@withContext

        historicalDaysMutex.withLock {
            try {
                val cache = readHistoricalDaysCache()
                cache.put(day)
                writeHistoricalDaysCache(cache)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
    }

    private fun readHistoricalDaysCache(): HistoricalDayLruCache {
        val cache = HistoricalDayLruCache()
        if (!historicalDaysCacheFile.exists()) return cache

        val today = LocalDate.now(londonClock)
        val days = decodeHistoricalDays(historicalDaysCacheFile.readText(), json, today) {
            writeHistoricalDaysCache(cache)
        }
        cache.restore(days.filter { it.date.isBefore(today) })
        return cache
    }

    private fun writeHistoricalDaysCache(cache: HistoricalDayLruCache) {
        writeTextAtomically(historicalDaysCacheFile, encodeHistoricalDays(cache, json))
    }

    suspend fun loadDashboard(): SolarDashboardData? = withContext(Dispatchers.IO) {
        dashboardMutex.withLock {
            try {
                if (!dashboardCacheFile.exists()) return@withLock null
                val content = dashboardCacheFile.readText()
                val cached = json.decodeFromString<CachedDashboard>(content)

                val todayIso = LocalDate.now(londonClock).toString()
                if (cached.dateIso != todayIso) return@withLock null

                SystemStatus.normalizeDashboard(SolarDashboardData(
                    power = cached.power,
                    lastPacTimestamp = cached.lastPacTimestampMillis?.let { Instant.ofEpochMilli(it) },
                    yieldDay = cached.yieldDay,
                    yieldTotal = cached.yieldTotal,
                    temp = cached.temp,
                    tempMin = cached.tempMin,
                    tempMinTimestampMillis = cached.tempMinTimestampMillis,
                    tempMax = cached.tempMax,
                    tempMaxTimestampMillis = cached.tempMaxTimestampMillis,
                    efficiency = cached.efficiency,
                    efficiencyHistory = cached.efficiencyHistory.map { DataPoint(it.timestamp, it.value) },
                    curveActual = cached.curveActual.map { DataPoint(it.timestamp, it.value) },
                    curveForecast = cached.curveForecast.map { DataPoint(it.timestamp, it.value) },
                    gridVoltage = cached.gridVoltage.map { DataPoint(it.timestamp, it.value) },
                    gridFrequency = cached.gridFrequency.map { DataPoint(it.timestamp, it.value) },
                    systemStatusCode = cached.systemStatusCode,
                    systemStatusTimestampMillis = cached.systemStatusTimestampMillis,
                    alarmTimestampMs = cached.alarmTimestampMs,
                    lastUpdated = cached.lastUpdatedMillis?.let { Instant.ofEpochMilli(it) }
                ), londonClock)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                null
            }
        }
    }

    suspend fun saveDashboard(
        data: SolarDashboardData,
        requestDate: LocalDate = LocalDate.now(londonClock)
    ) = withContext(Dispatchers.IO) {
        dashboardMutex.withLock {
            try {
                val normalizedData = SystemStatus.normalizeDashboard(data, londonClock)
                val cached = CachedDashboard(
                    dateIso = requestDate.toString(),
                    power = normalizedData.power,
                    lastPacTimestampMillis = normalizedData.lastPacTimestamp?.toEpochMilli(),
                    yieldDay = normalizedData.yieldDay,
                    yieldTotal = normalizedData.yieldTotal,
                    temp = normalizedData.temp,
                    tempMin = normalizedData.tempMin,
                    tempMinTimestampMillis = normalizedData.tempMinTimestampMillis,
                    tempMax = normalizedData.tempMax,
                    tempMaxTimestampMillis = normalizedData.tempMaxTimestampMillis,
                    efficiency = normalizedData.efficiency,
                    efficiencyHistory = normalizedData.efficiencyHistory.map { CachedDataPoint(it.timestamp, it.value) },
                    curveActual = normalizedData.curveActual.map { CachedDataPoint(it.timestamp, it.value) },
                    curveForecast = normalizedData.curveForecast.map { CachedDataPoint(it.timestamp, it.value) },
                    gridVoltage = normalizedData.gridVoltage.map { CachedDataPoint(it.timestamp, it.value) },
                    gridFrequency = normalizedData.gridFrequency.map { CachedDataPoint(it.timestamp, it.value) },
                    systemStatusCode = normalizedData.systemStatusCode,
                    systemStatusTimestampMillis = normalizedData.systemStatusTimestampMillis,
                    alarmTimestampMs = normalizedData.alarmTimestampMs,
                    lastUpdatedMillis = normalizedData.lastUpdated?.toEpochMilli() ?: londonClock.millis()
                )
                val jsonStr = json.encodeToString(cached)
                writeTextAtomically(dashboardCacheFile, jsonStr)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
    }

    suspend fun loadHistory(): SolarHistoryData? = withContext(Dispatchers.IO) {
        historyMutex.withLock {
            try {
                if (!historyCacheFile.exists()) return@withLock null
                val content = historyCacheFile.readText()
                val cached = json.decodeFromString<CachedHistory>(content)

                SolarHistoryData(
                    historyMonth = cached.historyMonth.takeLast(31).map { DataPoint(it.timestamp, it.value) },
                    historyYear = cached.historyYear.takeLast(12).map { DataPoint(it.timestamp, it.value) },
                    systemVersion = cached.systemVersion,
                    gridProfileVersion = cached.gridProfileVersion
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                null
            }
        }
    }

    suspend fun saveHistory(data: SolarHistoryData) = withContext(Dispatchers.IO) {
        historyMutex.withLock {
            try {
                val cached = CachedHistory(
                    historyMonth = data.historyMonth.takeLast(31).map { CachedDataPoint(it.timestamp, it.value) },
                    historyYear = data.historyYear.takeLast(12).map { CachedDataPoint(it.timestamp, it.value) },
                    systemVersion = data.systemVersion,
                    gridProfileVersion = data.gridProfileVersion
                )
                val jsonStr = json.encodeToString(cached)
                writeTextAtomically(historyCacheFile, jsonStr)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
    }

    companion object {
        private val dashboardMutex = Mutex()
        private val historyMutex = Mutex()
        private val historicalDaysMutex = Mutex()
    }
}

internal fun writeTextAtomically(targetFile: File, content: String) {
    val parentDir = targetFile.parentFile
    if (parentDir != null && !parentDir.exists()) {
        parentDir.mkdirs()
    }
    val tempFile = File.createTempFile("${targetFile.name}.", ".tmp", parentDir)
    try {
        tempFile.writeText(content)
        try {
            Files.move(
                tempFile.toPath(),
                targetFile.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: IOException) {
            if (!tempFile.renameTo(targetFile)) {
                Files.move(
                    tempFile.toPath(),
                    targetFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
                )
            }
        }
    } finally {
        if (tempFile.exists()) {
            tempFile.delete()
        }
    }
}

internal fun decodeHistoricalDays(
    content: String,
    json: Json,
    today: LocalDate = LocalDate.now(TimeUtils.LONDON_ZONE),
    onCorrupt: () -> Unit
): List<HistoricalSolarDay> {
    val stored = try {
        json.decodeFromString<CachedHistoricalSolarDays>(content)
    } catch (_: Exception) {
        onCorrupt()
        return emptyList()
    }
    return stored.days.mapNotNull { entry ->
        runCatching { entry.toDomain() }.getOrNull()
            ?.takeIf { it.date.isBefore(today) }
    }
}

internal fun encodeHistoricalDays(cache: HistoricalDayLruCache, json: Json): String {
    val stored = CachedHistoricalSolarDays(
        days = cache.snapshot().map(CachedHistoricalSolarDay::fromDomain)
    )
    return json.encodeToString(stored)
}
