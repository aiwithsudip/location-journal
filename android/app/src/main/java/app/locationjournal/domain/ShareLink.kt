package app.locationjournal.domain

import java.util.Locale

/** A link the other person can paste into a message. It opens that point in Google Maps. */
fun googleMapsLink(lat: Double, lng: Double): String? {
    if (!lat.isFinite() || !lng.isFinite()) return null
    if (lat !in -90.0..90.0 || lng !in -180.0..180.0) return null
    val query = String.format(Locale.US, "%.6f,%.6f", lat, lng)
    return "https://www.google.com/maps/search/?api=1&query=$query"
}
