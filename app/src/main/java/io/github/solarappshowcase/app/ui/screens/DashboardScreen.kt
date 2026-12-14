package io.github.solarappshowcase.app.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.solarappshowcase.app.R
import io.github.solarappshowcase.app.presentation.viewmodel.SolarUiState
import io.github.solarappshowcase.app.ui.components.ExtendedDataSection
import io.github.solarappshowcase.app.ui.components.MetricCardsSection
import io.github.solarappshowcase.app.ui.components.MonthlyHistoryChart
import io.github.solarappshowcase.app.ui.components.DiagonalArrowButton
import io.github.solarappshowcase.app.ui.components.SolarForecastChart
import io.github.solarappshowcase.app.ui.components.SolarForecastFullscreenMetrics
import io.github.solarappshowcase.app.ui.components.SolarHeroSection
import io.github.solarappshowcase.app.ui.components.StaleDataWarningCard
import io.github.solarappshowcase.app.ui.components.YearlyHistoryChart
import io.github.solarappshowcase.app.ui.theme.DarkBackground
import io.github.solarappshowcase.app.ui.theme.SolarGreen
import io.github.solarappshowcase.app.ui.theme.dashboardCardBorder
import io.github.solarappshowcase.app.util.AppSettings
import io.github.solarappshowcase.app.util.TimeUtils
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val AUTHOR_GITHUB_URL = "https://github.com/eule1403"

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun DashboardScreen(
    state: SolarUiState,
    appSettings: AppSettings,
    onRefresh: () -> Unit,
    onSaveAppSettings: (AppSettings) -> Unit,
    onSetHapticFeedbackEnabled: (Boolean) -> Unit,
    onSetShowExtendedData: (Boolean) -> Unit,
    onSelectHistoricalDate: (LocalDate) -> Unit,
    onShowToday: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val pullToRefreshState = rememberPullToRefreshState()
    var showSettingsSheet by remember { mutableStateOf(false) }
    var isChartExpanded by rememberSaveable { mutableStateOf(false) }
    val activity = LocalContext.current.findActivity()

    // INVARIANT: Manifest configChanges keeps chart orientation changes from re-running Activity ON_RESUME refreshes.
    DisposableEffect(activity, isChartExpanded) {
        activity?.requestedOrientation = if (isChartExpanded) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
        onDispose {
            if (activity != null && !activity.isChangingConfigurations) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    BackHandler(enabled = isChartExpanded) {
        isChartExpanded = false
    }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(message = msg)
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "SolarApp",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        val isConnectionLost = !state.isNightMode && !state.isOnline
                        var refreshTriggeredWhileDisconnected by remember {
                            mutableStateOf(false)
                        }
                        if (!state.isRefreshing) {
                            refreshTriggeredWhileDisconnected = isConnectionLost
                        }
                        val status = createTopBarStatus(
                            isNightMode = state.isNightMode,
                            isOnline = state.isOnline,
                            isRefreshing = state.isRefreshing,
                            lastSuccessfulUpdate = state.lastSuccessfulUpdate,
                            cachedLastUpdated = state.dashboardData.lastUpdated,
                            lastPacTimestamp = state.dashboardData.lastPacTimestamp,
                            keepRefreshButtonVisible = refreshTriggeredWhileDisconnected
                        )
                        val refreshMotionSpec =
                            MaterialTheme.motionScheme.fastSpatialSpec<Float>()
                        val statusDotColor by animateColorAsState(
                            targetValue = when {
                                status.isConnectionLost &&
                                    MaterialTheme.colorScheme.background == DarkBackground ->
                                    Color(0xFFFBBF24)
                                status.isConnectionLost -> Color(0xFFD97706)
                                state.isNightMode -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> SolarGreen
                            },
                            animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
                            label = "topBarStatusDot"
                        )

                        // INVARIANT: Die zweizeilige 40.dp-Pille zeigt Abbruchtext und Stand innerhalb der konstanten 48.dp-Zeile; das Breitenbudget verhindert Abschneiden auf 360.dp. Der Disconnect-Refresh-Kreis bleibt sichtbar, der Online-Pull-to-Refresh erzeugt kein Flackern.
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .height(40.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(statusDotColor)
                                )
                                Column(
                                    modifier = Modifier.weight(1f, fill = false),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = status.titleText,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    status.subtitleText?.let { subtitle ->
                                        Text(
                                            text = subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                        if (status.showRefreshButton) {
                            Surface(
                                onClick = onRefresh,
                                enabled = status.refreshEnabled,
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier.size(48.dp)
                            ) {
                                AnimatedContent(
                                    targetState = state.isRefreshing,
                                    transitionSpec = {
                                        fadeIn(animationSpec = refreshMotionSpec) togetherWith
                                            fadeOut(animationSpec = refreshMotionSpec)
                                    },
                                    label = "connectionRefreshContent"
                                ) { isRefreshing ->
                                    if (isRefreshing) {
                                        CircularWavyProgressIndicator(
                                            modifier = Modifier
                                                .padding(14.dp)
                                                .size(20.dp)
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Default.Refresh,
                                            contentDescription = "Aktualisieren",
                                            modifier = Modifier
                                                .padding(12.dp)
                                                .size(24.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showSettingsSheet = true },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "Einstellungen",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground
                )
            )
        }
        ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = state.isRefreshing,
            onRefresh = onRefresh,
            state = pullToRefreshState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            indicator = {
                // INVARIANT: Der M3-Expressive-Indikator muss oben mittig sitzen, da PullToRefreshBox intern TopStart nutzt; surfaceContainerHigh liefert die kontraststarke #26292E-Fläche im Dark Mode und die passende Theme-Fläche im Light Mode.
                PullToRefreshDefaults.LoadingIndicator(
                    isRefreshing = state.isRefreshing,
                    state = pullToRefreshState,
                    modifier = Modifier.align(Alignment.TopCenter),
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
            ) {
                // Hero Section: Solaranlage mit Leistungselektronik und fließenden Sonnenstrahlen
                SolarHeroSection(power = state.dashboardData.power)

                // Dezent sichtbare Warnung bei instabiler Verbindung
                if (state.failedRefreshCount >= 3) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        border = dashboardCardBorder()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Verbindung instabil – letzter Stand bleibt sichtbar",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                if (state.isStale) {
                    StaleDataWarningCard(lastPacTimestamp = state.dashboardData.lastPacTimestamp)
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // Metric Cards Section (Power 0-300W progress, Day/Total Yield, Temp/Efficiency)
                if (state.selectedDate?.isBefore(LocalDate.now(TimeUtils.LONDON_ZONE)) == true) {
                    Surface(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = if (state.isNightMode || !state.isOnline) "Letzter Stand" else "Aktuell",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                MetricCardsSection(data = state.dashboardData, settings = appSettings)

                Spacer(modifier = Modifier.height(16.dp))

                // Solar Power & Forecast Chart (Today 00:00 bis 24:00 mit Touch-Scrubbing)
                SolarForecastChart(
                    curveActual = state.dashboardData.curveActual,
                    curveForecast = state.dashboardData.curveForecast,
                    selectedDate = state.selectedDate,
                    historicalDay = state.historicalDay,
                    isLoadingHistoricalDay = state.isLoadingHistoricalDay,
                    historicalDayError = state.historicalDayError,
                    appSettings = appSettings,
                    onSelectHistoricalDate = onSelectHistoricalDate,
                    onShowToday = onShowToday,
                    hapticFeedbackEnabled = state.hapticFeedbackEnabled,
                    yieldDayWh = state.dashboardData.yieldDay,
                    onExpandClick = { isChartExpanded = true }
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Monthly History Chart (31 days mit Wert über jedem Balken)
                MonthlyHistoryChart(historyMonth = state.historyData.historyMonth)

                Spacer(modifier = Modifier.height(16.dp))

                // Yearly Overview Chart (12 months mit Wert über jedem Balken)
                YearlyHistoryChart(historyYear = state.historyData.historyYear)

                if (state.showExtendedData) {
                    Spacer(modifier = Modifier.height(16.dp))
                    ExtendedDataSection(
                        gridVoltage = state.dashboardData.gridVoltage,
                        gridFrequency = state.dashboardData.gridFrequency,
                        systemVersion = state.historyData.systemVersion,
                        gridProfileVersion = state.historyData.gridProfileVersion,
                        systemStatusCode = state.dashboardData.systemStatusCode,
                        alarmTimestampMs = state.dashboardData.alarmTimestampMs,
                        hapticFeedbackEnabled = state.hapticFeedbackEnabled
                    )
                    val uriHandler = LocalUriHandler.current
                    val interactionSource = remember { MutableInteractionSource() }
                    // INVARIANT: Nur im erweiterten Modus sichtbar; trotz Role.Button kein sichtbares Feedback, und runCatching schützt Geräte ohne Browser.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                role = Role.Button,
                                onClickLabel = stringResource(R.string.open_author_github_label),
                                onClick = {
                                    runCatching { uriHandler.openUri(AUTHOR_GITHUB_URL) }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.made_with_love_footer),
                            modifier = Modifier.fillMaxWidth(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }

        if (showSettingsSheet) {
            SettingsBottomSheet(
                settings = appSettings,
                hapticFeedbackEnabled = state.hapticFeedbackEnabled,
                showExtendedData = state.showExtendedData,
                onSave = onSaveAppSettings,
                onSetHapticFeedbackEnabled = onSetHapticFeedbackEnabled,
                onSetShowExtendedData = onSetShowExtendedData,
                onDismiss = { showSettingsSheet = false }
            )
        }

        if (isChartExpanded) {
            LandscapeChartFullscreen(
                state = state,
                appSettings = appSettings,
                onSelectHistoricalDate = onSelectHistoricalDate,
                onShowToday = onShowToday,
                onClose = { isChartExpanded = false }
            )
        }
    }
}

@Composable
private fun LandscapeChartFullscreen(
    state: SolarUiState,
    appSettings: AppSettings,
    onSelectHistoricalDate: (LocalDate) -> Unit,
    onShowToday: () -> Unit,
    onClose: () -> Unit
) {
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("EE, dd.MM.", Locale.GERMAN)
    }
    val title = state.selectedDate?.let { date ->
        "Tagesvorschau & Prognose · ${date.format(dateFormatter)}"
    } ?: "Tagesvorschau & Prognose"

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DiagonalArrowButton(
                    onClick = onClose,
                    contentDescription = "Vollbild schließen",
                    pointsInward = true
                )
                Text(
                    text = title,
                    modifier = Modifier
                        .weight(2f)
                        .padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                SolarForecastFullscreenMetrics(
                    selectedDate = state.selectedDate,
                    historicalDay = state.historicalDay,
                    curveActual = state.dashboardData.curveActual,
                    curveForecast = state.dashboardData.curveForecast,
                    yieldDayWh = state.dashboardData.yieldDay,
                    modifier = Modifier.weight(3f, fill = false)
                )
            }
            SolarForecastChart(
                curveActual = state.dashboardData.curveActual,
                curveForecast = state.dashboardData.curveForecast,
                selectedDate = state.selectedDate,
                historicalDay = state.historicalDay,
                isLoadingHistoricalDay = state.isLoadingHistoricalDay,
                historicalDayError = state.historicalDayError,
                appSettings = appSettings,
                onSelectHistoricalDate = onSelectHistoricalDate,
                onShowToday = onShowToday,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                hapticFeedbackEnabled = state.hapticFeedbackEnabled,
                yieldDayWh = state.dashboardData.yieldDay,
                isFullscreen = true
            )
        }
    }
}

private fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}
