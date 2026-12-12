package org.neteinstein.perfsentient.feature.report.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.neteinstein.perfsentient.core.domain.usecase.GenerateDailyReportUseCase
import org.neteinstein.perfsentient.core.domain.usecase.IgnoreBehaviorUseCase
import org.neteinstein.perfsentient.core.domain.usecase.MonitoringState
import org.neteinstein.perfsentient.core.domain.usecase.ObserveBatteryHistoryUseCase
import org.neteinstein.perfsentient.core.domain.usecase.ObserveLatestReportUseCase
import org.neteinstein.perfsentient.core.domain.usecase.ObserveMonitoringStateUseCase
import org.neteinstein.perfsentient.core.domain.usecase.ObserveReportHistoryUseCase
import org.neteinstein.perfsentient.core.domain.usecase.ObserveSettingsUseCase
import org.neteinstein.perfsentient.core.domain.usecase.SuggestIgnoresUseCase
import org.neteinstein.perfsentient.core.domain.usecase.TrustAppUseCase
import org.neteinstein.perfsentient.core.domain.usecase.UnignoreBehaviorUseCase
import org.neteinstein.perfsentient.core.domain.usecase.UntrustAppUseCase
import org.neteinstein.perfsentient.core.model.BatteryHistory
import org.neteinstein.perfsentient.core.model.BatterySort
import org.neteinstein.perfsentient.core.model.BehaviorType
import org.neteinstein.perfsentient.core.model.DailyReport
import org.neteinstein.perfsentient.core.model.ExpectedRole
import org.neteinstein.perfsentient.core.model.ReportTime

data class ReportUiState(
    val isLoading: Boolean = true,
    val monitoringState: MonitoringState = MonitoringState.WAITING_FOR_PERMISSIONS,
    val report: DailyReport? = null,
    val history: List<DailyReport> = emptyList(),
    val isGenerating: Boolean = false,
    val reportTime: ReportTime = ReportTime.DEFAULT,
    /** Estimated battery vs time open per app for the last 7 days, already in [batterySort] order. */
    val battery: BatteryHistory = BatteryHistory.EMPTY,
    val batterySort: BatterySort = BatterySort.MOST_BATTERY,
    /** Per package, the report's behaviours that are normal for that well-known app, and why. */
    val suggestions: Map<String, Map<BehaviorType, ExpectedRole>> = emptyMap(),
)

sealed interface ReportEvent {
    data object GenerationFailed : ReportEvent

    /** Shown as a snackbar with an "Undo" action. */
    data class AppTrusted(val packageName: String, val label: String) : ReportEvent

    /** Shown as a snackbar with an "Undo" action. */
    data class BehaviorIgnored(val packageName: String, val label: String, val type: BehaviorType) : ReportEvent
}

class ReportViewModel(
    observeLatestReport: ObserveLatestReportUseCase,
    observeReportHistory: ObserveReportHistoryUseCase,
    observeMonitoringState: ObserveMonitoringStateUseCase,
    observeSettings: ObserveSettingsUseCase,
    observeBatteryHistory: ObserveBatteryHistoryUseCase,
    private val generateDailyReport: GenerateDailyReportUseCase,
    private val trustApp: TrustAppUseCase,
    private val untrustApp: UntrustAppUseCase,
    private val ignoreBehavior: IgnoreBehaviorUseCase,
    private val unignoreBehavior: UnignoreBehaviorUseCase,
    private val suggestIgnores: SuggestIgnoresUseCase,
) : ViewModel() {

    private val generating = MutableStateFlow(false)
    private val batterySort = MutableStateFlow(BatterySort.MOST_BATTERY)
    private val eventChannel = Channel<ReportEvent>(Channel.BUFFERED)
    val events: Flow<ReportEvent> = eventChannel.receiveAsFlow()

    private val batteryState = combine(observeBatteryHistory(HISTORY_DAYS), batterySort, generating) { battery, sort, isGenerating ->
        BatteryState(battery.sortedBy(sort), sort, isGenerating)
    }

    val uiState: StateFlow<ReportUiState> = combine(
        observeLatestReport(),
        observeReportHistory(HISTORY_DAYS),
        observeMonitoringState(),
        observeSettings(),
        batteryState,
    ) { report, history, monitoring, settings, battery ->
        ReportUiState(
            isLoading = false,
            monitoringState = monitoring,
            report = report,
            history = history.sortedBy { it.date },
            isGenerating = battery.isGenerating,
            reportTime = settings.reportTime,
            battery = battery.history,
            batterySort = battery.sort,
            suggestions = report?.let { suggestIgnores(it.findings) }.orEmpty(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), ReportUiState())

    fun onAnalyseNow() {
        if (generating.value) return
        viewModelScope.launch {
            generating.value = true
            try {
                generateDailyReport()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                eventChannel.send(ReportEvent.GenerationFailed)
            } finally {
                generating.value = false
            }
        }
    }

    /** Adds the app to the allowlist: it disappears from the report and the score is recomputed. */
    fun onTrustApp(packageName: String, label: String) {
        viewModelScope.launch {
            trustApp(packageName, label)
            eventChannel.send(ReportEvent.AppTrusted(packageName, label))
        }
    }

    fun onUndoTrust(packageName: String) {
        viewModelScope.launch { untrustApp(packageName) }
    }

    /** Stops reporting one behaviour of the app; its other behaviours stay in the report. */
    fun onIgnoreBehavior(packageName: String, label: String, type: BehaviorType) {
        viewModelScope.launch {
            ignoreBehavior(packageName, label, type)
            eventChannel.send(ReportEvent.BehaviorIgnored(packageName, label, type))
        }
    }

    fun onUndoIgnore(packageName: String, type: BehaviorType) {
        viewModelScope.launch { unignoreBehavior(packageName, type) }
    }

    fun onBatterySortChange(sort: BatterySort) {
        batterySort.value = sort
    }

    private data class BatteryState(val history: BatteryHistory, val sort: BatterySort, val isGenerating: Boolean)

    private companion object {
        const val HISTORY_DAYS = 7
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
