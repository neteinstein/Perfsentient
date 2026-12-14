package org.neteinstein.perfsentient.feature.settings.presentation.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale
import org.neteinstein.perfsentient.core.designsystem.behavior.presentation
import org.neteinstein.perfsentient.core.designsystem.component.AppIcon
import org.neteinstein.perfsentient.core.designsystem.component.AuroraBackground
import org.neteinstein.perfsentient.core.designsystem.component.GrantButton
import org.neteinstein.perfsentient.core.designsystem.component.PulsingDot
import org.neteinstein.perfsentient.core.designsystem.component.SectionHeader
import org.neteinstein.perfsentient.core.designsystem.component.StatusChip
import org.neteinstein.perfsentient.core.designsystem.component.SurfaceCard
import org.neteinstein.perfsentient.core.designsystem.theme.PerfsentienceTheme
import org.neteinstein.perfsentient.core.domain.usecase.MonitoringState
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.GrantMode
import org.neteinstein.perfsentient.core.model.PermissionState
import org.neteinstein.perfsentient.core.model.ReportTime
import org.neteinstein.perfsentient.core.model.SmsPartnerState
import org.neteinstein.perfsentient.core.model.SmsPartnerStatus
import org.neteinstein.perfsentient.core.model.ThemeMode
import org.neteinstein.perfsentient.core.model.TrustedApp
import org.neteinstein.perfsentient.core.model.UserSettings
import org.neteinstein.perfsentient.feature.settings.R
import org.neteinstein.perfsentient.feature.settings.presentation.SettingsUiState
import org.neteinstein.perfsentient.feature.settings.presentation.presentation

@Composable
internal fun MonitoringStatusCard(state: SettingsUiState, modifier: Modifier = Modifier) {
    val active = state.monitoringState == MonitoringState.ACTIVE
    val accent = if (active) PerfsentienceTheme.status.good else PerfsentienceTheme.status.fair
    val total = state.requiredPermissions.size.coerceAtLeast(1)
    val progress by animateFloatAsState(state.grantedCount / total.toFloat(), tween(700), label = "grantProgress")

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        AuroraBackground(accent = accent) {
            Column(Modifier.padding(24.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PulsingDot(color = accent, active = active)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(if (active) R.string.settings_monitoring_active else R.string.settings_monitoring_waiting),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
                Text(
                    text = if (active) {
                        stringResource(R.string.settings_monitoring_active_desc, state.settings.reportTime.format())
                    } else {
                        pluralStringResource(
                            R.plurals.settings_monitoring_waiting_desc,
                            state.requiredPermissions.size,
                            state.grantedCount,
                            state.requiredPermissions.size,
                        )
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { progress },
                    color = accent,
                    trackColor = accent.copy(alpha = 0.18f),
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                )
            }
        }
    }
}

@Composable
internal fun PermissionCard(permission: PermissionState, onGrant: () -> Unit, modifier: Modifier = Modifier) {
    val ui = permission.type.presentation
    var expanded by rememberSaveable(permission.type) { mutableStateOf(false) }
    val good = PerfsentienceTheme.status.good
    val accent = if (permission.isGranted) good else MaterialTheme.colorScheme.primary
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")

    SurfaceCard(modifier = modifier.fillMaxWidth(), contentPadding = 18) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(48.dp)
                    .background(
                        Brush.linearGradient(listOf(accent.copy(alpha = 0.30f), accent.copy(alpha = 0.08f))),
                        RoundedCornerShape(16.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(ui.icon, contentDescription = null, tint = accent)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(ui.title), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                val chip = when {
                    permission.grantMode == GrantMode.INSTALL_TIME -> R.string.settings_permission_automatic
                    !permission.isRequired -> R.string.settings_permission_optional
                    else -> R.string.settings_permission_required
                }
                StatusChip(text = stringResource(chip), color = if (permission.isGranted) good else MaterialTheme.colorScheme.tertiary)
            }
            Spacer(Modifier.width(8.dp))
            GrantButton(
                granted = permission.isGranted,
                grantLabel = stringResource(R.string.settings_permission_grant),
                grantedDescription = stringResource(R.string.settings_permission_granted),
                onGrant = onGrant,
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            stringResource(ui.description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            Modifier
                .padding(top = 6.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable { expanded = !expanded }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.settings_permission_why),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Icon(Icons.Rounded.ExpandMore, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.rotate(chevron))
        }
        AnimatedVisibility(expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Text(
                stringResource(ui.rationale),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A [SectionHeader] that expands/collapses the content below it when tapped. */
@Composable
internal fun CollapsibleSectionHeader(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, label = "sectionChevron")
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClickLabel = title, onClick = onToggle),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionHeader(title = title, subtitle = subtitle, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.rotate(chevron).size(48.dp).padding(12.dp))
    }
}

/** A compact tappable row with a chevron, used to reveal secondary items. */
@Composable
internal fun CollapsibleRow(title: String, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val chevron by animateFloatAsState(if (expanded) 180f else 0f, label = "rowChevron")
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Icon(
            Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.rotate(chevron),
        )
    }
}

@Composable
internal fun AboutAuthorCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    SurfaceCard(modifier = modifier.fillMaxWidth(), onClick = onClick, contentPadding = 16) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Person, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_about_created_by), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.settings_about_website),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun OtherAppCard(name: String, onClick: () -> Unit, modifier: Modifier = Modifier, worksWithPerfsentient: Boolean = false) {
    var showInfo by rememberSaveable { mutableStateOf(false) }
    if (showInfo) {
        AlertDialog(
            onDismissRequest = { showInfo = false },
            title = { Text(stringResource(R.string.settings_together_title)) },
            text = { Text(stringResource(R.string.settings_together_body)) },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text(stringResource(R.string.settings_ok)) } },
        )
    }
    SurfaceCard(modifier = modifier.fillMaxWidth(), onClick = onClick, contentPadding = 16) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Apps, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.settings_app_view_store),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (worksWithPerfsentient) {
                    Spacer(Modifier.height(6.dp))
                    AssistChip(
                        onClick = { showInfo = true },
                        label = { Text(stringResource(R.string.settings_together_badge)) },
                        leadingIcon = { Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    )
                }
            }
            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ReportTimeCard(time: ReportTime, onTimeSelected: (Int, Int) -> Unit, modifier: Modifier = Modifier) {
    var showDialog by rememberSaveable { mutableStateOf(false) }
    SurfaceCard(modifier = modifier.fillMaxWidth(), onClick = { showDialog = true }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_report_time), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.settings_report_time_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(time.format(), style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
    if (showDialog) {
        val pickerState = rememberTimePickerState(initialHour = time.hour, initialMinute = time.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(stringResource(R.string.settings_time_dialog_title)) },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(onClick = {
                    onTimeSelected(pickerState.hour, pickerState.minute)
                    showDialog = false
                }) { Text(stringResource(R.string.settings_ok)) }
            },
            dismissButton = { TextButton(onClick = { showDialog = false }) { Text(stringResource(R.string.settings_cancel)) } },
        )
    }
}

