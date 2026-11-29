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
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.locationjournal.data.PhotoEntity
import app.locationjournal.domain.TrackingState
import app.locationjournal.domain.dayKey
import app.locationjournal.domain.formatClock
import app.locationjournal.domain.formatDistance
import app.locationjournal.domain.formatDuration
import kotlinx.coroutines.delay
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalkScreen(viewModel: JournalViewModel, nav: NavController) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val state by viewModel.trackingState.collectAsState()
    val summary by viewModel.summary.collectAsState()
    val day by viewModel.selectedDay.collectAsState()
    val torch by viewModel.torchState.collectAsState()
    val points by viewModel.dayPoints.collectAsState()
    val visits by viewModel.dayVisits.collectAsState()
    val photos by viewModel.photos.collectAsState()
    val live by viewModel.liveFix.collectAsState()
    val focus by viewModel.mapTarget.collectAsState()
    var follow by remember { mutableStateOf(false) }
    var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
    var detailsOpen by remember { mutableStateOf(false) }
    var openPhoto by remember { mutableStateOf<PhotoEntity?>(null) }
    val requestLocation = rememberLocationPermissionRequest { granted -> if (granted) viewModel.startTracking() }
    val locationOk = hasLocationPermission()
    val night = isNight(hour, settings.nightStartHour, settings.nightEndHour)
    val viewingToday = day == dayKey(System.currentTimeMillis())
    val dayPhotos = photos.filter { photo -> photo.t == null || dayKey(photo.t) == day }
    val capture = rememberCameraCapture(
        onPhoto = { uri -> viewModel.importPhotos(listOf(uri), stampHere = true) },
        onDenied = { viewModel.report("Camera permission is needed to take a photo.") },
    )
    val hereLat = live?.lat ?: points.lastOrNull()?.lat
    val hereLng = live?.lng ?: points.lastOrNull()?.lng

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

    Column(Modifier.fillMaxSize()) {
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
            photos = dayPhotos,
            onPhoto = { openPhoto = it },
            modifier = Modifier.fillMaxWidth().weight(0.8f),
        )
        Surface(Modifier.fillMaxWidth().weight(0.2f), color = MaterialTheme.colorScheme.surface) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { viewModel.selectDay(shiftDay(day, -1)) }) { Text("Prev") }
                    Column(Modifier.weight(1f)) {
                        Text(day, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            when (state) {
                                TrackingState.RUNNING -> "Tracking is on"
                                TrackingState.PAUSED -> "Tracking is paused"
                                TrackingState.STOPPED -> "Tracking is off"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    TextButton(onClick = { viewModel.selectDay(shiftDay(day, 1)) }) { Text("Next") }
                }
                Text(
                    "${formatDistance(summary.distanceMeters, settings.units)} · ${formatDuration(summary.trackedMs)} · ${summary.sampleCount} points · ${visits.size} stays · ${dayPhotos.count { it.lat != null }} photos on the map",
                    style = MaterialTheme.typography.bodySmall,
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
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = capture) { Text("Camera") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = {
                        if (hereLat == null || hereLng == null) {
                            viewModel.report("Start tracking or save a fix before copying a location.")
                        } else if (copyLocationLink(context, hereLat, hereLng) == null) {
                            viewModel.report("That location could not be copied.")
                        } else {
                            viewModel.report("Location copied. Paste it in a message. It opens in Google Maps.")
                        }
                    }) { Text("Copy location") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (state != TrackingState.STOPPED) {
                        OutlinedButton(modifier = Modifier.weight(1f), onClick = viewModel::stopTracking) { Text("Stop") }
                    }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { follow = !follow }) {
                        Text(if (follow) "Following" else "Follow")
                    }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { detailsOpen = true }) { Text("Details") }
                    if (night) {
                        FilledTonalButton(
                            modifier = Modifier.weight(1f),
                            onClick = viewModel::toggleTorch,
                            enabled = torch.available,
                        ) { Text(if (torch.on) "Light on" else "Light") }
                    }
                }
            }
        }
    }

    if (detailsOpen) {
        ModalBottomSheet(onDismissRequest = { detailsOpen = false }) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("This trip", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                    if (!locationOk) requestLocation() else viewModel.saveFix()
                }) { Text("Save fix") }
                FilledTonalButton(modifier = Modifier.fillMaxWidth(), onClick = {
                    detailsOpen = false
                    nav.navigate("map")
                }) { Text("Replay the day") }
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
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { detailsOpen = false; nav.navigate("search") }) { Text("Search") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { detailsOpen = false; nav.navigate("photos") }) { Text("Photos") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { detailsOpen = false; nav.navigate("journal") }) { Text("Notes") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { detailsOpen = false; nav.navigate("timeline") }) { Text("Timeline") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { detailsOpen = false; nav.navigate("places") }) { Text("Places") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { detailsOpen = false; nav.navigate("insights") }) { Text("Insights") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { detailsOpen = false; nav.navigate("reels") }) { Text("Reels") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { detailsOpen = false; nav.navigate("settings") }) { Text("Settings") }
                }
            }
        }
    }

    openPhoto?.let { photo ->
        PhotoStage(
            photo = photo,
            onDismiss = { openPhoto = null },
            onSaveDescription = { text ->
                viewModel.updatePhoto(photo.id, text, photo.label.orEmpty(), photo.favorite)
                openPhoto = null
            },
            onCopyLocation = { lat, lng ->
                if (copyLocationLink(context, lat, lng) == null) {
                    viewModel.report("That location could not be copied.")
                } else {
                    viewModel.report("Location copied. Paste it in a message. It opens in Google Maps.")
                }
            },
        )
    }
}

private fun isNight(hour: Int, start: Int, end: Int): Boolean =
    if (start > end) hour >= start || hour < end else hour in start until end

private fun shiftDay(day: String, delta: Int): String {
    val date = java.time.LocalDate.parse(day)
    return date.plusDays(delta.toLong()).toString()
}
