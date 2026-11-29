package app.locationjournal.tracking

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import app.locationjournal.domain.TrackingAction
import app.locationjournal.domain.TrackingState
import app.locationjournal.domain.TrackingTransitions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class LiveFix(val lat: Double, val lng: Double, val accuracy: Float, val t: Long)

@Singleton
class TrackingController @Inject constructor(@ApplicationContext private val context: Context) {
    private val prefs = context.getSharedPreferences("tracking_state", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(readPersisted())
    val state: StateFlow<TrackingState> = _state.asStateFlow()
    private val _live = MutableStateFlow<LiveFix?>(null)
    val live: StateFlow<LiveFix?> = _live.asStateFlow()

    fun publishLive(fix: LiveFix) {
        if (fix.lat.isFinite() && fix.lng.isFinite()) _live.value = fix
    }

    fun clearLive() {
        _live.value = null
    }

    fun current(): TrackingState = _state.value

    fun start() = dispatch(TrackingAction.START)

    fun pause() = dispatch(TrackingAction.PAUSE)

    fun resume() = dispatch(TrackingAction.RESUME)

    fun stop() = dispatch(TrackingAction.STOP)

    fun captureFix(replaceHourly: Boolean) {
        if (!canLocate()) return
        val intent = Intent(context, JournalTrackingService::class.java).apply {
            action = JournalTrackingService.ACTION_FIX
            putExtra(JournalTrackingService.EXTRA_REPLACE_HOURLY, replaceHourly)
        }
        deliver(intent)
    }

    /** Used by the service and boot receiver after Android restarts the process. */
    fun syncFromSystem(state: TrackingState) {
        prefs.edit().putString(KEY_STATE, state.name).apply()
        _state.value = state
    }

    private fun dispatch(action: TrackingAction) {
        val next = TrackingTransitions.next(_state.value, action)
        if (next != TrackingState.STOPPED && !canLocate()) {
            syncFromSystem(TrackingState.STOPPED)
            return
        }
        prefs.edit().putString(KEY_STATE, next.name).apply()
        _state.value = next
        val intent = Intent(context, JournalTrackingService::class.java).apply {
            this.action = when (action) {
                TrackingAction.START -> JournalTrackingService.ACTION_START
                TrackingAction.PAUSE -> JournalTrackingService.ACTION_PAUSE
                TrackingAction.RESUME -> JournalTrackingService.ACTION_RESUME
                TrackingAction.STOP -> JournalTrackingService.ACTION_STOP
            }
        }
        // stopService() can drop a start that has not called startForeground() yet.
        // Android then kills the process. Every action, including stop, is delivered
        // through onStartCommand so the service can enter the foreground first.
        deliver(intent)
    }

    private fun deliver(intent: Intent) {
        try {
            context.startForegroundService(intent)
        } catch (_: Exception) {
            syncFromSystem(TrackingState.STOPPED)
        }
    }

    private fun canLocate(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun readPersisted(): TrackingState =
        runCatching { TrackingState.valueOf(prefs.getString(KEY_STATE, null) ?: "STOPPED") }
            .getOrDefault(TrackingState.STOPPED)

    private companion object {
        const val KEY_STATE = "state"
    }
}
