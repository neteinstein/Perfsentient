package org.neteinstein.perfsentient.feature.settings.presentation

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.compose.viewmodel.koinViewModel
import org.neteinstein.perfsentient.core.designsystem.behavior.FixAction
import org.neteinstein.perfsentient.core.designsystem.behavior.openFix
import org.neteinstein.perfsentient.core.designsystem.behavior.openPartnerConnect
import org.neteinstein.perfsentient.core.designsystem.behavior.openPartnerStore
import org.neteinstein.perfsentient.core.designsystem.component.SectionHeader
import org.neteinstein.perfsentient.core.designsystem.component.staggeredEntrance
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.PermissionType
import org.neteinstein.perfsentient.feature.settings.R
import org.neteinstein.perfsentient.feature.settings.presentation.component.AboutAuthorCard
import org.neteinstein.perfsentient.feature.settings.presentation.component.AdbGrantDialog
import org.neteinstein.perfsentient.feature.settings.presentation.component.AppearanceCard
import org.neteinstein.perfsentient.feature.settings.presentation.component.BehaviorInfoCard
import org.neteinstein.perfsentient.feature.settings.presentation.component.CollapsibleRow
import org.neteinstein.perfsentient.feature.settings.presentation.component.CollapsibleSectionHeader
import org.neteinstein.perfsentient.feature.settings.presentation.component.MonitoringStatusCard
import org.neteinstein.perfsentient.feature.settings.presentation.component.OtherAppCard
import org.neteinstein.perfsentient.feature.settings.presentation.component.ParentalModeCard
import org.neteinstein.perfsentient.feature.settings.presentation.component.PermissionCard
import org.neteinstein.perfsentient.feature.settings.presentation.component.ReportTimeCard
import org.neteinstein.perfsentient.feature.settings.presentation.component.SecurityAlertsCard
import org.neteinstein.perfsentient.feature.settings.presentation.component.SmsPartnerCard
import org.neteinstein.perfsentient.feature.settings.presentation.component.TrustedAppCard
import org.neteinstein.perfsentient.feature.settings.presentation.component.TrustedAppsEmptyCard

@Composable
fun SettingsRoute(modifier: Modifier = Modifier, viewModel: SettingsViewModel = koinViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(Unit) {
        viewModel.onPermissionsMaybeChanged()
        onPauseOrDispose { }
    }
    SettingsScreen(
        state = state,
        onPermissionsMaybeChanged = viewModel::onPermissionsMaybeChanged,
        onThemeModeSelected = viewModel::onThemeModeSelected,
        onDynamicColorToggled = viewModel::onDynamicColorToggled,
        onReportTimeSelected = viewModel::onReportTimeSelected,
        onUntrustApp = viewModel::onUntrustApp,
        onParentalModeChanged = viewModel::onParentalModeChanged,
        onSecurityAlertsToggled = viewModel::onSecurityAlertsToggled,
        modifier = modifier,
    )
}

