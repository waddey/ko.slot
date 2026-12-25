package fyi.slot.konkr.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import android.widget.ImageView
import fyi.slot.konkr.CartLabelPaths
import java.io.File
import java.lang.ref.WeakReference
import java.util.Collections
import java.util.concurrent.Executors

/**
 * Ultra-lightweight async thumbnail cache reading ROM covers (Labels/<hash>.png)
 * and real Android launcher app icons. Hard-capped at 12 MB RAM so scrolling
 * stays snappy on 3 GB handhelds with zero GL allocations.
 */
internal class ConsoleArtCache(context: Context) {
    private val appContext: Context = context.applicationContext
    private val filesDir: File = context.filesDir
    private val maxBytes = 12 * 1024 * 1024
    private val cache = object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
    }
    private val missing = Collections.synchronizedSet(HashSet<String>())
    private val inFlight = Collections.synchronizedSet(HashSet<String>())
    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "ko-slot-art").apply {
            priority = Thread.MIN_PRIORITY
            isDaemon = true
        }
    }

    fun bind(imageView: ImageView, uri: String, platform: String, fallbackColor: Int) {
        imageView.tag = uri
        val isApp = uri.startsWith("android://")
        val cached = cache.get(uri)
        if (cached != null && !cached.isRecycled) {
            imageView.imageTintList = null
            imageView.scaleType = if (isApp) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
            imageView.setImageBitmap(cached)
            return
        }
        // Instant tinted SVG fallback with zero allocation
        imageView.scaleType = ImageView.ScaleType.CENTER_INSIDE
        imageView.setImageResource(ConsoleTheme.platformIcon(platform))
        imageView.imageTintList = android.content.res.ColorStateList.valueOf(fallbackColor)
        if (uri in missing || !inFlight.add(uri)) return

        val viewRef = WeakReference(imageView)
        try {
            executor.execute {
                try {
                    val before = viewRef.get()
                    if (before == null || before.tag != uri) return@execute
                    val bitmap = if (isApp) {
                        loadAppIcon(uri.removePrefix("android://"), 160)
                    } else {
                        val file = try {
                            CartLabelPaths.file(filesDir, uri)
                        } catch (_: Exception) {
                            null
                        }
                        if (file == null || !file.isFile || file.length() <= 0L) null
                        else decodeScaled(file, 240)
                    }
                    if (bitmap == null) {
                        missing.add(uri)
                        return@execute
                    }
                    cache.put(uri, bitmap)
                    main.post {
                        val target = viewRef.get()
                        if (target != null && target.tag == uri && !bitmap.isRecycled) {
                            target.imageTintList = null
                            target.scaleType = if (isApp) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
                            target.setImageBitmap(bitmap)
                        }
                    }
                } finally {
                    inFlight.remove(uri)
                }
            }
        } catch (_: Exception) {
            inFlight.remove(uri)
        }
    }

    private fun loadAppIcon(packageName: String, sizePx: Int): Bitmap? = try {
        val drawable = appContext.packageManager.getApplicationIcon(packageName)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        bmp
    } catch (_: OutOfMemoryError) {
        cache.evictAll()
        null
    } catch (_: Exception) {
        null
    }

    private fun decodeScaled(file: File, maxDim: Int): Bitmap? = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeFile(file.absolutePath, opts)
    } catch (_: OutOfMemoryError) {
        cache.evictAll()
        null
    } catch (_: Exception) {
        null
    }

    fun invalidate(uri: String) {
        missing.remove(uri)
        cache.remove(uri)
    }

    fun trimToMemory(clearAll: Boolean) {
        if (clearAll) {
            cache.evictAll()
        } else {
            cache.trimToSize(maxBytes / 2)
        }
    }

    fun clear() {
        cache.evictAll()
        missing.clear()
        inFlight.clear()
    }

    fun shutdown() {
        main.removeCallbacksAndMessages(null)
        inFlight.clear()
        executor.shutdownNow()
        cache.evictAll()
    }
}
