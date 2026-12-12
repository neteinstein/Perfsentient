package org.neteinstein.perfsentient.performance

import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.neteinstein.perfsentient.core.common.DispatcherProvider
import org.neteinstein.perfsentient.core.domain.usecase.RecordResponsivenessUseCase

/**
 * Samples how smoothly Perfsentient itself runs, as a rough signal of how the device copes.
 *
 * While the activity is started, every frame of its window is reported by FrameMetrics on a
 * background thread; a frame whose total duration exceeds its deadline was visibly late (jank).
 * For a cold start, the time from process start to the first drawn frame is recorded too. When
 * the activity stops, the visit is saved as one sample (see RecordResponsivenessUseCase).
 *
 * Cheap by design: two counters per frame, and nothing at all while the app is in background.
 */
class ResponsivenessTracker(
    private val recordResponsiveness: RecordResponsivenessUseCase,
    dispatchers: DispatcherProvider,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)
    private val frames = AtomicInteger()
    private val jankyFrames = AtomicInteger()
    private val startupMs = AtomicLong(NO_STARTUP)
    private var measureStartup = false
    private var uiStartedInProcess = false

    private val handler: Handler by lazy {
        Handler(HandlerThread("responsiveness", Process.THREAD_PRIORITY_BACKGROUND).apply { start() }.looper)
    }

    private val listener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
        if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) {
            // The first frame always includes inflation and layout: it is the start-up, not jank.
            if (measureStartup && startupMs.get() == NO_STARTUP) {
                startupMs.set(SystemClock.uptimeMillis() - Process.getStartUptimeMillis())
            }
            return@OnFrameMetricsAvailableListener
        }
        frames.incrementAndGet()
        if (metrics.getMetric(FrameMetrics.TOTAL_DURATION) > metrics.getMetric(FrameMetrics.DEADLINE)) {
            jankyFrames.incrementAndGet()
        }
    }

    /**
     * Starts tracking [activity]. Call from onCreate; [isFreshLaunch] is true when there is no saved
     * instance state. Only the first activity of a process started moments ago is a cold start: a
     * process already running for a background worker would make the start-up look huge.
     */
    fun attach(activity: ComponentActivity, isFreshLaunch: Boolean) {
        val sinceProcessStart = SystemClock.uptimeMillis() - Process.getStartUptimeMillis()
        measureStartup = isFreshLaunch && !uiStartedInProcess && sinceProcessStart <= COLD_START_MAX_MS
        uiStartedInProcess = true
        activity.lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    activity.window.addOnFrameMetricsAvailableListener(listener, handler)
                }

                override fun onStop(owner: LifecycleOwner) {
                    runCatching { activity.window.removeOnFrameMetricsAvailableListener(listener) }
                    flush()
                }
            },
        )
    }

    private fun flush() {
        val frameCount = frames.getAndSet(0)
        val janky = jankyFrames.getAndSet(0)
        val startup = startupMs.getAndSet(NO_STARTUP).takeIf { it != NO_STARTUP }
        measureStartup = false
        scope.launch { runCatching { recordResponsiveness(frameCount, janky, startup) } }
    }

    private companion object {
        const val NO_STARTUP = -1L
        const val COLD_START_MAX_MS = 10_000L
    }
}
