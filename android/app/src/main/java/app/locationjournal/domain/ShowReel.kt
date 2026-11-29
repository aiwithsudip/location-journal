package app.locationjournal.domain

data class ShowReel(
    val id: String,
    val title: String,
    val place: String,
    val caption: String,
    val sound: String,
    val imagePath: String? = null,
    val videoPath: String? = null,
    val time: Long = 0L,
    val likes: Int = 0,
    val saves: Int = 0,
    val shares: Int = 0,
    val reshares: Int = 0,
    val views: Int = 0,
    val comments: List<SeedComment> = emptyList(),
    val userOwned: Boolean = false,
)

/**
 * Your photos and videos come first, newest first. The bundled clips stay after them.
 * A reel is included only when its picture or video file is on the device.
 */
fun assembleReels(
    photos: List<ShowReel>,
    videos: List<ShowReel>,
    bundled: List<ShowReel>,
    exists: (String) -> Boolean = { path -> java.io.File(path).exists() },
): List<ShowReel> {
    fun ready(reel: ShowReel): Boolean {
        val path = reel.imagePath ?: reel.videoPath
        return !path.isNullOrBlank() && exists(path)
    }
    val yours = (photos + videos).filter(::ready).sortedByDescending { it.time }
    return yours + bundled.filter(::ready)
}
