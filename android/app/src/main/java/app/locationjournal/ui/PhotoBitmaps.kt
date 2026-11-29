package app.locationjournal.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import java.util.concurrent.Executors

internal fun decodeScaled(path: String, maxSide: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > maxSide * 2 || bounds.outHeight / sample > maxSide * 2) {
        sample *= 2
    }
    return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
}

internal fun circleThumb(source: Bitmap, size: Int = 128): Bitmap {
    val scaled = Bitmap.createScaledBitmap(source, size, size, true)
    val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    paint.shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    val radius = size / 2f
    canvas.drawCircle(radius, radius, radius - 3f, paint)
    paint.shader = null
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 6f
    paint.color = android.graphics.Color.WHITE
    canvas.drawCircle(radius, radius, radius - 3f, paint)
    if (scaled != source) scaled.recycle()
    return out
}

/**
 * Map pins start as a dot and switch to the photo as soon as the thumbnail is decoded.
 * New photos added while tracking show up on the next map update.
 */
internal class PhotoPinCache(
    private val context: Context,
    private val onReady: () -> Unit,
) {
    private val memory = android.util.LruCache<String, BitmapDrawable>(24)
    private val waiting = mutableSetOf<String>()
    private val failed = mutableSetOf<String>()
    private val executor = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private val placeholder: Drawable = BitmapDrawable(context.resources, circlePlaceholder())
    @Volatile private var closed = false

    fun icon(path: String): Drawable {
        memory.get(path)?.let { return copyOf(it) }
        if (!closed && path !in failed && waiting.add(path)) {
            executor.execute {
                val circled = try {
                    val raw = decodeScaled(path, 160)
                    raw?.let { circleThumb(it) }
                } catch (_: Throwable) {
                    null
                }
                main.post {
                    if (closed) return@post
                    waiting.remove(path)
                    if (circled == null) {
                        failed.add(path)
                    } else {
                        memory.put(path, BitmapDrawable(context.resources, circled))
                        onReady()
                    }
                }
            }
        }
        return copyOf(placeholder)
    }

    fun close() {
        closed = true
        waiting.clear()
        executor.shutdownNow()
        main.removeCallbacksAndMessages(null)
    }

    private fun copyOf(drawable: Drawable): Drawable =
        drawable.constantState?.newDrawable()?.mutate() ?: drawable

    private fun circlePlaceholder(): Bitmap {
        val size = 128
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = android.graphics.Color.parseColor("#B5522A")
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 3f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 6f
        paint.color = android.graphics.Color.WHITE
        canvas.drawCircle(size / 2f, size / 2f, size / 2f - 3f, paint)
        return bitmap
    }
}
