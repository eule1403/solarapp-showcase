package io.github.solarappshowcase.app.presentation.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.solarappshowcase.app.data.local.SolarCacheManager
import io.github.solarappshowcase.app.data.local.DemoSolarRepository
import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import io.github.solarappshowcase.app.domain.model.SystemStatus
import io.github.solarappshowcase.app.domain.usecase.MetricPopupCalculator
import io.github.solarappshowcase.app.domain.usecase.SolarCalculator
import io.github.solarappshowcase.app.util.AppSettings
import io.github.solarappshowcase.app.util.AppSettingsManager
import io.github.solarappshowcase.app.util.SolarNotificationHelper
import io.github.solarappshowcase.app.util.ThemePreference
import io.github.solarappshowcase.app.util.TimeUtils
import io.github.solarappshowcase.app.widget.SolarWidgetUpdater
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

class SolarViewModel @JvmOverloads constructor(
    application: Application,
    clock: Clock = Clock.system(TimeUtils.LONDON_ZONE)
) : AndroidViewModel(application) {

    private val londonClock: Clock = clock.withZone(TimeUtils.LONDON_ZONE)
    private val repository = DemoSolarRepository
    private val themePreference = ThemePreference(application)
    private val appSettingsManager = AppSettingsManager(application)
    val appSettings = appSettingsManager.settings
    private val cacheManager = SolarCacheManager(application, londonClock)

    private val _uiState = MutableStateFlow(
        SolarUiState(
            isLoadingInitial = true,
            hapticFeedbackEnabled = themePreference.isHapticFeedbackEnabled(),
            showExtendedData = themePreference.isExtendedDataEnabled()
        )
    )
    val uiState: StateFlow<SolarUiState> = _uiState.asStateFlow()

    private var pollingJob: Job? = null
    private var backgroundCleanupJob: Job? = null
    private var extendedDataLoadJob: Job? = null
    private var historicalDayLoadJob: Job? = null
    private val refreshGate = RefreshGate()
    private val foregroundPollingGuard = ForegroundPollingGuard()
    private val liveBatchCoordinator = LiveBatchCoordinator(
        clock = londonClock,
        triggerReload = { scheduleRolloverReload() }
    )
    private var lastSuccessfulSlowBatchMillis = 0L

    init {
        viewModelScope.launch {
            val cachedDashboard = cacheManager.loadDashboard()
            val cachedHistory = cacheManager.loadHistory()
            if (cachedDashboard != null || cachedHistory != null) {
                val now = ZonedDateTime.now(londonClock)
                val todaySolar = SolarCalculator.calculateSunriseSunset(date = now.toLocalDate())
                val cachedNightMode = cachedDashboard?.lastPacTimestamp?.let { lastPac ->
                    SolarCalculator.isNight(now, todaySolar.sunrise, todaySolar.sunset) &&
                        SolarCalculator.isOlderThan30Min(lastPac, now.toInstant())
                } ?: false
                val nextSunrise = if (now.isAfter(todaySolar.sunset)) {
                    SolarCalculator.calculateSunriseSunset(date = now.toLocalDate().plusDays(1)).sunrise
                } else {
                    todaySolar.sunrise
                }
                _uiState.update { current ->
                    current.copy(
                        dashboardData = cachedDashboard ?: current.dashboardData,
                        historyData = cachedHistory ?: current.historyData,
                        lastSuccessfulUpdate = cachedDashboard?.lastUpdated,
                        isNightMode = cachedNightMode,
                        isStale = cachedDashboard?.let {
                            SolarCalculator.isStale(
                                it.lastPacTimestamp,
                                now,
                                todaySolar.sunrise,
                                todaySolar.sunset
                            )
                        } ?: false,
                        nextSunrise = nextSunrise
                    )
                }
            }
            initialLoad()
        }
    }

    fun saveAppSettings(settings: AppSettings) = appSettingsManager.save(settings)

    fun selectHistoricalDate(date: LocalDate) {
        val today = LocalDate.now(londonClock)
        if (date.isAfter(today)) return
        if (!date.isBefore(today)) {
            showTodayChart()
            return
        }

        historicalDayLoadJob?.cancel()
        _uiState.update {
            it.copy(
                selectedDate = date,
                historicalDay = null,
                isLoadingHistoricalDay = true,
                historicalDayError = null
            )
        }
        historicalDayLoadJob = viewModelScope.launch {
            val cached = cacheManager.loadHistoricalDay(date)
            if (_uiState.value.selectedDate != date) return@launch
            if (cached != null) {
                _uiState.update {
                    it.copy(
                        historicalDay = cached,
                        isLoadingHistoricalDay = false,
                        historicalDayError = null
                    )
                }
                return@launch
            }

            // Demo mode: Load from repository
            val day = repository.getHistoricalDay(date)
            cacheManager.saveHistoricalDay(day)
            if (_uiState.value.selectedDate == date) {
                _uiState.update {
                    it.copy(
                        historicalDay = day,
                        isLoadingHistoricalDay = false,
                        historicalDayError = null
                    )
                }
            }
        }
    }

    fun showTodayChart() {
        historicalDayLoadJob?.cancel()
        historicalDayLoadJob = null
        _uiState.update {
            it.copy(
                selectedDate = null,
                historicalDay = null,
                isLoadingHistoricalDay = false,
                historicalDayError = null
            )
        }
    }

    fun showDashboardDuringNight() {
        _uiState.update { it.copy(showDashboardDuringNight = true) }
    }

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        themePreference.setHapticFeedbackEnabled(enabled)
        _uiState.update { it.copy(hapticFeedbackEnabled = enabled) }
    }

    fun setShowExtendedData(enabled: Boolean) {
        if (_uiState.value.showExtendedData == enabled) return
        themePreference.setExtendedDataEnabled(enabled)
        _uiState.update { it.copy(showExtendedData = enabled) }
        val cancelledExtendedLoad = extendedDataLoadJob?.isActive == true
        extendedDataLoadJob?.cancel()
        if (!enabled) {
            if (cancelledExtendedLoad) {
                _uiState.update { it.copy(isCheckingHealth = false) }
            }
            return
        }

        stopPolling()
        extendedDataLoadJob = viewModelScope.launch {
            refreshGate.runWhenAvailable {
                _uiState.update {
                    it.copy(
                        isCheckingHealth = false,
                        isOnline = true,
                        networkError = null
                    )
                }
                if (!_uiState.value.showExtendedData) return@runWhenAvailable

                fetchData(includeExtendedData = true, loadSlowBatch = true)
                if (_uiState.value.showExtendedData) startPolling()
            }
        }
    }

    fun initialLoad() {
        viewModelScope.launch {
            if (_uiState.value.isNightMode) {
                _uiState.update { it.copy(isLoadingInitial = false) }
                return@launch
            }
            refreshGate.runWhenAvailable {
                if (performRefresh(forceSlowBatch = true, isInitial = true)) {
                    startPolling()
                }
            }
        }
    }

    fun refresh() {
        requestRefresh(forceSlowBatch = true)
    }

    private fun requestRefresh(forceSlowBatch: Boolean) {
        viewModelScope.launch {
            val action: suspend () -> Unit = {
                _uiState.update { it.copy(isRefreshing = true, errorMessage = null) }
                try {
                    if (performRefresh(forceSlowBatch = forceSlowBatch)) {
                        startPolling()
                    }
                } finally {
                    _uiState.update { it.copy(isRefreshing = false) }
                }
            }
            if (forceSlowBatch) {
                refreshGate.runWhenAvailable(action)
            } else {
                refreshGate.runIfIdle(action)
            }
        }
    }

    fun onResume() {
        foregroundPollingGuard.onResume()
        backgroundCleanupJob?.cancel()
        backgroundCleanupJob = null

        val now = ZonedDateTime.now(londonClock)
        val todaySolar = SolarCalculator.calculateSunriseSunset(date = now.toLocalDate())
        val updatedNightMode = resolveResumeNightMode(
            wasNightMode = _uiState.value.isNightMode,
            now = now,
            sunrise = todaySolar.sunrise,
            sunset = todaySolar.sunset
        )
        if (!updatedNightMode && _uiState.value.isNightMode) {
            val nextSunrise = if (now.isAfter(todaySolar.sunset)) {
                SolarCalculator.calculateSunriseSunset(date = now.toLocalDate().plusDays(1)).sunrise
            } else {
                todaySolar.sunrise
            }
            _uiState.update { current ->
                current.copy(
                    isNightMode = false,
                    showDashboardDuringNight = false,
                    nextSunrise = nextSunrise,
                    isStale = SolarCalculator.isStale(
                        current.dashboardData.lastPacTimestamp,
                        now,
                        todaySolar.sunrise,
                        todaySolar.sunset
                    )
                )
            }
        }

        if (!_uiState.value.isNightMode &&
            !_uiState.value.isCheckingHealth &&
            !_uiState.value.isRefreshing &&
            !_uiState.value.isLoadingInitial
        ) {
            requestRefresh(forceSlowBatch = false)
        }
    }

    private suspend fun performRefresh(forceSlowBatch: Boolean, isInitial: Boolean = false): Boolean {
        _uiState.update {
            it.copy(
                isCheckingHealth = true,
                errorMessage = null,
                isOnline = true,
                networkError = null
            )
        }

        val shouldFetchSlowBatch = SlowBatchPolicy.shouldFetch(
            lastSuccessfulFetchMillis = lastSuccessfulSlowBatchMillis,
            nowMillis = londonClock.millis(),
            force = forceSlowBatch
        )
        fetchData(
            includeExtendedData = _uiState.value.showExtendedData,
            loadSlowBatch = shouldFetchSlowBatch
        )
        if (isInitial) _uiState.update { it.copy(isLoadingInitial = false) }
        return true
    }

    fun onPause() {
        foregroundPollingGuard.onPause()
        stopPolling()

        backgroundCleanupJob?.cancel()
        backgroundCleanupJob = viewModelScope.launch {
            delay(5 * 60 * 1000L)
            if (isActive) {
                _uiState.update {
                    it.copy(
                        errorMessage = null,
                        isRefreshing = false,
                        isCheckingHealth = false
                    )
                }
            }
        }
    }

    private fun startPolling() {
        pollingJob?.cancel()
        if (!foregroundPollingGuard.canStartPolling(_uiState.value.isNightMode)) {
            pollingJob = null
            return
        }
        lateinit var thisJob: Job
        thisJob = viewModelScope.launch {
            try {
                while (isActive && !_uiState.value.isNightMode) {
                    delay(30_000L)
                    if (isActive && !_uiState.value.isNightMode && _uiState.value.isOnline) {
                        refreshGate.runIfIdle { fetchFastDataOnly() }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                if (pollingJob === thisJob) pollingJob = null
            }
        }
        pollingJob = thisJob
    }

    private fun scheduleRolloverReload() {
        viewModelScope.launch {
            stopPolling()
            try {
                refreshGate.runWhenAvailable {
                    _uiState.update { it.copy(isRefreshing = true) }
                    try {
                        performRefresh(forceSlowBatch = true)
                    } catch (e: CancellationException) {
                        throw e
                    } finally {
                        _uiState.update { it.copy(isRefreshing = false) }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }
            if (!_uiState.value.isNightMode) startPolling()
        }
    }

    private fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
    }

    private suspend fun fetchData(includeExtendedData: Boolean, loadSlowBatch: Boolean) {
        val fastApplied = liveBatchCoordinator.execute(
            fetchFastBatch = { requestDate ->
                Result.success(repository.getDashboardData())
            },
            onApply = { fastData, requestDate ->
                applyFastBatchSuccess(fastData, includeExtendedData, requestDate)
            },
            onFailure = ::handleFetchFailure
        )

        if (fastApplied && loadSlowBatch) {
            val slowData = repository.getHistoryData()
            lastSuccessfulSlowBatchMillis = SlowBatchPolicy.lastSuccessfulFetchMillis(
                previousMillis = lastSuccessfulSlowBatchMillis,
                succeeded = true,
                nowMillis = londonClock.millis()
            )
            val existingHistory = _uiState.value.historyData
            val historyToApply = if (includeExtendedData) slowData else slowData.copy(
                systemVersion = existingHistory.systemVersion,
                gridProfileVersion = existingHistory.gridProfileVersion
            )
            _uiState.update { current ->
                current.copy(
                    historyData = historyToApply,
                    isCheckingHealth = false
                )
            }
            cacheManager.saveHistory(historyToApply)
        }
    }

    private suspend fun fetchFastDataOnly() {
        val includeExtendedData = _uiState.value.showExtendedData
        liveBatchCoordinator.execute(
            fetchFastBatch = { requestDate ->
                Result.success(repository.getDashboardData())
            },
            onApply = { fastData, requestDate ->
                applyFastBatchSuccess(fastData, includeExtendedData, requestDate)
            },
            onFailure = ::handleFetchFailure
        )
    }

    private suspend fun applyFastBatchSuccess(
        fastData: SolarDashboardData,
        includeExtendedData: Boolean,
        requestDate: LocalDate
    ) {
        val now = ZonedDateTime.now(londonClock)
        val todaySolar = SolarCalculator.calculateSunriseSunset(date = now.toLocalDate())
        val nextSunrise = if (now.isAfter(todaySolar.sunset)) {
            SolarCalculator.calculateSunriseSunset(date = now.toLocalDate().plusDays(1)).sunrise
        } else {
            todaySolar.sunrise
        }

        val existingDashboard = _uiState.value.dashboardData
        val updatedEfficiencyHistory = MetricPopupCalculator.appendTodayEfficiencySample(
            existing = existingDashboard.efficiencyHistory,
            efficiency = fastData.efficiency,
            timestampMillis = fastData.lastPacTimestamp?.toEpochMilli(),
            date = requestDate
        )
        val mergedDashboard = if (includeExtendedData) {
            fastData.copy(efficiencyHistory = updatedEfficiencyHistory)
        } else {
            fastData.copy(
                gridVoltage = existingDashboard.gridVoltage,
                gridFrequency = existingDashboard.gridFrequency,
                systemStatusCode = existingDashboard.systemStatusCode,
                systemStatusTimestampMillis = existingDashboard.systemStatusTimestampMillis,
                alarmTimestampMs = existingDashboard.alarmTimestampMs,
                efficiencyHistory = updatedEfficiencyHistory
            )
        }
        val dashboardToApply = SystemStatus.normalizeDashboard(mergedDashboard, londonClock)
        val lastPac = fastData.lastPacTimestamp
        val isNight = SolarCalculator.isNight(now, todaySolar.sunrise, todaySolar.sunset)
        val isOlder30 = SolarCalculator.isOlderThan30Min(lastPac, now.toInstant())
        val isNightModeActive = isNight && isOlder30
        val isStaleActive = SolarCalculator.isStale(lastPac, now, todaySolar.sunrise, todaySolar.sunset)

        _uiState.update { current ->
            current.copy(
                dashboardData = dashboardToApply,
                lastSuccessfulUpdate = Instant.now(londonClock),
                networkError = null,
                isNightMode = isNightModeActive,
                isStale = isStaleActive,
                nextSunrise = nextSunrise,
                failedRefreshCount = 0,
                errorMessage = null,
                isCheckingHealth = false,
                showDashboardDuringNight = if (isNightModeActive) {
                    current.showDashboardDuringNight
                } else {
                    false
                }
            )
        }
        cacheManager.saveDashboard(dashboardToApply, requestDate)
        SolarNotificationHelper.evaluate(
            context = getApplication(),
            settings = appSettingsManager.settings.value,
            dashboard = dashboardToApply,
            historyMonth = _uiState.value.historyData.historyMonth,
            evaluateAlarm = includeExtendedData
        )
        SolarWidgetUpdater.update(getApplication())
    }

    private fun handleFetchFailure(error: Throwable) {
        _uiState.update { current ->
            current.withFetchFailure("Demo data error").copy(
                networkError = null,
                isOnline = true,
                isCheckingHealth = false
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopPolling()
        backgroundCleanupJob?.cancel()
        extendedDataLoadJob?.cancel()
        historicalDayLoadJob?.cancel()
    }
}
