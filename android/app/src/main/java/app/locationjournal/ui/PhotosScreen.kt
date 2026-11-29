package app.locationjournal.ui

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import app.locationjournal.data.PhotoEntity
import app.locationjournal.domain.formatClock
import app.locationjournal.domain.formatDate
import java.util.Locale

@Composable
fun PhotosScreen(viewModel: JournalViewModel, nav: NavController) {
    val photos by viewModel.photos.collectAsState()
    val visits by viewModel.recentVisits.collectAsState()
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var attachExpanded by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PhotoEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<PhotoEntity?>(null) }
    var openPhoto by remember { mutableStateOf<PhotoEntity?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current

    val pickMedia = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(6)) { uris: List<Uri> ->
        viewModel.importPhotos(uris)
    }
    val getContents = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris: List<Uri> ->
        viewModel.importPhotos(uris)
    }

    fun launchPicker() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } else {
            getContents.launch("image/*")
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Photos", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "A photo stays on this device, with its description, and also appears in Reels. Tap a photo for the full picture.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { launchPicker() }, modifier = Modifier.weight(1f)) { Text("Import photos") }
            Button(
                modifier = Modifier.weight(1f),
                enabled = selected.isNotEmpty(),
                onClick = { attachExpanded = true },
            ) { Text("Attach (${selected.size})") }
        }

        DropdownMenu(expanded = attachExpanded, onDismissRequest = { attachExpanded = false }) {
            val recent = visits.sortedByDescending { it.start }.take(12)
            if (recent.isEmpty()) {
                DropdownMenuItem(text = { Text("No visits available yet") }, onClick = { attachExpanded = false }, enabled = false)
            }
            recent.forEach { visit ->
                DropdownMenuItem(
                    text = { Text("${visit.title ?: "Visit"} · ${formatDate(visit.start)} ${formatClock(visit.start)}") },
                    onClick = {
                        viewModel.attachPhotos(selected.toList(), visit.id, visit.placeId)
                        selected = emptySet()
                        attachExpanded = false
                    },
                )
            }
        }

        SectionTitle("Saved photos (${photos.size})")
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (photos.isEmpty()) {
                item { EmptyState("No photos yet", "Use Import photos to add pictures from this device. EXIF time and location are read when available.") }
            }
            items(photos.sortedByDescending { it.t ?: 0L }, key = { it.id }) { photo ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = photo.id in selected,
                                onCheckedChange = { checked ->
                                    selected = if (checked) selected + photo.id else selected - photo.id
                                },
                            )
                            Text(
                                photo.name,
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        photo.appPath?.let { path ->
                            var preview by remember(path) { mutableStateOf<android.graphics.Bitmap?>(null) }
                            LaunchedEffect(path) {
                                preview = withContext(Dispatchers.IO) {
                                    runCatching { decodeScaled(path, 640) }.getOrNull()
                                }
                            }
                            val image = preview
                            if (image != null) {
                                Image(
                                    bitmap = image.asImageBitmap(),
                                    contentDescription = photo.name,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(160.dp)
                                        .clickable { openPhoto = photo },
                                    contentScale = ContentScale.Crop,
                                )
                            }
                        } ?: Text(
                            "No local preview is stored for this photo.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "Taken: ${photo.t?.let { "${formatDate(it)} · ${formatClock(it)}" } ?: "unknown"}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            photo.caption?.takeIf { it.isNotBlank() } ?: "No description yet",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "${if (photo.favorite) "Favorite" else "Not favorite"} · label ${photo.label?.takeIf { it.isNotBlank() } ?: "none"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(modifier = Modifier.weight(1f), onClick = { openPhoto = photo }) { Text("Details") }
                            OutlinedButton(modifier = Modifier.weight(1f), onClick = { editing = photo }) { Text("Edit") }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                enabled = photo.lat != null && photo.lng != null,
                                onClick = {
                                    if (viewModel.focusOnPhoto(photo)) nav.navigate("walk") { launchSingleTop = true }
                                },
                            ) { Text("Map") }
                            OutlinedButton(modifier = Modifier.weight(1f), onClick = { pendingDelete = photo }) { Text("Delete") }
                        }
                        if (photo.lat != null && photo.lng != null) {
                            Text(
                                "Location: ${String.format(Locale.US, "%.5f, %.5f", photo.lat, photo.lng)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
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
    editing?.let { photo ->
        PhotoEditor(
            photo = photo,
            onDismiss = { editing = null },
            onSave = { caption, label, favorite ->
                viewModel.updatePhoto(photo.id, caption, label, favorite)
                editing = null
            },
        )
    }
    pendingDelete?.let { photo ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete this copy?") },
            text = { Text("The copy in Location journal is removed. The picture in your gallery stays.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePhoto(photo.id)
                    selected = selected - photo.id
                    pendingDelete = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PhotoEditor(photo: PhotoEntity, onDismiss: () -> Unit, onSave: (String, String, Boolean) -> Unit) {
    var caption by remember(photo.id) { mutableStateOf(photo.caption.orEmpty()) }
    var label by remember(photo.id) { mutableStateOf(photo.label.orEmpty()) }
    var favorite by remember(photo.id) { mutableStateOf(photo.favorite) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit photo") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(caption, { caption = it }, label = { Text("Caption") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(label, { label = it }, label = { Text("Label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Favorite", modifier = Modifier.weight(1f))
                    Switch(checked = favorite, onCheckedChange = { favorite = it })
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(caption, label, favorite) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
