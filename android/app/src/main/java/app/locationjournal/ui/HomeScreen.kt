package app.locationjournal.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.locationjournal.data.PhotoEntity
import app.locationjournal.domain.TrackingState
import app.locationjournal.domain.dayKey
import app.locationjournal.domain.formatClock
import app.locationjournal.domain.formatDistance
import app.locationjournal.domain.formatDuration
import app.locationjournal.domain.spokenDay
import app.locationjournal.domain.weekdayName
import kotlinx.coroutines.delay
import java.time.LocalTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: JournalViewModel, nav: NavController) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val state by viewModel.trackingState.collectAsState()
    val summary by viewModel.summary.collectAsState()
    val day by viewModel.selectedDay.collectAsState()
    val torch by viewModel.torchState.collectAsState()
    val points by viewModel.dayPoints.collectAsState()
    val visits by viewModel.dayVisits.collectAsState()
    val places by viewModel.places.collectAsState()
    val photos by viewModel.photos.collectAsState()
    val live by viewModel.liveFix.collectAsState()
    val focus by viewModel.mapTarget.collectAsState()
    var hour by remember { mutableIntStateOf(LocalTime.now().hour) }
    var moreOpen by remember { mutableStateOf(false) }
    var openPhoto by remember { mutableStateOf<PhotoEntity?>(null) }
    val requestLocation = rememberLocationPermissionRequest { granted ->
        if (granted) {
            viewModel.startTracking()
            nav.navigate("walk")
        }
    }
    val locationOk = hasLocationPermission()
    val night = isNight(hour, settings.nightStartHour, settings.nightEndHour)
    val viewingToday = day == dayKey(System.currentTimeMillis())
    val dayPhotos = photos.filter { photo -> photo.t == null || dayKey(photo.t) == day }
    val hero = dayPhotos.filter { !it.appPath.isNullOrBlank() }.maxByOrNull { it.t ?: 0L }
    val placeNames = places.associate { it.id to it.name.orEmpty() }
    val stay = visits.maxByOrNull { it.durationMs }
    val stayName = stay?.let { visit ->
        visit.title?.takeIf { it.isNotBlank() && !it.startsWith("Place near") }
            ?: placeNames[visit.placeId]?.takeIf { it.isNotBlank() && !it.startsWith("Place near") }
    }
    val line = spokenDay(
        viewingToday = viewingToday,
        weekday = weekdayName(day),
        hour = hour,
        distanceMeters = summary.distanceMeters,
        distanceLabel = formatDistance(summary.distanceMeters, settings.units),
        stayName = stayName,
        stayDuration = stay?.let { formatDuration(it.durationMs) },
        photoCount = dayPhotos.size,
        trackingOn = state == TrackingState.RUNNING,
    )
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

    fun openWalk(start: Boolean) {
        if (!locationOk) {
            requestLocation()
            return
        }
        if (start && state == TrackingState.STOPPED) viewModel.startTracking()
        if (start && state == TrackingState.PAUSED) viewModel.resumeTracking()
        nav.navigate("walk")
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { viewModel.selectDay(shiftDay(day, -1)) }) { Text("Earlier") }
            TextButton(onClick = { viewModel.selectDay(shiftDay(day, 1)) }) { Text("Later") }
        }
        Text(
            line.kicker.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold,
        )
        Text(line.lead, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        if (line.detail.isNotBlank()) {
            Text(line.detail, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        hero?.appPath?.let { path ->
            Box(
                Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(24.dp)).clickable { openPhoto = hero },
            ) {
                StillReelImage(path, Modifier.fillMaxSize())
                Text(
                    hero.caption?.takeIf { it.isNotBlank() } ?: hero.label?.takeIf { it.isNotBlank() } ?: "Today",
                    modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Box(
            Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(18.dp)).clickable { nav.navigate("walk") },
        ) {
            RouteMap(
                points = points,
                visits = visits,
                showRings = false,
                ringMeters = settings.stayRadiusMeters.toDouble(),
                live = if (viewingToday && state != TrackingState.STOPPED) live else null,
                follow = false,
                focus = focus,
                replayIndex = -1,
                satellite = false,
                fitKey = day,
                onUserMoved = {},
                onVisit = {},
                photos = dayPhotos,
                onPhoto = { openPhoto = it },
                modifier = Modifier.fillMaxSize(),
            )
            Box(Modifier.matchParentSize().clickable { nav.navigate("walk") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DayChip(formatDistance(summary.distanceMeters, settings.units))
            DayChip(formatDuration(summary.trackedMs))
            DayChip(if (dayPhotos.size == 1) "1 photo" else "${dayPhotos.size} photos")
        }
        Button(modifier = Modifier.fillMaxWidth(), onClick = { openWalk(start = state != TrackingState.RUNNING) }) {
            Text(when (state) {
                TrackingState.RUNNING -> "Open the walk"
                TrackingState.PAUSED -> "Continue the walk"
                TrackingState.STOPPED -> "Start walking"
            })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(modifier = Modifier.weight(1f), onClick = capture) { Text("Add a photo") }
            OutlinedButton(modifier = Modifier.weight(1f), onClick = {
                if (hereLat == null || hereLng == null) {
                    viewModel.report("Start walking or save a fix before copying a location.")
                } else if (copyLocationLink(context, hereLat, hereLng) == null) {
                    viewModel.report("That location could not be copied.")
                } else {
                    viewModel.report("Location copied. Paste it in a message. It opens in Google Maps.")
                }
            }) { Text("Copy where I am") }
        }
        TextButton(onClick = { moreOpen = true }) { Text("More of this day") }
    }

    if (moreOpen) {
        ModalBottomSheet(onDismissRequest = { moreOpen = false }) {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("More of this day", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (state != TrackingState.STOPPED) {
                    OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = viewModel::stopTracking) { Text("Stop walking") }
                }
                OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                    if (!locationOk) requestLocation() else viewModel.saveFix()
                }) { Text("Save fix") }
                if (night) {
                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = viewModel::toggleTorch,
                        enabled = torch.available,
                    ) { Text(if (torch.on) "Light is on" else "Turn the light on") }
                }
                FilledTonalButton(modifier = Modifier.fillMaxWidth(), onClick = { moreOpen = false; nav.navigate("map") }) { Text("Replay the day") }
                visits.take(6).forEach { visit ->
                    Text("${visit.title ?: "Stay"} · ${formatClock(visit.start)} · ${formatDuration(visit.durationMs)}")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { moreOpen = false; nav.navigate("photos") }) { Text("Photos") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { moreOpen = false; nav.navigate("timeline") }) { Text("Timeline") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { moreOpen = false; nav.navigate("journal") }) { Text("Notes") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { moreOpen = false; nav.navigate("search") }) { Text("Search") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { moreOpen = false; nav.navigate("insights") }) { Text("Insights") }
                    FilledTonalButton(modifier = Modifier.weight(1f), onClick = { moreOpen = false; nav.navigate("settings") }) { Text("Settings") }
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
                if (copyLocationLink(context, lat, lng) == null) viewModel.report("That location could not be copied.")
                else viewModel.report("Location copied. Paste it in a message. It opens in Google Maps.")
            },
        )
    }
}

@Composable
private fun DayChip(label: String) {
    Text(
        label,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelLarge,
    )
}

private fun isNight(hour: Int, start: Int, end: Int): Boolean =
    if (start > end) hour >= start || hour < end else hour in start until end

private fun shiftDay(day: String, delta: Int): String {
    val date = java.time.LocalDate.parse(day)
    return date.plusDays(delta.toLong()).toString()
}
