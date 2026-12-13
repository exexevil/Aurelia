package com.example.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.MainActivity
import com.example.model.AppIconCatalog
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max

class AppIconManager(context: Context) {

    private val appContext = context.applicationContext
    private val customIconFile = File(appContext.filesDir, "aurelia_custom_launcher_icon.png")

    /**
     * Switches the active Android launcher icon using the static <activity-alias>
     * entries declared in AndroidManifest.xml.
     * Enables the target alias BEFORE disabling others so the launcher never loses
     * the app entry mid-transition.
     */
    fun applyManifestIconAlias(iconKey: String): Boolean {
        val targetOption = AppIconCatalog.findByKey(iconKey)
        val pm = appContext.packageManager
        val pkg = appContext.packageName
        val targetComponent = ComponentName(pkg, "$pkg${targetOption.aliasClassName}")

        return try {
            pm.setComponentEnabledSetting(
                targetComponent,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            AppIconCatalog.allManifestOptions
                .filter { it.key != targetOption.key }
                .forEach { other ->
                    val comp = ComponentName(pkg, "$pkg${other.aliasClassName}")
                    pm.setComponentEnabledSetting(
                        comp,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun decodeSampledBitmapFromUri(uri: Uri, maxDimen: Int = 1024): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            appContext.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDimen * 2 ||
                bounds.outHeight / sampleSize > maxDimen * 2
            ) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            appContext.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Renders a 512x512 square cropped PNG from the user's selected gallery bitmap
     * using zoom and normalized pan offsets (-1f..1f).
     */
    fun cropAndSaveCustomIcon(
        source: Bitmap,
        zoom: Float,
        panXFraction: Float,
        panYFraction: Float,
    ): String? {
        return try {
            val outputSize = 512
            val output = Bitmap.createBitmap(outputSize, outputSize, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

            val safeZoom = zoom.coerceIn(1f, 3.5f)
            val baseScale = max(
                outputSize.toFloat() / source.width.coerceAtLeast(1),
                outputSize.toFloat() / source.height.coerceAtLeast(1)
            )
            val totalScale = baseScale * safeZoom

            val scaledW = source.width * totalScale
            val scaledH = source.height * totalScale
            val maxShiftX = ((scaledW - outputSize) / 2f).coerceAtLeast(0f)
            val maxShiftY = ((scaledH - outputSize) / 2f).coerceAtLeast(0f)

            val dx = (outputSize - scaledW) / 2f + panXFraction.coerceIn(-1f, 1f) * maxShiftX
            val dy = (outputSize - scaledH) / 2f + panYFraction.coerceIn(-1f, 1f) * maxShiftY

            val matrix = Matrix().apply {
                postScale(totalScale, totalScale)
                postTranslate(dx, dy)
            }
            canvas.drawBitmap(source, matrix, paint)

            FileOutputStream(customIconFile).use { out ->
                output.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            output.recycle()
            customIconFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    fun loadCustomIconBitmap(): Bitmap? {
        if (!customIconFile.exists()) return null
        return try {
            BitmapFactory.decodeFile(customIconFile.absolutePath)
        } catch (_: Exception) {
            null
        }
    }

    fun clearCustomIconFile() {
        runCatching {
            if (customIconFile.exists()) customIconFile.delete()
        }
    }

    fun requestPinCustomShortcut(label: String = "Aurelia Music"): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(appContext)) return false
        val bitmap = loadCustomIconBitmap() ?: return false
        val launchIntent = Intent(appContext, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val shortcut = ShortcutInfoCompat.Builder(appContext, "aurelia_custom_icon_${System.currentTimeMillis()}")
            .setShortLabel(label.take(24).ifBlank { "Aurelia Music" })
            .setLongLabel(label.take(30).ifBlank { "Aurelia Music" })
            .setIcon(IconCompat.createWithBitmap(bitmap))
            .setIntent(launchIntent)
            .build()

        return ShortcutManagerCompat.requestPinShortcut(appContext, shortcut, null)
    }

    fun getDrawableIdByName(name: String): Int {
        return appContext.resources.getIdentifier(name, "drawable", appContext.packageName)
    }
}
