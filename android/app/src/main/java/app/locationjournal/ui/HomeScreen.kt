package app.locationjournal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.locationjournal.domain.TrackingState
import app.locationjournal.domain.dayKey
import app.locationjournal.domain.formatClock
import app.locationjournal.domain.formatDistance
import app.locationjournal.domain.formatDuration
import kotlinx.coroutines.delay
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: JournalViewModel, nav: NavController) {
    val settings by viewModel.settings.collectAsState()
    val state by viewModel.trackingState.collectAsState()
    val summary by viewModel.summary.collectAsState()
    val day by viewModel.selectedDay.collectAsState()
    val torch by viewModel.torchState.collectAsState()
    val points by viewModel.dayPoints.collectAsState()
    val visits by viewModel.dayVisits.collectAsState()
    val live by viewModel.liveFix.collectAsState()
    val focus by viewModel.mapTarget.collectAsState()
    val sheet = rememberBottomSheetScaffoldState()
    var follow by remember { mutableStateOf(false) }
    var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
    val requestLocation = rememberLocationPermissionRequest { granted -> if (granted) viewModel.startTracking() }
    val locationOk = hasLocationPermission()
    val night = isNight(hour, settings.nightStartHour, settings.nightEndHour)
    val viewingToday = day == dayKey(System.currentTimeMillis())
    val capture = rememberCameraCapture(
        onPhoto = { uri -> viewModel.importPhotos(listOf(uri), stampHere = true) },
        onDenied = { viewModel.report("Camera permission is needed to take a photo.") },
    )

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            hour = LocalTime.now().hour
        }
    }
    LaunchedEffect(state, settings.followOnStart) {
        if (state == TrackingState.RUNNING && settings.followOnStart) follow = true
        if (state == TrackingState.STOPPED) follow = false
    }
    LaunchedEffect(focus) { if (focus != null) follow = false }

    BottomSheetScaffold(
        scaffoldState = sheet,
        sheetPeekHeight = 196.dp,
        sheetContainerColor = MaterialTheme.colorScheme.surface,
        sheetContent = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(Modifier.weight(1f)) {
                        Text(day, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            when (state) {
                                TrackingState.RUNNING -> "Tracking is on"
                                TrackingState.PAUSED -> "Tracking is paused"
                                TrackingState.STOPPED -> "Tracking is off"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedButton(onClick = { viewModel.selectDay(shiftDay(day, -1)) }) { Text("Prev") }
                    OutlinedButton(onClick = { viewModel.selectDay(shiftDay(day, 1)) }) { Text("Next") }
                }
                Text(
                    "${formatDistance(summary.distanceMeters, settings.units)} · ${formatDuration(summary.trackedMs)} · ${summary.sampleCount} points · ${visits.size} stays",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(modifier = Modifier.weight(1f), onClick = {
                        if (!locationOk) requestLocation()
                        else when (state) {
                            TrackingState.STOPPED -> viewModel.startTracking()
                            TrackingState.RUNNING -> viewModel.pauseTracking()
                            TrackingState.PAUSED -> viewModel.resumeTracking()
                        }
                    }) {
                        Text(when (state) {
                            TrackingState.RUNNING -> "Pause"
                            TrackingState.PAUSED -> "Resume"
                            TrackingState.STOPPED -> "Start"
                        })
                    }
                    if (state != TrackingState.STOPPED) {
                        OutlinedButton(modifier = Modifier.weight(1f), onClick = viewModel::stopTracking) { Text("Stop") }
                    }
                    OutlinedButton(modifier = Modifier.weight(1f), onClick = {
                        if (!locationOk) requestLocation() else viewModel.saveFix()
                    }) { Text("Save fix") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { follow = !follow }) {
                        Text(if (follow) "Following" else "Follow")
                    }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = capture) { Text("Camera") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { nav.navigate("map") }) { Text("Replay") }
                }
                if (night) {
                    Button(
                        onClick = viewModel::toggleTorch,
                        enabled = torch.available,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(if (torch.on) "Flashlight on" else "Flashlight") }
                    Text(
                        "Shown from ${settings.nightStartHour}:00 until ${settings.nightEndHour}:00.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                SectionTitle("Stays")
                if (visits.isEmpty()) {
                    Text("A stay appears after about ${settings.stayMinMinutes} minutes in one place.", style = MaterialTheme.typography.bodyMedium)
                } else {
                    visits.take(8).forEach { visit ->
                        Text(
                            "${visit.title ?: "Stay"} · ${formatClock(visit.start)} · ${formatDuration(visit.durationMs)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                SectionTitle("Open")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { nav.navigate("search") }) { Text("Search") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { nav.navigate("photos") }) { Text("Photos") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { nav.navigate("journal") }) { Text("Notes") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { nav.navigate("timeline") }) { Text("Timeline") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { nav.navigate("places") }) { Text("Places") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { nav.navigate("insights") }) { Text("Insights") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { nav.navigate("reels") }) { Text("Reels") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { nav.navigate("settings") }) { Text("Settings") }
                }
            }
        },
    ) {
        RouteMap(
            points = points,
            visits = visits,
            showRings = settings.showStayRings,
            ringMeters = settings.stayRadiusMeters.toDouble(),
            live = if (viewingToday && state != TrackingState.STOPPED) live else null,
            follow = follow && viewingToday,
            focus = focus,
            replayIndex = -1,
            satellite = false,
            fitKey = day,
            onUserMoved = { follow = false },
            onVisit = {},
            modifier = Modifier.fillMaxSize(),
        )
    }
}

private fun isNight(hour: Int, start: Int, end: Int): Boolean =
    if (start > end) hour >= start || hour < end else hour in start until end

private fun shiftDay(day: String, delta: Int): String {
    val date = java.time.LocalDate.parse(day)
    return date.plusDays(delta.toLong()).toString()
}
