package tw.fitcar.launcher.data

import android.content.ComponentName
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

/** 16 MiB (at 4 bytes/pixel) bounded cache. Package updates explicitly invalidate it. */
internal object AppIconCache {
    private val cache = object : LruCache<ComponentName, ImageBitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: ComponentName, value: ImageBitmap): Int = value.width * value.height * 4
    }
    fun get(key: ComponentName) = cache.get(key)
    fun invalidate(packageName: String?) {
        if (packageName == null) cache.evictAll()
        else cache.snapshot().keys.filter { it.packageName == packageName }.forEach { cache.remove(it) }
    }
    fun rounded(component: ComponentName?, drawable: Drawable): ImageBitmap? {
        component?.let { get(it)?.let { b -> return b } }
        return runCatching {
            val source = synchronized(drawable) { drawable.toBitmap(192, 192, Bitmap.Config.ARGB_8888) }
            val rounded = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(rounded)
            val rect = RectF(0f, 0f, 192f, 192f)
            val path = Path().apply { addRoundRect(rect, 28f, 28f, Path.Direction.CW) }
            canvas.clipPath(path)
            canvas.drawBitmap(source, null, rect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            rounded.asImageBitmap().also { if (component != null) cache.put(component, it) }
        }.getOrNull()
    }
}
