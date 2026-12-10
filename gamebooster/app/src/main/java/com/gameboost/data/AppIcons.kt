package com.gameboost.data

import android.content.Context
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/**
 * Lazily decodes and caches app icons. Only icons for visible rows are decoded,
 * so opening the app no longer spends CPU and RAM on every installed package.
 */
object AppIcons {

    private const val ICON_PX = 96

    private val cache = LruCache<String, ImageBitmap>(48)

    fun cached(packageName: String): ImageBitmap? = cache.get(packageName)

    fun load(context: Context, packageName: String): ImageBitmap? {
        cached(packageName)?.let { return it }
        return runCatching {
            context.packageManager.getApplicationIcon(packageName)
                .toBitmap(ICON_PX, ICON_PX)
                .asImageBitmap()
        }.getOrNull()?.also { cache.put(packageName, it) }
    }
}
