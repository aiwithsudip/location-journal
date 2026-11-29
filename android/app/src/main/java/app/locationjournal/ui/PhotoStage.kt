package app.locationjournal.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.locationjournal.data.PhotoEntity
import app.locationjournal.domain.formatClock
import app.locationjournal.domain.formatDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

@Composable
fun PhotoStage(
    photo: PhotoEntity,
    onDismiss: () -> Unit,
    onSaveDescription: (String) -> Unit,
    onCopyLocation: ((Double, Double) -> Unit)? = null,
) {
    var description by remember(photo.id, photo.caption) { mutableStateOf(photo.caption.orEmpty()) }
    var bitmap by remember(photo.appPath) { mutableStateOf<android.graphics.Bitmap?>(null) }
    val path = photo.appPath
    LaunchedEffect(path) {
        bitmap = if (path.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) { runCatching { decodeScaled(path, 1280) }.getOrNull() }
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.55f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Card(
                Modifier
                    .fillMaxWidth(0.94f)
                    .fillMaxHeight(0.8f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {},
                    ),
                shape = RoundedCornerShape(20.dp),
            ) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(photo.label?.takeIf { it.isNotBlank() } ?: photo.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        photo.t?.let { "${formatDate(it)} · ${formatClock(it)}" } ?: "Time unknown",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val image = bitmap
                    if (image != null) {
                        Image(
                            bitmap = image.asImageBitmap(),
                            contentDescription = description.ifBlank { photo.name },
                            modifier = Modifier.fillMaxWidth(),
                            contentScale = ContentScale.Fit,
                        )
                    } else {
                        Text("The photo copy is not on this device.", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (photo.lat != null && photo.lng != null) {
                        Text(
                            "Location ${String.format(Locale.US, "%.5f, %.5f", photo.lat, photo.lng)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            modifier = Modifier.weight(1f),
                            onClick = { onSaveDescription(description) },
                        ) { Text("Save") }
                        if (onCopyLocation != null && photo.lat != null && photo.lng != null) {
                            OutlinedButton(
                                modifier = Modifier.weight(1f),
                                onClick = { onCopyLocation(photo.lat, photo.lng) },
                            ) { Text("Copy location") }
                        }
                        OutlinedButton(modifier = Modifier.weight(1f), onClick = onDismiss) { Text("Close") }
                    }
                }
            }
        }
    }
}

@Composable
fun StillReelImage(path: String, modifier: Modifier = Modifier) {
    var bitmap by remember(path) { mutableStateOf<android.graphics.Bitmap?>(null) }
    LaunchedEffect(path) {
        bitmap = withContext(Dispatchers.IO) { runCatching { decodeScaled(path, 1280) }.getOrNull() }
    }
    val image = bitmap
    if (image != null) {
        Image(
            bitmap = image.asImageBitmap(),
            contentDescription = "Photo reel",
            modifier = modifier,
            contentScale = ContentScale.Crop,
        )
    }
}

@Composable
fun rememberCopyLocation(onCopied: () -> Unit, onMissing: () -> Unit): (Double, Double) -> Unit {
    val context = LocalContext.current
    return { lat, lng ->
        if (copyLocationLink(context, lat, lng) == null) onMissing() else onCopied()
    }
}
