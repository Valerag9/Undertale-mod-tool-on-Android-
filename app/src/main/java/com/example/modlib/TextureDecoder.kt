package com.example.modlib

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache

/**
 * Decodes embedded TXTR PNG texture pages and extracts TPAG sprite sub-rectangles
 * with memory-bounded LRU caching for smooth Jetpack Compose scrolling.
 */
object TextureDecoder {

    private val pageCache = LruCache<String, Bitmap>(12)
    private val itemCache = LruCache<String, Bitmap>(128)

    fun clear() {
        pageCache.evictAll()
        itemCache.evictAll()
    }

    fun decodeTexturePage(page: TexturePage): Bitmap? {
        if (page.format != "PNG" || page.imageBytes.isEmpty()) return null
        val key = "${page.index}_${page.blobSize}_${page.imageBytes.contentHashCode()}"
        pageCache.get(key)?.let { return it }
        return try {
            val bmp = BitmapFactory.decodeByteArray(page.imageBytes, 0, page.imageBytes.size)
            if (bmp != null) pageCache.put(key, bmp)
            bmp
        } catch (_: Exception) {
            null
        }
    }

    fun decodeTextureItem(item: TexturePageItem, data: UndertaleData): Bitmap? {
        val page = data.textures.getOrNull(item.texturePageId) ?: return null
        val key = "${item.index}_${page.blobSize}_${page.imageBytes.contentHashCode()}"
        itemCache.get(key)?.let { return it }
        val atlas = decodeTexturePage(page) ?: return null
        return try {
            val sx = item.sourceX.coerceIn(0, (atlas.width - 1).coerceAtLeast(0))
            val sy = item.sourceY.coerceIn(0, (atlas.height - 1).coerceAtLeast(0))
            val sw = item.sourceWidth.coerceIn(1, (atlas.width - sx).coerceAtLeast(1))
            val sh = item.sourceHeight.coerceIn(1, (atlas.height - sy).coerceAtLeast(1))
            val cropped = Bitmap.createBitmap(atlas, sx, sy, sw, sh)
            itemCache.put(key, cropped)
            cropped
        } catch (_: Exception) {
            null
        }
    }
}
