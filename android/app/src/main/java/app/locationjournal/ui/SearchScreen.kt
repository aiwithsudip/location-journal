package app.locationjournal.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import app.locationjournal.domain.formatClock
import app.locationjournal.domain.formatDate

@Composable
fun SearchScreen(viewModel: JournalViewModel, nav: NavController) {
    var query by remember { mutableStateOf("") }
    val places by viewModel.places.collectAsState()
    val visits by viewModel.allVisits.collectAsState()
    val photos by viewModel.photos.collectAsState()
    val entries by viewModel.entries.collectAsState()
    val needle = query.trim()
    val placeHits = if (needle.isBlank()) emptyList() else places.filter {
        listOfNotNull(it.name, it.category).joinToString(" ").contains(needle, ignoreCase = true)
    }.take(20)
    val visitHits = if (needle.isBlank()) emptyList() else visits.filter {
        listOfNotNull(it.title, it.note, it.category).joinToString(" ").contains(needle, ignoreCase = true)
    }.take(20)
    val photoHits = if (needle.isBlank()) emptyList() else photos.filter {
        listOfNotNull(it.caption, it.label, it.name).joinToString(" ").contains(needle, ignoreCase = true)
    }.take(20)
    val entryHits = if (needle.isBlank()) emptyList() else entries.filter {
        listOfNotNull(it.title, it.body, it.category).joinToString(" ").contains(needle, ignoreCase = true)
    }.take(20)

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Search", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Places, notes, photos") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (needle.isBlank()) {
                item { Text("Search the whole journal. Timeline search still covers the open day.", style = MaterialTheme.typography.bodyMedium) }
            }
            if (placeHits.isNotEmpty()) item { SectionTitle("Places") }
            items(placeHits, key = { "place-${it.id}" }) { place ->
                ResultCard("${place.name ?: "Unnamed"} · ${place.category}", "${place.visitCount} visits") {
                    nav.navigate("place/${place.id}")
                }
            }
            if (visitHits.isNotEmpty()) item { SectionTitle("Stays") }
            items(visitHits, key = { "visit-${it.id}" }) { visit ->
                ResultCard(
                    visit.title ?: "Stay",
                    "${visit.day} · ${formatClock(visit.start)}${visit.note?.let { note -> " · $note" } ?: ""}",
                ) {
                    viewModel.selectDay(visit.day)
                    nav.navigate("timeline")
                }
            }
            if (photoHits.isNotEmpty()) item { SectionTitle("Photos") }
            items(photoHits, key = { "photo-${it.id}" }) { photo ->
                ResultCard(photo.caption?.takeIf { it.isNotBlank() } ?: photo.name, photo.label ?: "Photo") {
                    if (viewModel.focusOnPhoto(photo)) nav.navigate("home") { launchSingleTop = true }
                    else nav.navigate("photos")
                }
            }
            if (entryHits.isNotEmpty()) item { SectionTitle("Notes") }
            items(entryHits, key = { "entry-${it.id}" }) { entry ->
                ResultCard(entry.title, "${formatDate(entry.time)} · ${entry.body}") {
                    nav.navigate("journal")
                }
            }
            if (needle.isNotBlank() && placeHits.isEmpty() && visitHits.isEmpty() && photoHits.isEmpty() && entryHits.isEmpty()) {
                item { EmptyState("Nothing matched", "Try a place name, a photo caption, or words from a note.") }
            }
        }
    }
}

@Composable
private fun ResultCard(title: String, body: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
