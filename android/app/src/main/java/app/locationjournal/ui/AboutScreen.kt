package app.locationjournal.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController

@Composable
fun AboutScreen(nav: NavController) {
    InfoPage(nav, "About this app") {
        Text("Location journal 2.3.0", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("A private journal of where you go, what you stay for, and the photos you keep with those places.")
        Text("The map is OpenStreetMap, the same free map used in version 1.4.0. Tiles and suggested place names come from OpenStreetMap. There is no map account and no paid map key.")
        Text("Photos and videos you add become reels you can swipe through later. The sample reels that ship with the app stay on the device. Nothing is uploaded.")
        Text("Copy location puts a Google Maps link on the clipboard. Paste it into a message. The other person opens that point in Google Maps. The app does not send the link itself.")
        SectionTitle("Ideas for a later version")
        Text("A link that keeps moving while you are tracking. That needs a server, so this version copies the point you have right now.")
        Text("Map packs that work with no network. Weather for the day. A home-screen widget that shows today’s distance.")
        Text("This copy is installed from the project at github.com/aiwithsudip/location-journal. It is not a Play Store app.")
    }
}

@Composable
fun PrivacyScreen(nav: NavController) {
    InfoPage(nav, "Privacy and security") {
        Text("Privacy", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("The route, stays, notes, photo copies, and reels stay in this app’s private storage. There is no account, no analytics, and no upload of the journal.")
        Text("While you are online, the map asks OpenStreetMap for the tile pictures of the area on screen. OpenStreetMap sees that tile request. It does not receive your notes or photos.")
        Text("When a stay ends and you have not named it, the app may send that stay’s coordinates to OpenStreetMap’s public place-name service and save the suggested name on the device. A name you type yourself is never replaced. If you are offline, the stay stays unnamed.")
        Text("Opening the app checks GitHub for a newer version. That check does not include your journal. An update downloads only after you tap Download, and Android asks you to confirm the install.")
        Text("Copy location writes a Google Maps link only to your clipboard. It leaves the phone when you paste it into another app. The person who opens it can see that point in Google Maps.")
        Text("The camera is used when you take a photo, and for the flashlight between 8:00 PM and 6:00 AM. Location is used while you choose to track, including with the screen off, so the route can continue. A notification stays visible during tracking.")
        Text("A backup is a file you choose to save. Anyone who has that file can read the route and the photo copies in it. Delete journal in Settings removes the copy stored in the app.")
        Text("Security", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Other apps cannot read the journal’s private files. The screen lock on the phone is what protects the app when the phone is locked.")
        Text("This build is signed with the same debug key as versions 1.4.1 through 2.1.0 so those installs can update in place. A phone that still has 1.4.0 was signed with an older key. Android will not replace that install. Save a backup, uninstall 1.4.0, then install this version and restore the backup.")
        Text("There is no password inside the app because there is no account. Do not send a backup file to someone unless you want them to have the journal.")
    }
}

@Composable
private fun InfoPage(nav: NavController, title: String, body: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                body()
            }
        }
        OutlinedButton(onClick = { nav.popBackStack() }) { Text("Back") }
    }
}
