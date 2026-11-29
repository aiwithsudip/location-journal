package app.locationjournal.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class VideoReelImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: JournalRepository,
) {
    private val dir = File(context.filesDir, "user-reels").apply { mkdirs() }

    suspend fun import(uri: Uri, lat: Double?, lng: Double?): String = withContext(Dispatchers.IO) {
        val name = displayName(uri)
        val id = "video:${UUID.randomUUID()}"
        val ext = when (context.contentResolver.getType(uri)) {
            "video/webm" -> "webm"
            "video/quicktime" -> "mov"
            else -> "mp4"
        }
        val file = File(dir, "$id.$ext")
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                file.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
            } != null && file.length() > 0L
        }.getOrDefault(false)
        if (!copied) {
            file.delete()
            return@withContext "That video could not be copied onto this device."
        }
        repository.upsertUserReel(
            UserReelEntity(
                id = id,
                kind = "video",
                title = name,
                caption = "Added from this phone.",
                mediaPath = file.absolutePath,
                createdAt = System.currentTimeMillis(),
                lat = lat?.takeIf { it.isFinite() },
                lng = lng?.takeIf { it.isFinite() },
            ),
        )
        "Video added to Reels. The original stays in your gallery."
    }

    private fun displayName(uri: Uri): String {
        val cursor = context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        val fromCursor = cursor?.use { if (it.moveToFirst()) it.getString(0) else null }
        return fromCursor?.substringBeforeLast('.')?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringBeforeLast('.')
            ?: "Video"
    }
}