@Composable
internal fun SecurityAlertsCard(enabled: Boolean, onToggled: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    SurfaceCard(modifier = modifier.fillMaxWidth(), onClick = { onToggled(!enabled) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.GppMaybe, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_security_alerts), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.settings_security_alerts_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            // The whole card toggles; the switch only mirrors the state for screen readers and sighted users.
            Switch(checked = enabled, onCheckedChange = onToggled)
        }
    }
}

/** "Scam text warnings (SMS Toolbox)": what the partnership adds, and the one step left to set it up. */
@Composable
internal fun SmsPartnerCard(
    partner: SmsPartnerStatus,
    onGet: () -> Unit,
    onConnect: () -> Unit,
    onAppInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = partner.state
    val status = PerfsentienceTheme.status
    SurfaceCard(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Sms, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(14.dp))
            Text(
                stringResource(R.string.settings_partner_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (state == SmsPartnerState.CONNECTED) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = stringResource(R.string.settings_partner_connected_cd),
                    tint = status.good,
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            when (state) {
                SmsPartnerState.NOT_INSTALLED -> stringResource(R.string.settings_partner_not_installed)

                SmsPartnerState.UNVERIFIED -> stringResource(R.string.settings_partner_unverified)

                SmsPartnerState.NOT_CONNECTED -> stringResource(R.string.settings_partner_not_connected)

                SmsPartnerState.CONNECTED_NOT_DEFAULT -> stringResource(R.string.settings_partner_not_default)

                SmsPartnerState.CONNECTED ->
                    pluralStringResource(R.plurals.settings_partner_connected, partner.checkedToday, partner.checkedToday)
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (state == SmsPartnerState.UNVERIFIED) status.poor else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val action = when (state) {
            SmsPartnerState.NOT_INSTALLED -> R.string.settings_partner_get to onGet
            SmsPartnerState.UNVERIFIED -> R.string.settings_partner_app_info to onAppInfo
            SmsPartnerState.NOT_CONNECTED -> R.string.settings_partner_connect to onConnect
            SmsPartnerState.CONNECTED_NOT_DEFAULT, SmsPartnerState.CONNECTED -> null
        }
        action?.let { (label, onClick) ->
            Spacer(Modifier.height(10.dp))
            FilledTonalButton(onClick = onClick) { Text(stringResource(label)) }
        }
    }
}

@Composable
internal fun AppearanceCard(
    settings: UserSettings,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onDynamicColorToggled: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    SurfaceCard(modifier = modifier.fillMaxWidth()) {
        val labels = mapOf(
            ThemeMode.SYSTEM to R.string.settings_theme_system,
            ThemeMode.LIGHT to R.string.settings_theme_light,
            ThemeMode.DARK to R.string.settings_theme_dark,
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = settings.themeMode == mode,
                    onClick = { onThemeModeSelected(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index, ThemeMode.entries.size),
                ) { Text(stringResource(labels.getValue(mode))) }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_dynamic_color), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.settings_dynamic_color_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = settings.useDynamicColor, onCheckedChange = onDynamicColorToggled)
        }
    }
}

@Composable
internal fun BehaviorInfoCard(behavior: BehaviorType, modifier: Modifier = Modifier) {
    val ui = behavior.presentation
    var expanded by rememberSaveable(behavior) { mutableStateOf(false) }
    SurfaceCard(modifier = modifier.fillMaxWidth(), onClick = { expanded = !expanded }, contentPadding = 16) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(ui.icon, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(ui.title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            val chevron by animateFloatAsState(if (expanded) 180f else 0f, label = "behaviorChevron")
            Icon(Icons.Rounded.ExpandMore, null, modifier = Modifier.rotate(chevron), tint = Color.Gray)
        }
        AnimatedVisibility(expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            Text(
                stringResource(ui.description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
internal fun TrustedAppCard(app: TrustedApp, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    SurfaceCard(modifier = modifier.fillMaxWidth(), contentPadding = 16) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app.packageName, size = 40)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(app.label, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Rounded.RemoveCircleOutline,
                    contentDescription = stringResource(R.string.settings_trusted_remove, app.label),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
internal fun TrustedAppsEmptyCard(modifier: Modifier = Modifier) {
    SurfaceCard(modifier = modifier.fillMaxWidth(), contentPadding = 16) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(14.dp))
            Text(
                stringResource(R.string.settings_trusted_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

internal fun ReportTime.format(): String = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
