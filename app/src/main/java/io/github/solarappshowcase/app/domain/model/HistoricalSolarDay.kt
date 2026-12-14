package io.github.solarappshowcase.app.domain.model

import androidx.compose.runtime.Immutable
import java.time.LocalDate

@Immutable
data class HistoricalSolarDay(
    val date: LocalDate,
    val powerPoints: List<DataPoint>,
    val yieldKwh: Double?,
    val peakWatt: Double?,
    val peakTimestampMillis: Long?
)
