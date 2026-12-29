package com.adbcontroller.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.core.graphics.drawable.toBitmap
import com.adbcontroller.adb.AdbConnection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/** Resolve visible rows only. Never pull an entire APK to render a list icon. */
internal class PackageIcons(context: Context) {
    private val pm = context.packageManager
    private val icons = LruCache<String, Result>(96)
    private val requests = Semaphore(2)
    private data class Result(val bitmap: Bitmap?)

    suspend fun load(conn: AdbConnection, pkg: PackageInfo): Bitmap? = withContext(Dispatchers.IO) {
        requests.withPermit {
            icons.get(pkg.packageName)?.let { return@withPermit it.bitmap }
            val bitmap = try {
                pm.getApplicationIcon(pkg.packageName).toBitmap(112, 112)
            } catch (_: Exception) {
                try {
                    remoteIcon(conn, pkg.apkPath)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
            }
            icons.put(pkg.packageName, Result(bitmap))
            bitmap
        }
    }

    private suspend fun remoteIcon(conn: AdbConnection, path: String): Bitmap? {
        if (!path.startsWith('/') || !path.endsWith(".apk")) return null
        val apk = DeviceViewModel.shellQuote(path)
        // Older targets often ship a raster fallback alongside adaptive icons.
        val list = conn.shellCommand(
            "unzip -l $apk 2>/dev/null | grep -E 'res/(mipmap|drawable)[^/]*/(ic_launcher|icon|app_icon|launcher_icon)\\.(png|webp)$' | head -n 24",
            4000
        )
        val entry = list.lineSequence().map { it.trim().substringAfterLast(' ') }
            .filter { it.matches(Regex("res/[a-zA-Z0-9_-]+/[a-zA-Z0-9_]+[.](png|webp)")) }
            .maxByOrNull { it.length } ?: return null
        val bytes = conn.execBytes("unzip -p $apk ${DeviceViewModel.shellQuote(entry)} 2>/dev/null | head -c 524288", 4000)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth !in 1..1024 || bounds.outHeight !in 1..1024) return null
        val image = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        return Bitmap.createScaledBitmap(image, 112, 112, true)
    }
}
