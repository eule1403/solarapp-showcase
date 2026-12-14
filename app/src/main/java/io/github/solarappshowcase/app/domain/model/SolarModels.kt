package io.github.solarappshowcase.app.domain.model

import androidx.compose.runtime.Immutable
import java.time.Instant

@Immutable
data class DataPoint(
    val timestamp: Long, // Epoch millis
    val value: Double
)

@Immutable
data class SolarDashboardData(
    val power: Double? = null,
    val lastPacTimestamp: Instant? = null,
    val yieldDay: Double? = null,
    val yieldTotal: Double? = null,
    val temp: Double? = null,
    val tempMin: Double? = null,
    val tempMinTimestampMillis: Long? = null,
    val tempMax: Double? = null,
    val tempMaxTimestampMillis: Long? = null,
    val efficiency: Double? = null,
    val efficiencyHistory: List<DataPoint> = emptyList(),
    val curveActual: List<DataPoint> = emptyList(),
    val curveForecast: List<DataPoint> = emptyList(),
    val gridVoltage: List<DataPoint> = emptyList(),
    val gridFrequency: List<DataPoint> = emptyList(),
    val systemStatusCode: Int? = null,
    val systemStatusTimestampMillis: Long? = null,
    val alarmTimestampMs: Long? = null,
    val lastUpdated: Instant? = null
)

@Immutable
data class SolarHistoryData(
    val historyMonth: List<DataPoint> = emptyList(),
    val historyYear: List<DataPoint> = emptyList(),
    val systemVersion: String? = null,
    val gridProfileVersion: String? = null
)
