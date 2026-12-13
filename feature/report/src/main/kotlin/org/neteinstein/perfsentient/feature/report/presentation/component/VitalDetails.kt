package org.neteinstein.perfsentient.feature.report.presentation.component

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.neteinstein.perfsentient.core.designsystem.behavior.FixAction
import org.neteinstein.perfsentient.core.designsystem.behavior.openFix
import org.neteinstein.perfsentient.core.designsystem.theme.PerfsentienceTheme
import org.neteinstein.perfsentient.core.model.DeviceMetrics
import org.neteinstein.perfsentient.feature.report.R

/**
 * One tile of the "Device vitals" grid: what it shows, what it means and which system screen
 * holds the full picture (Android keeps the per-app breakdown of these numbers in Settings).
 */
internal enum class Vital(
    val icon: ImageVector,
    @StringRes val label: Int,
    @StringRes val details: Int,
    val settings: FixAction,
) {
    SCREEN_OFF_DRAIN(
        Icons.Rounded.BatteryStd,
        R.string.report_metric_screen_off_drain,
        R.string.report_vital_screen_off_drain_details,
        FixAction.BATTERY_USAGE,
    ),
    DRAIN(Icons.Rounded.BatteryChargingFull, R.string.report_metric_drain, R.string.report_vital_drain_details, FixAction.BATTERY_USAGE),
    TEMPERATURE(
        Icons.Rounded.DeviceThermostat,
        R.string.report_metric_temperature,
        R.string.report_vital_temperature_details,
        FixAction.BATTERY_USAGE,
    ),
    MEMORY(Icons.Rounded.Memory, R.string.report_metric_memory, R.string.report_vital_memory_details, FixAction.ALL_APPS),
    BACKGROUND_DATA(
        Icons.Rounded.CloudSync,
        R.string.report_metric_background_data,
        R.string.report_vital_background_data_details,
        FixAction.DATA_USAGE,
    ),
    SCREEN_TIME(Icons.Rounded.Verified, R.string.report_metric_screen_time, R.string.report_vital_screen_time_details, FixAction.ALL_APPS),
    ;

    /** False when the samplers have not collected enough readings for this vital yet. */
    fun hasData(metrics: DeviceMetrics): Boolean = when (this) {
        SCREEN_OFF_DRAIN -> metrics.screenOffDrainPerHour > 0f
        DRAIN -> metrics.drainPerHour > 0f
        TEMPERATURE -> metrics.maxTemperatureC > 0f
        MEMORY -> metrics.sampleCount > 0
        BACKGROUND_DATA, SCREEN_TIME -> true
    }

    /** Whether the sheet should say how many 15-minute readings back this value. */
    val isSampled: Boolean get() = this != BACKGROUND_DATA && this != SCREEN_TIME

    companion object {
        /** `PowerManager.THERMAL_STATUS_MODERATE`: from here Android starts throttling the phone. */
        const val THERMAL_STATUS_THROTTLING = 2
    }
}

/**
 * Explains a vital: its value, what it measures, the readings behind it and – since the system
 * keeps the per-app breakdown – a link to the matching Settings screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VitalDetailsSheet(vital: Vital, value: String, accent: Color, metrics: DeviceMetrics, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val status = PerfsentienceTheme.status
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier.padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(56.dp).background(accent.copy(alpha = 0.18f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) { Icon(vital.icon, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp)) }
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(stringResource(vital.label), style = MaterialTheme.typography.titleMedium)
                    Text(value, style = MaterialTheme.typography.headlineSmall, color = accent)
                }
            }
            Text(
                stringResource(vital.details),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val hasData = vital.hasData(metrics)
            if (!hasData) {
                Text(stringResource(R.string.report_vital_no_data), style = MaterialTheme.typography.bodyMedium)
            }
            if (hasData && vital.isSampled) {
                Text(
                    pluralStringResource(R.plurals.report_vital_samples, metrics.sampleCount, metrics.sampleCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (vital == Vital.TEMPERATURE && metrics.worstThermalStatus >= Vital.THERMAL_STATUS_THROTTLING) {
                Text(stringResource(R.string.report_vital_throttled), style = MaterialTheme.typography.bodyMedium, color = status.poor)
            }
            if (vital == Vital.MEMORY && metrics.lowMemorySamples > 0) {
                Text(
                    pluralStringResource(R.plurals.report_vital_low_memory, metrics.lowMemorySamples, metrics.lowMemorySamples),
                    style = MaterialTheme.typography.bodyMedium,
                    color = status.fair,
                )
            }
            Spacer(Modifier.height(4.dp))
            FilledTonalButton(onClick = { context.openFix(vital.settings) }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(vital.settings.label))
            }
        }
    }
}
