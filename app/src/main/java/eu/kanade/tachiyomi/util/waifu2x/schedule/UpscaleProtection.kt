package eu.kanade.tachiyomi.util.waifu2x.schedule

import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.PowerManager
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.annotation.RequiresApi
import androidx.core.content.getSystemService
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import eu.kanade.tachiyomi.ui.reader.setting.ReaderPreferences
import eu.kanade.tachiyomi.util.waifu2x.EnhancementMode
import eu.kanade.tachiyomi.util.waifu2x.ImageEnhancer
import eu.kanade.tachiyomi.util.waifu2x.progress.PauseReason
import eu.kanade.tachiyomi.util.waifu2x.progress.UpscaleProgressStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// MIKO --> R2.8
/**
 * The protection pause: [ProtectionPolicy] fed with the reader's frame times and the device's
 * thermal status. While [paused] is true the enhancer queue takes no new work (the request in
 * flight finishes) and the indicator reads "Paused so reading stays smooth" (R2.3).
 */
object UpscaleProtection {
    private val policy = ProtectionPolicy()
    private val lock = Any()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val store by lazy { Injekt.get<UpscaleProgressStore>() }
    private val preferences by lazy { Injekt.get<ReaderPreferences>() }

    private val pausedState = MutableStateFlow(false)
    val paused: StateFlow<Boolean> = pausedState.asStateFlow()

    private var resumeJob: Job? = null

    /** A frame of the reader took [durationMs]; called off the main thread. */
    fun onFrame(durationMs: Long) {
        val now = SystemClock.uptimeMillis()
        // Remote work is network wait: frames never pause it (ProtectionPolicy.framesCount).
        val workActive = ImageEnhancer.hasPendingWork &&
            ProtectionPolicy.framesCount(preferences.enhancementMode().get())
        val changed = synchronized(lock) {
            val before = policy.paused
            policy.onFrame(durationMs, now, workActive) != before
        }
        if (changed) publish()
    }

    /** `PowerManager.THERMAL_STATUS_*`; only on-device enhancement is paused for heat. */
    fun onThermalStatus(status: Int) {
        val severe = status >= PowerManager.THERMAL_STATUS_SEVERE &&
            preferences.enhancementMode().get() == EnhancementMode.LOCAL
        val now = SystemClock.uptimeMillis()
        val changed = synchronized(lock) {
            val before = policy.paused
            policy.onThermal(severe, now) != before
        }
        if (changed) publish()
    }

    /** Suspends while the protection pause is on. */
    suspend fun awaitClear() {
        if (pausedState.value) pausedState.first { !it }
    }

    private fun publish() {
        val paused = synchronized(lock) { policy.paused }
        pausedState.value = paused
        reportToStore(paused)
        if (paused) scheduleResume()
    }

    private fun scheduleResume() {
        synchronized(lock) {
            resumeJob?.cancel()
            resumeJob = startResumeTimer()
        }
    }

    private fun startResumeTimer(): Job =
        scope.launch {
            while (true) {
                val resumeAt = synchronized(lock) { policy.resumeAt() } ?: break
                delay((resumeAt - SystemClock.uptimeMillis()).coerceAtLeast(MIN_TICK_MS))
                val stillPaused = synchronized(lock) { policy.tick(SystemClock.uptimeMillis()) }
                if (!stillPaused) {
                    publish()
                    break
                }
            }
        }

    /** Never overrides a pause the user chose, and never clears one it didn't set. */
    private fun reportToStore(paused: Boolean) {
        val snapshot = store.snapshot.value
        val chapterId = snapshot.activeChapterId ?: return
        val current = snapshot.chapters[chapterId]?.paused
        when {
            paused && current == null -> store.setPaused(chapterId, PauseReason.INPUT_PROTECTION)
            !paused && current == PauseReason.INPUT_PROTECTION -> store.setPaused(chapterId, null)
        }
    }

    private const val MIN_TICK_MS = 250L
}

/**
 * Feeds [UpscaleProtection] while the reader is started: per-frame durations from
 * `FrameMetrics` (delivered on its own thread, never the main one) and, on API 29+, the thermal
 * status. Installed by the reader activity with [install].
 */
class UpscaleFrameMonitor private constructor(private val activity: ComponentActivity) : DefaultLifecycleObserver {
    private var thread: HandlerThread? = null

    private val frameListener = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
        UpscaleProtection.onFrame(metrics.getMetric(FrameMetrics.TOTAL_DURATION) / NANOS_PER_MS)
    }

    private val thermalListener: Any? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) createThermalListener() else null

    override fun onStart(owner: LifecycleOwner) {
        val handlerThread = HandlerThread("UpscaleFrameMonitor").also { it.start() }
        thread = handlerThread
        activity.window.addOnFrameMetricsAvailableListener(frameListener, Handler(handlerThread.looper))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) addThermalListener()
    }

    override fun onStop(owner: LifecycleOwner) {
        runCatching { activity.window.removeOnFrameMetricsAvailableListener(frameListener) }
        thread?.quitSafely()
        thread = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) removeThermalListener()
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun createThermalListener(): PowerManager.OnThermalStatusChangedListener =
        PowerManager.OnThermalStatusChangedListener { status -> UpscaleProtection.onThermalStatus(status) }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun addThermalListener() {
        val listener = thermalListener as? PowerManager.OnThermalStatusChangedListener ?: return
        activity.getSystemService<PowerManager>()?.addThermalStatusListener(listener)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun removeThermalListener() {
        val listener = thermalListener as? PowerManager.OnThermalStatusChangedListener ?: return
        activity.getSystemService<PowerManager>()?.removeThermalStatusListener(listener)
    }

    companion object {
        private const val NANOS_PER_MS = 1_000_000L

        fun install(activity: ComponentActivity) {
            activity.lifecycle.addObserver(UpscaleFrameMonitor(activity))
        }
    }
}
// MIKO <--
