package app.locationjournal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun UpdateScreen(state: UpdateUi, viewModel: UpdateViewModel) {
    val update = when (state) {
        is UpdateUi.Available -> state.update
        is UpdateUi.Downloading -> state.update
        is UpdateUi.Failed -> state.update
        is UpdateUi.NeedsPermission -> state.update
        UpdateUi.Hidden -> return
    }
    val downloading = state is UpdateUi.Downloading
    val fraction = (state as? UpdateUi.Downloading)?.fraction
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Update available", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Version ${update.versionName} is ready. Location journal checked GitHub when you opened the app.",
            style = MaterialTheme.typography.bodyLarge,
        )
        if (update.notes.isNotBlank()) {
            Text(update.notes, style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            "The download is the Android package from the GitHub release. You confirm the install in the system screen. Your journal stays on this device.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (fraction != null) {
            LinearProgressIndicator(progress = { fraction.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            Text("Downloading ${(fraction * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium)
        }
        val detail = when (state) {
            is UpdateUi.Failed -> state.message
            is UpdateUi.NeedsPermission -> state.message
            else -> null
        }
        if (detail != null) {
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = viewModel::downloadAndInstall,
            enabled = !downloading,
            modifier = Modifier.fillMaxWidth(),
        ) { Text(if (downloading) "Downloading…" else "Download and install") }
        OutlinedButton(
            onClick = viewModel::later,
            enabled = !downloading,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Later") }
    }
}
