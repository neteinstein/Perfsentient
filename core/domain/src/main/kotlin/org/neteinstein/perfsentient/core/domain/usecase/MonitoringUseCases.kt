package org.neteinstein.perfsentient.core.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import org.neteinstein.perfsentient.core.common.MILLIS_IN_HOUR
import org.neteinstein.perfsentient.core.common.TimeProvider
import org.neteinstein.perfsentient.core.domain.repository.MonitoringScheduler
import org.neteinstein.perfsentient.core.domain.repository.NotificationStatsRepository
import org.neteinstein.perfsentient.core.domain.repository.PermissionRepository
import org.neteinstein.perfsentient.core.domain.repository.ResponsivenessRepository
import org.neteinstein.perfsentient.core.domain.repository.SettingsRepository
import org.neteinstein.perfsentient.core.domain.repository.VitalsRepository
import org.neteinstein.perfsentient.core.model.ResponsivenessSample
import org.neteinstein.perfsentient.core.model.allRequiredGranted

enum class MonitoringState { ACTIVE, WAITING_FOR_PERMISSIONS }

class ObserveMonitoringStateUseCase(
    private val permissionRepository: PermissionRepository,
    private val settingsRepository: SettingsRepository,
) {
    operator fun invoke(): Flow<MonitoringState> = combine(
        permissionRepository.permissions,
        settingsRepository.settings,
    ) { permissions, settings ->
        if (permissions.allRequiredGranted && settings.monitoringEnabled) {
            MonitoringState.ACTIVE
        } else {
            MonitoringState.WAITING_FOR_PERMISSIONS
        }
    }
}

/**
 * Starts monitoring as soon as every required permission is granted and stops it if one is
 * revoked. Idempotent: safe to call on every resume.
 */
class SyncMonitoringUseCase(
    private val permissionRepository: PermissionRepository,
    private val settingsRepository: SettingsRepository,
    private val scheduler: MonitoringScheduler,
) {
    suspend operator fun invoke() {
        permissionRepository.refresh()
        val granted = permissionRepository.permissions.value.allRequiredGranted
        val settings = settingsRepository.settings.first()
        when {
            granted -> {
                // Ensure unconditionally: unique work makes this cheap and it self-heals if the
                // OS dropped our jobs (e.g. after a force-stop).
                scheduler.ensureScheduled(settings.reportTime)
                if (!settings.monitoringEnabled) settingsRepository.setMonitoringEnabled(true)
            }

            settings.monitoringEnabled -> {
                scheduler.cancel()
                settingsRepository.setMonitoringEnabled(false)
            }
        }
    }
}

/** Captures one vitals sample and prunes stale data. Called periodically by the sampler. */
class RecordVitalSampleUseCase(
    private val vitalsRepository: VitalsRepository,
    private val notificationStatsRepository: NotificationStatsRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke() {
        vitalsRepository.save(vitalsRepository.capture())
        val cutoff = timeProvider.now().toEpochMilli() - RETENTION_HOURS * MILLIS_IN_HOUR
        vitalsRepository.deleteOlderThan(cutoff)
        notificationStatsRepository.deleteOlderThan(cutoff)
    }

    private companion object {
        const val RETENTION_HOURS = 24L * 7
    }
}

class RecordNotificationUseCase(
    private val repository: NotificationStatsRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(packageName: String) = repository.increment(packageName, timeProvider.now().toEpochMilli())
}

/**
 * Saves how smoothly Perfsentient's own screens ran during a visit (frames drawn, frames that
 * missed their deadline, cold-start time) and drops samples older than a week. Visits that drew
 * nothing and were not a cold start are not stored.
 */
class RecordResponsivenessUseCase(
    private val repository: ResponsivenessRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(frameCount: Int, jankyFrameCount: Int, startupMs: Long?) {
        if (frameCount <= 0 && startupMs == null) return
        val now = timeProvider.now().toEpochMilli()
        repository.save(
            ResponsivenessSample(
                timestamp = now,
                frameCount = frameCount.coerceAtLeast(0),
                jankyFrameCount = jankyFrameCount.coerceIn(0, frameCount.coerceAtLeast(0)),
                startupMs = startupMs?.takeIf { it > 0 },
            ),
        )
        repository.deleteOlderThan(now - RETENTION_HOURS * MILLIS_IN_HOUR)
    }

    private companion object {
        const val RETENTION_HOURS = 24L * 7
    }
}
