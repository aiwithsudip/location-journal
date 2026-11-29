package app.locationjournal.domain

import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

data class SpokenDay(
    val kicker: String,
    val lead: String,
    val detail: String,
)

fun weekdayName(day: String): String =
    LocalDate.parse(day).dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US)

fun spokenDay(
    viewingToday: Boolean,
    weekday: String,
    hour: Int,
    distanceMeters: Double,
    distanceLabel: String,
    stayName: String?,
    stayDuration: String?,
    photoCount: Int,
    trackingOn: Boolean,
): SpokenDay {
    val part = when {
        hour < 5 || hour >= 21 -> "night"
        hour < 12 -> "morning"
        hour < 17 -> "afternoon"
        else -> "evening"
    }
    val kicker = if (viewingToday) "$weekday $part" else weekday
    val place = stayName?.trim()?.takeIf { it.isNotEmpty() }
    val moved = distanceMeters >= 20.0
    val lead = when {
        place != null && moved -> "You walked $distanceLabel and stayed at $place."
        place != null -> "You stayed at $place."
        moved -> "You walked $distanceLabel."
        viewingToday -> "Today is still quiet."
        else -> "This day is still quiet."
    }
    val stayLine = if (place != null && !stayDuration.isNullOrBlank()) "$stayDuration there." else null
    val photoLine = when (photoCount) {
        0 -> null
        1 -> "One photo is ready as a reel."
        else -> "$photoCount photos are ready as reels."
    }
    val trackingLine = if (trackingOn && viewingToday) "The walk is still going." else null
    val quietLine = if (!moved && place == null) "Start walking and this day will write itself." else null
    val detail = listOfNotNull(stayLine, photoLine, trackingLine, quietLine).joinToString(" ")
    return SpokenDay(kicker, lead, detail)
}
