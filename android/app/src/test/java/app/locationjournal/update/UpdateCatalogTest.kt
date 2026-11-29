package app.locationjournal.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class UpdateCatalogTest {
    @Test
    fun parseAcceptsAGithubReleaseAndRejectsOtherHosts() {
        val parsed = UpdateCatalog.parse(
            """
            {"versionCode":12,"versionName":"2.2.0","apkUrl":"https://github.com/aiwithsudip/location-journal/releases/download/v2.2.0/location-journal.apk","notes":"Newer"}
            """.trimIndent(),
        )
        assertEquals(12, parsed!!.versionCode)
        assertEquals("2.2.0", parsed.versionName)
        assertTrue(UpdateCatalog.isNewer(12, 11))
        assertFalse(UpdateCatalog.isNewer(11, 11))
        assertNull(
            UpdateCatalog.parse(
                """{"versionCode":12,"versionName":"2.2.0","apkUrl":"http://example.com/app.apk","notes":""}""",
            ),
        )
    }
}