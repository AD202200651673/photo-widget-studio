package com.photowidget.studio.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.LruCache
import java.io.File
import java.util.UUID
import kotlin.math.max

/**
 * Copies picked photos into private app storage (downscaled, orientation applied).
 * No storage permission is needed and widgets keep working if the original is deleted.
 */
class PhotoStore(private val context: Context) {
    private val dir = File(context.filesDir, "photos").apply { mkdirs() }

    private val cache = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 8 / 1024).toInt()) {
        override fun sizeOf(key: String, value: Bitmap) = value.allocationByteCount / 1024
    }

    /** Call off the main thread. Returns the stored file name, or null if unreadable. */
    fun import(uri: Uri): String? = try {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val bmp = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val longest = max(info.size.width, info.size.height)
            if (longest > MAX_SIDE) {
                val f = MAX_SIDE.toFloat() / longest
                decoder.setTargetSize(
                    (info.size.width * f).toInt().coerceAtLeast(1),
                    (info.size.height * f).toInt().coerceAtLeast(1),
                )
            }
        }
        val png = bmp.hasAlpha()
        val name = UUID.randomUUID().toString() + if (png) ".png" else ".jpg"
        File(dir, name).outputStream().use {
            bmp.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 92, it)
        }
        name
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }

    /** Decodes no larger than needed (within a factor of two). */
    fun load(name: String, maxSide: Int): Bitmap? {
        val file = File(dir, name)
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide.coerceAtLeast(64)) sample *= 2
        val key = "$name@$sample"
        cache.get(key)?.let { return it }
        val bmp = BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
        if (bmp != null) cache.put(key, bmp)
        return bmp
    }

    /** Removes unreferenced photos older than a day (newer ones may belong to an open draft). */
    fun cleanUp(inUse: Set<String>) {
        val cutoff = System.currentTimeMillis() - 24 * 60 * 60 * 1000L
        dir.listFiles()?.forEach { if (it.name !in inUse && it.lastModified() < cutoff) it.delete() }
    }

    private companion object {
        const val MAX_SIDE = 1600
    }
}