@Composable
internal fun SettingsScreen(
    state: SettingsUiState,
    onPermissionsMaybeChanged: () -> Unit,
    onThemeModeSelected: (org.neteinstein.perfsentient.core.model.ThemeMode) -> Unit,
    onDynamicColorToggled: (Boolean) -> Unit,
    onReportTimeSelected: (Int, Int) -> Unit,
    onUntrustApp: (packageName: String) -> Unit,
    onParentalModeChanged: (enabled: Boolean, childAge: Int) -> Unit,
    modifier: Modifier = Modifier,
    onSecurityAlertsToggled: (Boolean) -> Unit = {},
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    var notificationsBlocked by rememberSaveable { mutableStateOf(false) }
    var showAdbDialog by rememberSaveable { mutableStateOf(false) }
    if (showAdbDialog) {
        AdbGrantDialog(
            onDismiss = {
                showAdbDialog = false
                // The grant happens on a computer while this screen stays resumed.
                onPermissionsMaybeChanged()
            },
        )
    }
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // When the system stops showing the dialog the user must enable it from settings.
        if (!granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationsBlocked = activity?.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS) == false
        }
        onPermissionsMaybeChanged()
    }

    val onGrant: (PermissionType) -> Unit = { type ->
        when (type) {
            PermissionType.USAGE_ACCESS ->
                context.launch(PermissionIntents.usageAccess(context), fallback = PermissionIntents.usageAccessFallback())

            PermissionType.POST_NOTIFICATIONS ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationsBlocked) {
                    notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    context.launch(PermissionIntents.appNotificationSettings(context))
                }

            PermissionType.NOTIFICATION_ACCESS -> context.launch(PermissionIntents.notificationAccess())

            PermissionType.APP_INVENTORY -> Unit

            PermissionType.SYSTEM_LOGS -> showAdbDialog = true
        }
    }

    val pendingPermissions = state.permissions.filterNot { it.isGranted }
    val grantedPermissions = state.permissions.filter { it.isGranted }
    var grantedExpanded by rememberSaveable { mutableStateOf(false) }
    var detectionExpanded by rememberSaveable { mutableStateOf(false) }

    val layoutDirection = LocalLayoutDirection.current
    val insets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal).asPaddingValues()
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = insets.calculateStartPadding(layoutDirection) + 20.dp,
            end = insets.calculateEndPadding(layoutDirection) + 20.dp,
            top = insets.calculateTopPadding() + 16.dp,
            bottom = 32.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "title") {
            SectionHeader(
                title = stringResource(R.string.settings_title),
                subtitle = stringResource(R.string.settings_subtitle),
            )
        }
        item(key = "status") {
            MonitoringStatusCard(state, Modifier.staggeredEntrance(0))
        }
        item(key = "permissions_header") {
            SectionHeader(
                title = stringResource(R.string.settings_section_permissions),
                subtitle = stringResource(R.string.settings_section_permissions_desc),
            )
        }
        itemsIndexed(pendingPermissions, key = { _, it -> it.type.name }) { index, permission ->
            PermissionCard(
                permission = permission,
                onGrant = { onGrant(permission.type) },
                modifier = Modifier.animateItem().staggeredEntrance(index + 1),
            )
        }
        if (grantedPermissions.isNotEmpty()) {
            item(key = "permissions_granted_toggle") {
                CollapsibleRow(
                    title = stringResource(R.string.settings_permissions_granted_toggle),
                    expanded = grantedExpanded,
                    onToggle = { grantedExpanded = !grantedExpanded },
                    modifier = Modifier.animateItem(),
                )
            }
            if (grantedExpanded) {
                items(grantedPermissions, key = { it.type.name }) { permission ->
                    PermissionCard(permission = permission, onGrant = { onGrant(permission.type) }, modifier = Modifier.animateItem())
                }
            }
        }
        item(key = "report_header") { SectionHeader(stringResource(R.string.settings_section_report)) }
        item(key = "report_time") {
            ReportTimeCard(time = state.settings.reportTime, onTimeSelected = onReportTimeSelected)
        }
        item(key = "security_alerts") {
            SecurityAlertsCard(enabled = state.settings.securityAlertsEnabled, onToggled = onSecurityAlertsToggled)
        }
        item(key = "sms_partner") {
            SmsPartnerCard(
                partner = state.partner,
                onGet = { context.openPartnerStore() },
                onConnect = { context.openPartnerConnect() },
                onAppInfo = { context.openFix(FixAction.APP_INFO, state.partner.packageName) },
            )
        }
        item(key = "parental_header") {
            SectionHeader(
                title = stringResource(R.string.settings_section_parental),
                subtitle = stringResource(R.string.settings_section_parental_desc),
            )
        }
        item(key = "parental") {
            ParentalModeCard(parental = state.settings.parental, onParentalModeChanged = onParentalModeChanged)
        }
        item(key = "trusted_header") {
            SectionHeader(
                title = stringResource(R.string.settings_section_trusted),
                subtitle = stringResource(R.string.settings_section_trusted_desc),
            )
        }
        if (state.trustedApps.isEmpty()) {
            item(key = "trusted_empty") { TrustedAppsEmptyCard() }
        } else {
            items(state.trustedApps, key = { "trusted_${it.packageName}" }) { app ->
                TrustedAppCard(app = app, onRemove = { onUntrustApp(app.packageName) }, modifier = Modifier.animateItem())
            }
        }
        item(key = "appearance_header") { SectionHeader(stringResource(R.string.settings_section_appearance)) }
        item(key = "appearance") {
            AppearanceCard(
                settings = state.settings,
                onThemeModeSelected = onThemeModeSelected,
                onDynamicColorToggled = onDynamicColorToggled,
            )
        }
        item(key = "detection_header") {
            CollapsibleSectionHeader(
                title = stringResource(R.string.settings_section_detection),
                subtitle = stringResource(R.string.settings_section_detection_desc),
                expanded = detectionExpanded,
                onToggle = { detectionExpanded = !detectionExpanded },
            )
        }
        if (detectionExpanded) {
            itemsIndexed(BehaviorType.entries, key = { _, it -> "behavior_${it.name}" }) { _, behavior ->
                BehaviorInfoCard(behavior, Modifier.animateItem())
            }
        }
        item(key = "about_header") { SectionHeader(stringResource(R.string.settings_section_about)) }
        item(key = "about_author") {
            AboutAuthorCard(onClick = { context.openUrl(AboutLinks.WEBSITE) })
        }
        item(key = "more_apps_header") {
            SectionHeader(
                title = stringResource(R.string.settings_more_apps),
                subtitle = stringResource(R.string.settings_more_apps_desc),
            )
        }
        items(AboutLinks.apps, key = { "app_${it.name}" }) { app ->
            OtherAppCard(
                name = app.name,
                onClick = { context.openStoreSearch(app.name) },
                worksWithPerfsentient = app.worksWithPerfsentient,
            )
        }
        item(key = "footer") {
            Text(
                text = stringResource(R.string.settings_footer),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun Context.launch(intent: Intent, fallback: Intent? = null) {
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        fallback?.let { runCatching { startActivity(it) } }
    } catch (_: SecurityException) {
        fallback?.let { runCatching { startActivity(it) } }
    }
}

private fun Context.openUrl(url: String) {
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Opens a Play Store search for [name]; the web results page when no store app handles it. Needs no INTERNET permission. */
private fun Context.openStoreSearch(name: String) {
    val query = Uri.encode(name)
    try {
        startActivity(Intent(Intent.ACTION_VIEW, "market://search?q=$query&c=apps".toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        openUrl("https://play.google.com/store/search?q=$query&c=apps")
    }
}

private object AboutLinks {
    const val WEBSITE = "https://pedrovicente.pt"

    class OtherApp(val name: String, val worksWithPerfsentient: Boolean = false)

    val apps = listOf(OtherApp("Signum Wi-Fi"), OtherApp("Private DNS Changer"), OtherApp("SMS Toolbox", worksWithPerfsentient = true))
}
