package app.locationjournal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val STAY_CATEGORIES = listOf("Home", "Work", "School", "Other")

@Composable
fun StayPromptDialog(prompt: StayPrompt, viewModel: JournalViewModel) {
    var name by remember(prompt.visitId) { mutableStateOf("") }
    var category by remember(prompt.visitId) { mutableStateOf("Other") }
    val capture = rememberCameraCapture(
        onPhoto = { uri -> viewModel.importPhotos(listOf(uri), stampHere = true) },
        onDenied = { viewModel.report("Camera permission is needed to take a photo.") },
    )
    AlertDialog(
        onDismissRequest = viewModel::dismissStayPrompt,
        title = { Text("Name this stay") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("This stay just ended. The name is saved on this device.")
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    STAY_CATEGORIES.forEach { item ->
                        FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item) })
                    }
                }
                if (prompt.offerPhoto) {
                    Text("Auto photo is on. Take one if you want. The camera does not fire by itself.")
                    Button(onClick = capture, modifier = Modifier.fillMaxWidth()) { Text("Take a photo") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { viewModel.saveStayPrompt(name, category) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = viewModel::dismissStayPrompt) { Text("Skip") }
        },
    )
}
