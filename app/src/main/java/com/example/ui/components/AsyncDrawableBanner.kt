package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.example.ui.theme.CardSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

private object BannerBitmapCache {
    private val cache = ConcurrentHashMap<Long, ImageBitmap>()

    fun key(resId: Int, sampleSize: Int): Long = (resId.toLong() shl 32) or (sampleSize.toLong() and 0xffffffffL)

    fun get(resId: Int, sampleSize: Int): ImageBitmap? = cache[key(resId, sampleSize)]

    fun put(resId: Int, sampleSize: Int, bitmap: ImageBitmap) {
        cache[key(resId, sampleSize)] = bitmap
    }
}

/**
 * Decodes large bundled drawable banners off the main thread with subsampling so
 * initial Activity frames commit immediately without stalling SurfaceSyncGroup.
 */
@Composable
fun AsyncDrawableBanner(
    @DrawableRes resId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    sampleSize: Int = 2
) {
    val context = LocalContext.current
    var bitmap by remember(resId, sampleSize) {
        mutableStateOf(BannerBitmapCache.get(resId, sampleSize))
    }

    LaunchedEffect(resId, sampleSize) {
        if (bitmap == null) {
            val decoded = withContext(Dispatchers.IO) {
                try {
                    val opts = BitmapFactory.Options().apply {
                        inSampleSize = sampleSize.coerceAtLeast(1)
                    }
                    BitmapFactory.decodeResource(context.resources, resId, opts)?.asImageBitmap()
                } catch (_: Throwable) {
                    null
                }
            }
            if (decoded != null) {
                BannerBitmapCache.put(resId, sampleSize, decoded)
                bitmap = decoded
            }
        }
    }

    val current = bitmap
    if (current != null) {
        Image(
            bitmap = current,
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Box(modifier = modifier.background(CardSurface))
    }
}
