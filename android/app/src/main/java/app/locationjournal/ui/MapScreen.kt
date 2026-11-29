package app.locationjournal.ui

import android.content.Context
import android.net.ConnectivityManager
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.locationjournal.data.PhotoEntity
import app.locationjournal.data.PointEntity
import app.locationjournal.data.VisitEntity
import app.locationjournal.domain.formatClock
import app.locationjournal.domain.formatDistance
import app.locationjournal.tracking.LiveFix
import kotlinx.coroutines.delay
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint as OsmPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.Polyline
import java.io.File

private class MapCamera {
    var programmatic = false
    var dayKey: String? = null
    var userMoved = false
    var didFit = false
    var didFollowZoom = false
    var focusedKey: String? = null
    var tileMode: String? = null
}

@Composable
fun RouteMap(
    points: List<PointEntity>,
    visits: List<VisitEntity>,
    showRings: Boolean,
    ringMeters: Double,
    live: LiveFix?,
    follow: Boolean,
    focus: MapTarget?,
    replayIndex: Int,
    satellite: Boolean,
    fitKey: String,
    onUserMoved: () -> Unit,
    onVisit: (VisitEntity) -> Unit,
    photos: List<PhotoEntity> = emptyList(),
    onPhoto: (PhotoEntity) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val camera = remember { MapCamera() }
    val moved = rememberUpdatedState(onUserMoved)
    val visited = rememberUpdatedState(onVisit)
    val photoClick = rememberUpdatedState(onPhoto)
    var pinTick by remember { mutableIntStateOf(0) }
    var mapLaidOut by remember { mutableStateOf(false) }
    val pins = remember(context) { PhotoPinCache(context) { pinTick += 1 } }
    val mapRef = remember { arrayOfNulls<MapView>(1) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(pins) { onDispose { pins.close() } }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            val map = mapRef[0] ?: return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_RESUME -> runCatching { map.onResume() }
                Lifecycle.Event.ON_PAUSE -> runCatching { map.onPause() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    Box(modifier) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            buildMap(ctx).apply {
                mapRef[0] = this
                addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                    val ready = view.width >= 64 && view.height >= 64
                    if (ready != mapLaidOut) mapLaidOut = ready
                }
                onResume()
                addMapListener(object : MapListener {
                    override fun onScroll(event: ScrollEvent?): Boolean {
                        if (!camera.programmatic) moved.value()
                        return false
                    }

                    override fun onZoom(event: ZoomEvent?): Boolean = false
                })
            }
        },
        onRelease = { map ->
            mapRef[0] = null
            runCatching { map.onPause() }
            // osmdroid detaches from onDetachedFromWindow. A second onDetach recycles tiles mid-draw.
        },
        update = { map ->
            val mode = if (satellite) "sat" else "street"
            if (camera.tileMode != mode) {
                camera.tileMode = mode
                map.setTileSource(if (satellite) TileSourceFactory.USGS_SAT else streetTiles())
            }
            if (camera.dayKey != fitKey) {
                camera.dayKey = fitKey
                camera.userMoved = false
                camera.didFit = false
                camera.focusedKey = null
            }
            val track = points.filter { it.kind == "sample" }.ifEmpty { points }
            map.overlays.clear()
            val geo = track.map { OsmPoint(it.lat, it.lng) }
            if (geo.isNotEmpty()) {
                map.overlays.add(Polyline(map).apply {
                    setPoints(geo)
                    outlinePaint.color = android.graphics.Color.parseColor("#B5522A")
                    outlinePaint.strokeWidth = 7f
                })
                map.overlays.add(marker(map, geo.first(), "Start") {})
                map.overlays.add(marker(map, geo.last(), "End") {})
                if (replayIndex in geo.indices) {
                    map.overlays.add(marker(map, geo[replayIndex], "Replay · ${formatClock(track[replayIndex].t)}") {})
                }
            }
            visits.forEach { visit ->
                if (showRings) {
                    val center = OsmPoint(visit.lat, visit.lng)
                    map.overlays.add(Polygon(map).apply {
                        setPoints(Polygon.pointsAsCircle(center, ringMeters))
                        fillPaint.color = android.graphics.Color.argb(40, 181, 82, 42)
                        outlinePaint.color = android.graphics.Color.parseColor("#B5522A")
                        outlinePaint.strokeWidth = 2f
                    })
                }
                map.overlays.add(marker(map, OsmPoint(visit.lat, visit.lng), visit.title ?: "Visit") { visited.value(visit) })
            }
            live?.let {
                map.overlays.add(marker(map, OsmPoint(it.lat, it.lng), "You") {})
            }
            val refreshPins = pinTick
            if (refreshPins >= 0) {
                photos.forEach { photo ->
                    val lat = photo.lat ?: return@forEach
                    val lng = photo.lng ?: return@forEach
                    val path = photo.appPath ?: return@forEach
                    if (!File(path).exists()) return@forEach
                    map.overlays.add(photoPin(map, OsmPoint(lat, lng), pins.icon(path)) { photoClick.value(photo) })
                }
            }
            focus?.let {
                map.overlays.add(marker(map, OsmPoint(it.lat, it.lng), it.label) {})
            }
            when {
                follow && live != null -> {
                    camera.programmatic = true
                    if (!camera.didFollowZoom) {
                        map.controller.setZoom(17.0)
                        camera.didFollowZoom = true
                    }
                    map.controller.setCenter(OsmPoint(live.lat, live.lng))
                    camera.programmatic = false
                }
                replayIndex in geo.indices -> {
                    camera.didFollowZoom = false
                    camera.programmatic = true
                    map.controller.setZoom(17.0)
                    map.controller.setCenter(geo[replayIndex])
                    camera.programmatic = false
                    camera.userMoved = true
                }
                focus != null -> {
                    val key = "${focus.lat},${focus.lng},${focus.label}"
                    if (camera.focusedKey != key) {
                        camera.didFollowZoom = false
                        camera.programmatic = true
                        map.controller.setZoom(17.0)
                        map.controller.setCenter(OsmPoint(focus.lat, focus.lng))
                        camera.programmatic = false
                        camera.focusedKey = key
                        camera.userMoved = true
                    }
                }
                !camera.userMoved && !camera.didFit && geo.isNotEmpty() && mapLaidOut -> {
                    camera.didFollowZoom = false
                    camera.programmatic = true
                    val pad = minOf(48, map.width / 10, map.height / 10).coerceAtLeast(0)
                    runCatching {
                        map.zoomToBoundingBox(org.osmdroid.util.BoundingBox.fromGeoPointsSafe(geo), false, pad)
                    }
                    camera.programmatic = false
                    camera.didFit = true
                }
                else -> camera.didFollowZoom = false
            }
            map.invalidate()
        },
    )
        Text(
            "© OpenStreetMap",
            Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
                .padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
fun MapScreen(viewModel: JournalViewModel) {
    val context = LocalContext.current
    val points by viewModel.dayPoints.collectAsState()
    val visits by viewModel.dayVisits.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val day by viewModel.selectedDay.collectAsState()
    val summary by viewModel.summary.collectAsState()
    val live by viewModel.liveFix.collectAsState()
    val focus by viewModel.mapTarget.collectAsState()
    var satellite by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var speed by remember { mutableIntStateOf(1) }
    var replayIndex by remember { mutableIntStateOf(-1) }
    var selectedVisit by remember { mutableStateOf<VisitEntity?>(null) }
    val online = remember(context) {
        runCatching {
            val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            @Suppress("DEPRECATION") manager.activeNetworkInfo?.isConnected == true
        }.getOrDefault(false)
    }
    val photos by viewModel.photos.collectAsState()
    val dayPhotos = photos.filter { photo -> photo.t == null || app.locationjournal.domain.dayKey(photo.t) == day }
    var openPhoto by remember { mutableStateOf<PhotoEntity?>(null) }
    val track = points.filter { it.kind == "sample" }.ifEmpty { points }

    LaunchedEffect(playing, track.size, speed) {
        if (!playing || track.isEmpty()) return@LaunchedEffect
        while (replayIndex < track.lastIndex) {
            replayIndex += 1
            delay(350L / speed)
        }
        playing = false
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { viewModel.selectDay(shiftDay(day, -1)); replayIndex = -1; playing = false }) { Text("Prev") }
            Text(day, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { viewModel.selectDay(shiftDay(day, 1)); replayIndex = -1; playing = false }) { Text("Next") }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(satellite, onClick = { satellite = !satellite }, label = { Text(if (satellite) "Satellite" else "Street") })
            Button(onClick = { playing = !playing; if (replayIndex >= track.lastIndex) replayIndex = -1 }) {
                Text(if (playing) "Pause replay" else "Replay")
            }
            OutlinedButton(onClick = { speed = if (speed == 1) 2 else if (speed == 2) 4 else 1 }) { Text("${speed}x") }
            OutlinedButton(onClick = { replayIndex = -1; playing = false }) { Text("Reset") }
        }
        if (!online) {
            Text(
                "Offline: map tiles are unavailable. Saved routes and visits still work.",
                Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Text(
            "${formatDistance(summary.distanceMeters, settings.units)} · ${summary.sampleCount} points · ${visits.size} visits",
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
        RouteMap(
            points = points,
            visits = visits,
            showRings = settings.showStayRings,
            ringMeters = settings.stayRadiusMeters.toDouble(),
            live = if (day == app.locationjournal.domain.dayKey(System.currentTimeMillis())) live else null,
            follow = false,
            focus = focus,
            replayIndex = replayIndex,
            satellite = satellite,
            fitKey = day,
            onUserMoved = {},
            onVisit = { selectedVisit = it },
            photos = dayPhotos,
            onPhoto = { openPhoto = it },
            modifier = Modifier.fillMaxSize().weight(1f),
        )
    }

    openPhoto?.let { photo ->
        val context = LocalContext.current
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

    selectedVisit?.let { visit ->
        AlertDialog(
            onDismissRequest = { selectedVisit = null },
            title = { Text(visit.title ?: "Visit") },
            text = {
                Column {
                    Text("${formatClock(visit.start)} – ${formatClock(visit.end)}")
                    Text("${formatDurationText(visit.durationMs)} · ${visit.samples} points")
                    visit.note?.takeIf { it.isNotBlank() }?.let { Text(it) }
                }
            },
            confirmButton = { TextButton(onClick = { selectedVisit = null }) { Text("Close") } },
        )
    }
}

internal fun buildMap(context: Context): MapView {
    Configuration.getInstance().userAgentValue = "LocationJournal/2.3.0 ${context.packageName}"
    Configuration.getInstance().osmdroidBasePath = File(context.cacheDir, "osmdroid")
    Configuration.getInstance().osmdroidTileCache = File(File(context.cacheDir, "osmdroid"), "tiles")
    return MapView(context).apply {
        setTileSource(streetTiles())
        setMultiTouchControls(true)
        controller.setZoom(15.0)
        setBuiltInZoomControls(false)
        isHorizontalMapRepetitionEnabled = false
        isVerticalMapRepetitionEnabled = false
        tag = View.NO_ID
    }
}

private fun streetTiles() = XYTileSource(
    "OpenStreetMap",
    0,
    19,
    256,
    ".png",
    arrayOf("https://tile.openstreetmap.org/"),
    "© OpenStreetMap contributors",
)

private fun photoPin(map: MapView, point: OsmPoint, icon: android.graphics.drawable.Drawable, onClick: () -> Unit): Marker =
    Marker(map).apply {
        position = point
        this.icon = icon
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
        setOnMarkerClickListener { _, _ -> onClick(); true }
    }

private fun marker(map: MapView, point: OsmPoint, title: String, onClick: () -> Unit): Marker =
    Marker(map).apply {
        position = point
        this.title = title
        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        setOnMarkerClickListener { _, _ -> onClick(); true }
    }

private fun shiftDay(day: String, delta: Int): String = java.time.LocalDate.parse(day).plusDays(delta.toLong()).toString()
private fun formatDurationText(ms: Long): String = app.locationjournal.domain.formatDuration(ms)
