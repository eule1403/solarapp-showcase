package io.github.solarappshowcase.app

import android.os.Bundle
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.solarappshowcase.app.presentation.viewmodel.SolarViewModel
import io.github.solarappshowcase.app.widget.SolarWidget
import io.github.solarappshowcase.app.ui.screens.DashboardScreen
import io.github.solarappshowcase.app.ui.screens.LoadingScreen
import io.github.solarappshowcase.app.ui.screens.NightScreen
import io.github.solarappshowcase.app.ui.screens.OfflineScreen
import io.github.solarappshowcase.app.ui.theme.SolarAppShowcaseTheme
import io.github.solarappshowcase.app.util.AppThemeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val widgetSyncScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, _ -> })

class MainActivity : ComponentActivity() {

    private val viewModel: SolarViewModel by viewModels()

    override fun onStop() {
        super.onStop()
        if (isChangingConfigurations) return
        val appContext = applicationContext
        widgetSyncScope.launch {
            if (GlanceAppWidgetManager(appContext).getGlanceIds(SolarWidget::class.java).isEmpty()) return@launch
            try {
                SolarWidget().updateAll(appContext)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val appSettings by viewModel.appSettings.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current
            val systemDarkTheme = isSystemInDarkTheme()
            val darkTheme = when (appSettings.themeMode) {
                AppThemeMode.SYSTEM -> systemDarkTheme
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> viewModel.onResume()
                        Lifecycle.Event.ON_PAUSE -> viewModel.onPause()
                        else -> {}
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            SolarAppShowcaseTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    when {
                        state.isLoadingInitial && state.dashboardData.lastUpdated == null -> {
                            LoadingScreen()
                        }
                        state.isNightMode && !state.showDashboardDuringNight -> {
                            NightScreen(
                                nextSunrise = state.nextSunrise,
                                onRefresh = { viewModel.refresh() },
                                onContinue = viewModel::showDashboardDuringNight
                            )
                        }
                        !state.isNightMode && !state.hasCachedDashboardData &&
                            (!state.isOnline || state.networkError != null) -> {
                            OfflineScreen(
                                onRetry = { viewModel.initialLoad() },
                                isChecking = state.isCheckingHealth,
                                reason = state.networkError
                            )
                        }
                        else -> {
                            DashboardScreen(
                                state = state,
                                appSettings = appSettings,
                                onRefresh = { viewModel.refresh() },
                                onSaveAppSettings = viewModel::saveAppSettings,
                                onSetHapticFeedbackEnabled = viewModel::setHapticFeedbackEnabled,
                                onSetShowExtendedData = viewModel::setShowExtendedData,
                                onSelectHistoricalDate = viewModel::selectHistoricalDate,
                                onShowToday = viewModel::showTodayChart
                            )
                        }
                    }
                }
            }
        }
    }
}
