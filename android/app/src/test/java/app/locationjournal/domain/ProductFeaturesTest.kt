package app.locationjournal.domain

import app.locationjournal.data.NominatimNames
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class ProductFeaturesTest {
    @Test
    fun googleMapsLinkUsesThePoint() {
        assertEquals(
            "https://www.google.com/maps/search/?api=1&query=27.663000,84.425000",
            googleMapsLink(27.663, 84.425),
        )
        assertNull(googleMapsLink(Double.NaN, 1.0))
        assertNull(googleMapsLink(91.0, 0.0))
    }

    @Test
    fun nominatimPrefersAPlaceName() {
        val body = """{"name":"Tea house","display_name":"Tea house, Town","address":{"suburb":"Old lane"}}"""
        assertEquals("Tea house", NominatimNames.parse(body))
        val suburb = """{"display_name":"Somewhere","address":{"suburb":"Old lane"}}"""
        assertEquals("Old lane", NominatimNames.parse(suburb))
        assertNull(NominatimNames.parse("not json"))
    }

    @Test
    fun aQuietDaySpeaksInOneSentence() {
        val quiet = spokenDay(true, "Sunday", 20, 0.0, "0 m", null, null, 0, false)
        assertEquals("Sunday evening", quiet.kicker)
        assertEquals("Today is still quiet.", quiet.lead)
        val walked = spokenDay(true, "Sunday", 20, 1800.0, "1.80 km", "Tea house", "46 min", 3, false)
        assertEquals("You walked 1.80 km and stayed at Tea house.", walked.lead)
        assertEquals("46 min there. 3 photos are ready as reels.", walked.detail)
    }

    @Test
    fun yourMediaLeadsTheReelsAndMissingFilesDropOut() {
        val photo = ShowReel("photo:1", "Gate", "Your photo", "Morning light", "Still photo", imagePath = "a.jpg", time = 20, userOwned = true)
        val older = ShowReel("photo:2", "Lane", "Your photo", "Earlier", "Still photo", imagePath = "b.jpg", time = 10, userOwned = true)
        val missing = ShowReel("photo:3", "Gone", "Your photo", "", "Still photo", imagePath = "c.jpg", time = 30, userOwned = true)
        val video = ShowReel("video:1", "Walk", "Your video", "Added from this phone.", "Your video", videoPath = "walk.mp4", time = 25, userOwned = true)
        val bundled = ShowReel("reel-01", "Home lane", "Home lane", "Wet street", "Quiet lane", videoPath = "reel-01.mp4")
        val shown = assembleReels(
            photos = listOf(photo, older, missing),
            videos = listOf(video),
            bundled = listOf(bundled),
            exists = { it != "c.jpg" },
        )
        assertEquals(listOf("video:1", "photo:1", "photo:2", "reel-01"), shown.map { it.id })
        assertTrue(shown.first().userOwned)
    }
}
