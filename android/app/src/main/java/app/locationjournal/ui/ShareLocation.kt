package app.locationjournal.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import app.locationjournal.domain.googleMapsLink

/** Copies a Google Maps link. Nothing is sent until the user pastes it somewhere else. */
fun copyLocationLink(context: Context, lat: Double, lng: Double): String? {
    val link = googleMapsLink(lat, lng) ?: return null
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Location journal", link))
    return link
}
