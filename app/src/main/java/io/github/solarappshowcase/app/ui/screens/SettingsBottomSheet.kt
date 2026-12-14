package io.github.solarappshowcase.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import io.github.solarappshowcase.app.util.AppSettings
import io.github.solarappshowcase.app.util.AppSettingsManager
import io.github.solarappshowcase.app.util.AppThemeMode
import java.util.Locale

internal enum class NotificationSetting {
    CRITICAL_ALARM,
    DAILY_RECORD
}

internal data class NotificationSettingsState(
    val notifyCriticalAlarm: Boolean,
    val notifyDailyRecord: Boolean
) {
    fun withSetting(setting: NotificationSetting, enabled: Boolean): NotificationSettingsState =
        when (setting) {
            NotificationSetting.CRITICAL_ALARM -> copy(notifyCriticalAlarm = enabled)
            NotificationSetting.DAILY_RECORD -> copy(notifyDailyRecord = enabled)
        }

    fun afterPermissionResult(
        setting: NotificationSetting?,
        granted: Boolean
    ): NotificationSettingsState =
        if (granted && setting != null) withSetting(setting, enabled = true) else this
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsBottomSheet(
    settings: AppSettings,
    hapticFeedbackEnabled: Boolean,
    showExtendedData: Boolean,
    onSave: (AppSettings) -> Unit,
    onSetHapticFeedbackEnabled: (Boolean) -> Unit,
    onSetShowExtendedData: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var electricityPrice by remember(settings) {
        mutableStateOf(formatGerman(settings.electricityPriceEurPerKwh))
    }
    var systemCost by remember(settings) {
        mutableStateOf(formatGerman(settings.systemCostEur))
    }
    var selfConsumption by remember(settings) {
        mutableFloatStateOf(settings.selfConsumptionPercent.toFloat())
    }
    var themeMode by remember(settings) { mutableStateOf(settings.themeMode) }
    var notificationSettings by remember(settings) {
        mutableStateOf(
            NotificationSettingsState(
                notifyCriticalAlarm = settings.notifyCriticalAlarm,
                notifyDailyRecord = settings.notifyDailyRecord
            )
        )
    }
    val electricityPriceValidation = remember(electricityPrice) {
        validateElectricityPrice(electricityPrice)
    }
    val context = LocalContext.current
    val notificationPermissionNotGranted =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
    var pendingNotificationSetting by remember { mutableStateOf<NotificationSetting?>(null) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationSettings = notificationSettings.afterPermissionResult(
            setting = pendingNotificationSetting,
            granted = granted
        )
        pendingNotificationSetting = null
    }

    fun setNotificationEnabled(setting: NotificationSetting, enabled: Boolean) {
        if (!enabled) {
            notificationSettings = notificationSettings.withSetting(setting, enabled = false)
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingNotificationSetting = setting
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        notificationSettings = notificationSettings.withSetting(setting, enabled = true)
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Text(
                text = "Einstellungen",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(20.dp))

            OutlinedTextField(
                value = electricityPrice,
                onValueChange = { electricityPrice = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Strompreis (€/kWh)") },
                isError = electricityPriceValidation is ElectricityPriceValidation.Invalid,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            when (electricityPriceValidation) {
                ElectricityPriceValidation.Invalid -> Text(
                    text = "Ungültiger Strompreis. Gib einen Wert größer 0 ein (z. B. 0,38 €/kWh).",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                is ElectricityPriceValidation.Warning -> Text(
                    text = "Ungewöhnlich hoher Strompreis (> 100 €/kWh). Prüfe den Wert; Speichern bleibt möglich.",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
                is ElectricityPriceValidation.Valid -> Unit
            }
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = systemCost,
                onValueChange = { systemCost = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Anschaffungskosten (€)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
            )
            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Eigenverbrauchsanteil (%)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Slider(
                    state = rememberSliderState(
                        value = selfConsumption,
                        steps = 99,
                        trackRange = 0f..100f
                    ),
                    onValueChange = { selfConsumption = it },
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "${selfConsumption.toInt()} %",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "App-Theme",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            // INVARIANT: ButtonGroup owns expressive toggle shape morphing and adaptive overflow.
            ButtonGroup(
                overflowIndicator = { menuState ->
                    ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
                },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                expandedRatio = 1f
            ) {
                AppThemeMode.entries.forEachIndexed { index, mode ->
                    val label = when (mode) {
                        AppThemeMode.SYSTEM -> "System"
                        AppThemeMode.LIGHT -> "Hell"
                        AppThemeMode.DARK -> "Dunkel"
                    }
                    toggleableItem(
                        checked = themeMode == mode,
                        label = label,
                        onCheckedChange = { checked ->
                            if (checked) themeMode = mode
                        },
                        enabled = true
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Benachrichtigungen",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                SettingsSwitch(
                    label = "Kritische Systemmeldung",
                    checked = notificationSettings.notifyCriticalAlarm,
                    onCheckedChange = {
                        setNotificationEnabled(NotificationSetting.CRITICAL_ALARM, enabled = it)
                    }
                )
                SettingsSwitch(
                    label = "Neuer Tagesrekord",
                    checked = notificationSettings.notifyDailyRecord,
                    onCheckedChange = {
                        setNotificationEnabled(NotificationSetting.DAILY_RECORD, enabled = it)
                    }
                )
            }
            if (notificationPermissionNotGranted) {
                Text(
                    text = "Benachrichtigungen sind nicht freigegeben. Erlaube sie in den Android-Einstellungen (Android 13+).",
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Weitere Optionen",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                SettingsSwitch(
                    label = "Haptisches Feedback",
                    checked = hapticFeedbackEnabled,
                    onCheckedChange = onSetHapticFeedbackEnabled
                )
                SettingsSwitch(
                    label = "Erweiterte Daten anzeigen",
                    checked = showExtendedData,
                    onCheckedChange = onSetShowExtendedData
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        electricityPrice = formatGerman(
                            AppSettings.DEFAULT_ELECTRICITY_PRICE_EUR_PER_KWH
                        )
                        systemCost = formatGerman(AppSettings.DEFAULT_SYSTEM_COST_EUR)
                        selfConsumption = AppSettings.DEFAULT_SELF_CONSUMPTION_PERCENT.toFloat()
                        themeMode = AppThemeMode.SYSTEM
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Standardwerte")
                }
                Button(
                    onClick = {
                        val validatedPrice = when (val validation = electricityPriceValidation) {
                            is ElectricityPriceValidation.Valid -> validation.price
                            is ElectricityPriceValidation.Warning -> validation.price
                            ElectricityPriceValidation.Invalid -> return@Button
                        }
                        onSave(
                            settings.copy(
                                electricityPriceEurPerKwh = validatedPrice,
                                systemCostEur = AppSettingsManager.parseDecimal(
                                    systemCost,
                                    settings.systemCostEur
                                ),
                                selfConsumptionPercent = selfConsumption.toInt(),
                                themeMode = themeMode,
                                notifyCriticalAlarm = notificationSettings.notifyCriticalAlarm,
                                notifyDailyRecord = notificationSettings.notifyDailyRecord
                            )
                        )
                        onDismiss()
                    },
                    enabled = electricityPriceValidation !is ElectricityPriceValidation.Invalid,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                ) {
                    Text("Speichern")
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitch(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    // INVARIANT: One full-row switch semantic owns the 48.dp touch target; the trailing Switch is visual-only to avoid competing input/focus nodes during parent-state updates.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(
            checked = checked,
            onCheckedChange = null,
            modifier = Modifier.clearAndSetSemantics { }
        )
    }
}

private fun formatGerman(value: Double): String =
    String.format(Locale.GERMANY, "%.2f", value)
