package org.neteinstein.perfsentient.feature.apps.presentation.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import org.neteinstein.perfsentient.core.designsystem.R as CoreR
import org.neteinstein.perfsentient.core.designsystem.behavior.EvidenceSummary
import org.neteinstein.perfsentient.core.designsystem.behavior.ExpectedRoleHint
import org.neteinstein.perfsentient.core.designsystem.behavior.FixAction
import org.neteinstein.perfsentient.core.designsystem.behavior.fixAction
import org.neteinstein.perfsentient.core.designsystem.behavior.label
import org.neteinstein.perfsentient.core.designsystem.behavior.openFix
import org.neteinstein.perfsentient.core.designsystem.behavior.presentation
import org.neteinstein.perfsentient.core.designsystem.component.AppIcon
import org.neteinstein.perfsentient.core.designsystem.component.StatusChip
import org.neteinstein.perfsentient.core.designsystem.component.SurfaceCard
import org.neteinstein.perfsentient.core.designsystem.theme.PerfsentienceTheme
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.FlaggedApp
import org.neteinstein.perfsentient.feature.apps.R

private fun LocalDate.display(): String = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

/**
 * One flagged app. Trusted apps get the secondary (teal) tint and chip, apps that are still
 * flagged keep the severity colours, so the two are told apart at a glance. Ignored behaviours
 * are greyed out.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AppRow(app: FlaggedApp, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val status = PerfsentienceTheme.status
    val scheme = MaterialTheme.colorScheme
    val colors = CardDefaults.cardColors(
        containerColor = if (app.isTrusted) scheme.secondaryContainer.copy(alpha = 0.45f) else scheme.surfaceContainerLow,
    )
    val border = BorderStroke(
        1.dp,
        if (app.isTrusted) scheme.secondary.copy(alpha = 0.6f) else scheme.outlineVariant.copy(alpha = 0.5f),
    )
    Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, colors = colors, border = border) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app.packageName)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.appLabel, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                val worst = app.worstSeverity
                when {
                    app.isTrusted ->
                        StatusChip(stringResource(R.string.apps_trusted_chip), scheme.secondary, icon = Icons.Rounded.VerifiedUser)

                    worst != null -> StatusChip(stringResource(worst.label), status.forSeverity(worst))

                    app.ignoredBehaviors.isNotEmpty() ->
                        StatusChip(stringResource(R.string.apps_ignored_chip), scheme.outline, icon = Icons.Rounded.VisibilityOff)
                }
            }
            Spacer(Modifier.height(10.dp))
            if (app.findings.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    app.findings.forEach { finding ->
                        val ui = finding.type.presentation
                        val color = when {
                            app.isTrusted -> scheme.secondary
                            app.isIgnored(finding.type) -> scheme.outline
                            else -> status.forSeverity(finding.severity)
                        }
                        StatusChip(stringResource(ui.title), color, icon = ui.icon)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Text(app.flaggedSummary(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FlaggedApp.flaggedSummary(): String {
    val last = lastFlagged ?: return stringResource(R.string.apps_never_flagged)
    return stringResource(
        R.string.apps_sheet_flagged_summary,
        stringResource(R.string.apps_last_flagged, last.display()),
        pluralStringResource(R.plurals.apps_days_flagged, daysFlagged, daysFlagged),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppDetailsSheet(
    app: FlaggedApp,
    onTrust: () -> Unit,
    onUntrust: () -> Unit,
    onDismiss: () -> Unit,
    onIgnore: (BehaviorType) -> Unit = {},
    onUnignore: (BehaviorType) -> Unit = {},
) {
    val context = LocalContext.current
    val status = PerfsentienceTheme.status
    val scheme = MaterialTheme.colorScheme
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app.packageName, size = 56)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.appLabel, style = MaterialTheme.typography.headlineSmall)
                    Text(app.packageName, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
            // Ignored behaviours with no finding left in the history are still listed, so they can be restored.
            val ignoredOnly = (app.ignoredBehaviors - app.findings.map { it.type }.toSet()).sortedBy { it.ordinal }
            if (app.findings.isEmpty() && ignoredOnly.isEmpty()) {
                Text(
                    stringResource(R.string.apps_sheet_no_findings),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                app.findings.forEach { finding ->
                    val ignored = app.isIgnored(finding.type)
                    BehaviorRow(
                        type = finding.type,
                        color = if (ignored) scheme.outline else status.forSeverity(finding.severity),
                        chip = stringResource(if (ignored) R.string.apps_ignored_chip else finding.severity.label),
                    )
                    Column(Modifier.padding(start = 32.dp)) {
                        EvidenceSummary(finding, expandable = false)
                        val fix = finding.fixAction
                        if (fix != FixAction.APP_INFO && !ignored) {
                            TextButton(onClick = { context.openFix(fix, finding.packageName) }, contentPadding = PaddingValues(0.dp)) {
                                Text(stringResource(fix.label))
                            }
                        }
                        if (!app.isTrusted) {
                            app.pendingSuggestions[finding.type]?.let { role -> ExpectedRoleHint(role) }
                            IgnoreToggle(ignored, onIgnore = { onIgnore(finding.type) }, onUnignore = { onUnignore(finding.type) })
                        }
                    }
                }
                ignoredOnly.forEach { type ->
                    BehaviorRow(type = type, color = scheme.outline, chip = stringResource(R.string.apps_ignored_chip))
                    Column(Modifier.padding(start = 32.dp)) {
                        IgnoreToggle(ignored = true, onIgnore = { onIgnore(type) }, onUnignore = { onUnignore(type) })
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(app.flaggedSummary(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                if (!app.isTrusted) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        stringResource(R.string.apps_sheet_ignore_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            FilledTonalButton(onClick = { context.openFix(FixAction.APP_INFO, app.packageName) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(FixAction.APP_INFO.label))
            }
            Spacer(Modifier.height(8.dp))
            if (app.isTrusted) {
                OutlinedButton(onClick = onUntrust, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.RemoveCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.apps_sheet_untrust))
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.apps_sheet_untrust_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                Button(onClick = onTrust, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.apps_sheet_trust))
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.apps_sheet_trust_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Icon, behaviour title and a chip (severity, or "Ignored"). */
@Composable
private fun BehaviorRow(type: BehaviorType, color: Color, chip: String) {
    val ui = type.presentation
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(ui.icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(stringResource(ui.title), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
        StatusChip(chip, color)
    }
}

/** "Ignore for this app" or, once ignored, "Report again". */
@Composable
private fun IgnoreToggle(ignored: Boolean, onIgnore: () -> Unit, onUnignore: () -> Unit) {
    TextButton(onClick = if (ignored) onUnignore else onIgnore, contentPadding = PaddingValues(0.dp)) {
        Icon(
            if (ignored) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(stringResource(if (ignored) R.string.apps_sheet_unignore else R.string.apps_sheet_ignore))
    }
}

/** "Suggested to ignore": behaviours that are normal for the well-known apps showing them, ignored in one tap. */
@Composable
internal fun IgnoreSuggestionsCard(count: Int, onIgnoreAll: () -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    SurfaceCard(modifier = modifier.fillMaxWidth(), contentPadding = 16) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = scheme.secondary)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.apps_suggest_title), style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    pluralStringResource(R.plurals.apps_suggest_desc, count, count),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    stringResource(CoreR.string.expected_role_check),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(onClick = onIgnoreAll) {
                    Icon(Icons.Rounded.VisibilityOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.apps_suggest_ignore_all))
                }
            }
        }
    }
}

@Composable
internal fun AppsEmptyCard(modifier: Modifier = Modifier) {
    SurfaceCard(modifier = modifier.fillMaxWidth(), contentPadding = 16) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(14.dp))
            Text(
                stringResource(R.string.apps_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
