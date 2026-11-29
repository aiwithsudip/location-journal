package app.locationjournal.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.locationjournal.update.AppUpdateClient
import app.locationjournal.update.RemoteUpdate
import app.locationjournal.update.UpdateCatalog
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface UpdateUi {
    data object Hidden : UpdateUi
    data class Available(val update: RemoteUpdate) : UpdateUi
    data class Downloading(val update: RemoteUpdate, val fraction: Float) : UpdateUi
    data class NeedsPermission(val update: RemoteUpdate, val message: String) : UpdateUi
    data class Failed(val update: RemoteUpdate, val message: String) : UpdateUi
}

@HiltViewModel
class UpdateViewModel @Inject constructor(
    @ApplicationContext context: Context,
) : ViewModel() {
    private val client = AppUpdateClient(context)
    private val _state = MutableStateFlow<UpdateUi>(UpdateUi.Hidden)
    val state: StateFlow<UpdateUi> = _state.asStateFlow()
    private var dismissedCode = 0
    private var checked = false

    fun check() {
        if (checked) return
        checked = true
        viewModelScope.launch {
            val update = withContext(Dispatchers.IO) { runCatching { client.fetchLatest() }.getOrNull() } ?: return@launch
            val installed = withContext(Dispatchers.IO) { runCatching { client.installedVersionCode() }.getOrDefault(0L) }
            if (!UpdateCatalog.isNewer(update.versionCode, installed)) return@launch
            if (dismissedCode == update.versionCode) return@launch
            _state.value = UpdateUi.Available(update)
        }
    }

    fun later() {
        val code = currentUpdate()?.versionCode ?: return
        dismissedCode = code
        _state.value = UpdateUi.Hidden
    }

    fun downloadAndInstall() {
        val update = currentUpdate() ?: return
        if (_state.value is UpdateUi.Downloading) return
        viewModelScope.launch {
            val file = runCatching {
                withContext(Dispatchers.IO) {
                    client.download(update) { fraction ->
                        _state.value = UpdateUi.Downloading(update, fraction)
                    }
                }
            }.getOrElse {
                _state.value = UpdateUi.Failed(update, it.message ?: "The download failed.")
                return@launch
            }
            val message = runCatching { client.beginInstall(file) }.getOrElse {
                _state.value = UpdateUi.Failed(update, it.message ?: "The installer could not open.")
                return@launch
            }
            _state.value = if (message == null) UpdateUi.Available(update) else UpdateUi.NeedsPermission(update, message)
        }
    }

    private fun currentUpdate(): RemoteUpdate? = when (val current = _state.value) {
        is UpdateUi.Available -> current.update
        is UpdateUi.Failed -> current.update
        is UpdateUi.NeedsPermission -> current.update
        is UpdateUi.Downloading -> current.update
        UpdateUi.Hidden -> null
    }
}
