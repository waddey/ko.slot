package fyi.slot.konkr.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.util.LruCache
import fyi.slot.konkr.CartLabelPaths
import java.io.File
import java.lang.ref.WeakReference
import java.util.Collections
import java.util.concurrent.Executors

/**
 * Ultra-lightweight async thumbnail cache reading ROM covers (Labels/<hash>.png)
 * and real Android launcher app icons, plus 2-tone ambient stage colors (8 bytes
 * per entry). Hard-capped at 12 MB RAM so scrolling stays snappy on 3 GB handhelds.
 */
internal class ConsoleArtCache(context: Context) {
    internal data class ArtEntry(
        val bitmap: Bitmap,
        val primaryColor: Int,
        val secondaryColor: Int,
    )

    private val appContext: Context = context.applicationContext
    private val filesDir: File = context.filesDir
    private val maxBytes = 12 * 1024 * 1024
    private val cache = object : LruCache<String, ArtEntry>(maxBytes) {
        override fun sizeOf(key: String, value: ArtEntry): Int = value.bitmap.allocationByteCount
    }
    private val missing = Collections.synchronizedSet(HashSet<String>())
    private val inFlight = HashMap<String, MutableList<WeakReference<CoverStageView>>>()
    private val main = Handler(Looper.getMainLooper())
    private val executor = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "ko-slot-art").apply {
            priority = Thread.MIN_PRIORITY
            isDaemon = true
        }
    }

    fun bind(stage: CoverStageView, uri: String, platform: String, fallbackColor: Int) {
        stage.tag = uri
        val isApp = uri.startsWith("android://")
        val cached = cache.get(uri)
        if (cached != null && !cached.bitmap.isRecycled) {
            stage.setArtwork(cached.bitmap, cached.primaryColor, cached.secondaryColor, isApp)
            return
        }
        // Instant tinted SVG fallback on ambient stage with zero allocation
        stage.setFallback(ConsoleTheme.platformIcon(platform), fallbackColor)
        if (uri in missing) return

        val shouldStart = synchronized(inFlight) {
            val waiters = inFlight[uri]
            if (waiters != null) {
                waiters.add(WeakReference(stage))
                false
            } else {
                inFlight[uri] = mutableListOf(WeakReference(stage))
                true
            }
        }
        if (!shouldStart) return

        try {
            executor.execute {
                var waiters: List<WeakReference<CoverStageView>> = emptyList()
                try {
                    val stillWanted = synchronized(inFlight) {
                        inFlight[uri]?.any { it.get()?.tag == uri } == true
                    }
                    if (!stillWanted) return@execute
                    val bitmap = if (isApp) {
                        loadAppIcon(uri.removePrefix("android://"), 160)
                    } else {
                        val file = try {
                            CartLabelPaths.file(filesDir, uri)
                        } catch (_: Exception) {
                            null
                        }
                        if (file == null || !file.isFile || file.length() <= 0L) null
                        else decodeScaled(file, 280)
                    }
                    if (bitmap == null) {
                        missing.add(uri)
                        return@execute
                    }
                    val (c1, c2) = extractAmbientColors(bitmap)
                    val entry = ArtEntry(bitmap, c1, c2)
                    cache.put(uri, entry)
                    waiters = synchronized(inFlight) { inFlight.remove(uri).orEmpty() }
                    main.post {
                        for (ref in waiters) {
                            val target = ref.get()
                            if (target != null && target.tag == uri && !entry.bitmap.isRecycled) {
                                target.setArtwork(entry.bitmap, entry.primaryColor, entry.secondaryColor, isApp)
                            }
                        }
                    }
                } finally {
                    synchronized(inFlight) { inFlight.remove(uri) }
                }
            }
        } catch (_: Exception) {
            synchronized(inFlight) { inFlight.remove(uri) }
        }
    }

    /** Sample an 8×8 grid from the cover to compute harmonious top-left / bottom-right stage colors. */
    private fun extractAmbientColors(bitmap: Bitmap): Pair<Int, Int> {
        val w = bitmap.width
        val h = bitmap.height
        val fallback = 0xFF2B3548.toInt()
        if (w <= 0 || h <= 0) return fallback to fallback
        var r1 = 0L; var g1 = 0L; var b1 = 0L; var w1 = 0L
        var r2 = 0L; var g2 = 0L; var b2 = 0L; var w2 = 0L
        for (gy in 0 until 8) {
            val y = ((gy + 0.5f) * h / 8f).toInt().coerceIn(0, h - 1)
            for (gx in 0 until 8) {
                val x = ((gx + 0.5f) * w / 8f).toInt().coerceIn(0, w - 1)
                val px = bitmap.getPixel(x, y)
                if (Color.alpha(px) < 128) continue
                val r = Color.red(px)
                val g = Color.green(px)
                val b = Color.blue(px)
                val luma = (r * 299 + g * 587 + b * 114) / 1000
                val maxC = maxOf(r, g, b)
                val minC = minOf(r, g, b)
                val chroma = maxC - minC
                // Ignore pure black/white borders so artwork hues drive the ambient stage.
                val weight = when {
                    luma < 22 || luma > 240 -> 1L
                    chroma > 45 -> 6L
                    else -> 3L
                }
                if (gx + gy <= 7) {
                    r1 += r * weight; g1 += g * weight; b1 += b * weight; w1 += weight
                } else {
                    r2 += r * weight; g2 += g * weight; b2 += b * weight; w2 += weight
                }
            }
        }
        val primary = if (w1 > 0L) Color.rgb((r1 / w1).toInt(), (g1 / w1).toInt(), (b1 / w1).toInt()) else fallback
        val secondary = if (w2 > 0L) Color.rgb((r2 / w2).toInt(), (g2 / w2).toInt(), (b2 / w2).toInt()) else primary
        return primary to secondary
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
        synchronized(inFlight) { inFlight.clear() }
    }

    fun shutdown() {
        main.removeCallbacksAndMessages(null)
        synchronized(inFlight) { inFlight.clear() }
        executor.shutdownNow()
        cache.evictAll()
    }
}
