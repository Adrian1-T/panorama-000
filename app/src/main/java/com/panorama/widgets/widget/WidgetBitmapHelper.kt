package com.panorama.widgets.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.toArgb
import com.panorama.widgets.data.WidgetStyleConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

object WidgetBitmapHelper {

    fun saveResizedWidgetImage(context: Context, widgetId: String, uri: Uri): String? {
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)

            val maxDim = 900
            var sampleSize = 1
            while (bounds.outWidth / sampleSize > maxDim || bounds.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts)
                ?: return null

            // Eliminar imágenes anteriores de la misma instancia y usar nombre único para refrescar caché
            context.filesDir.listFiles()?.forEach { f ->
                if (f.name.startsWith("widget_bg_${widgetId}_")) {
                    f.delete()
                }
            }

            val outFile = File(context.filesDir, "widget_bg_${widgetId}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                decoded.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            decoded.recycle()
            outFile.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Guarda una foto de recuerdo Polaroid localmente y devuelve también una miniatura compacta Base64 (~12KB)
     * para poder compartirla en tiempo real con amigos por Firestore cuando el álbum es compartido.
     */
    fun savePolaroidImage(context: Context, uri: Uri): Pair<String, String>? {
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)

            var sampleSize = 1
            while (bounds.outWidth / sampleSize > 900 || bounds.outHeight / sampleSize > 900) {
                sampleSize *= 2
            }
            val full = BitmapFactory.decodeByteArray(
                rawBytes,
                0,
                rawBytes.size,
                BitmapFactory.Options().apply { inSampleSize = sampleSize }
            ) ?: return null

            val outFile = File(context.filesDir, "polaroid_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                full.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }

            // Miniatura ligera para compartir en grupo sin exceder cuota de documento Firestore
            val scale = 340f / maxOf(full.width, full.height).coerceAtLeast(1)
            val thumb = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    full,
                    (full.width * scale).toInt().coerceAtLeast(1),
                    (full.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                full
            }
            val baos = ByteArrayOutputStream()
            thumb.compress(Bitmap.CompressFormat.JPEG, 66, baos)
            val base64 = Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)

            if (thumb !== full) thumb.recycle()
            full.recycle()
            outFile.absolutePath to base64
        } catch (_: Exception) {
            null
        }
    }

    fun decodePolaroidBitmap(localPath: String?, imageBase64: String?): Bitmap? {
        if (!localPath.isNullOrBlank()) {
            val f = File(localPath)
            if (f.exists()) {
                BitmapFactory.decodeFile(localPath)?.let { return it }
            }
        }
        if (!imageBase64.isNullOrBlank()) {
            return runCatching {
                val bytes = Base64.decode(imageBase64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
        return null
    }

    fun copyWidgetImage(context: Context, sourcePath: String?, targetKey: String): String? {
        if (sourcePath.isNullOrBlank()) return null
        val src = File(sourcePath)
        if (!src.exists()) return null
        return try {
            val outFile = File(context.filesDir, "widget_bg_${targetKey}_${System.currentTimeMillis()}.jpg")
            src.copyTo(outFile, overwrite = true)
            outFile.absolutePath
        } catch (_: Exception) {
            sourcePath
        }
    }

    fun deleteInstanceImages(context: Context, appWidgetId: Int) {
        if (appWidgetId <= 0) return
        val marker = "_${appWidgetId}_"
        context.filesDir.listFiles()?.forEach { f ->
            if (f.name.startsWith("widget_bg_") && f.name.contains(marker)) {
                f.delete()
            }
        }
    }

    /**
     * Dibuja la imagen en el lateral derecho/inferior con un desvanecido continuo sin cortes ni líneas visibles.
     */
    fun renderStyledBackgroundBitmap(
        style: WidgetStyleConfig,
        widthPx: Int = 640,
        heightPx: Int = 340,
        isHorizontalFade: Boolean = true
    ): Bitmap? {
        val path = style.backgroundImagePath ?: return null
        val file = File(path)
        if (!file.exists()) return null

        val source = BitmapFactory.decodeFile(path) ?: return null
        val out = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        val baseColor = style.resolvedFadeColor().toArgb()
        val rgb = baseColor and 0x00FFFFFF
        val solid100 = rgb or (0xFF shl 24)
        val alpha84 = rgb or (0xD6 shl 24)
        val alpha42 = rgb or (0x6B shl 24)
        val transparent = rgb

        if (style.useFadeOverlay) {
            canvas.drawColor(solid100)
            // La imagen empieza dentro de la zona sólida (30%) para que su borde nunca sea visible
            val dstRect = if (isHorizontalFade) {
                Rect((widthPx * 0.30f).toInt(), 0, widthPx, heightPx)
            } else {
                Rect(0, (heightPx * 0.30f).toInt(), widthPx, heightPx)
            }
            drawCenterCropped(canvas, source, dstRect)

            val gradient = if (isHorizontalFade) {
                LinearGradient(
                    widthPx * 0.34f, 0f, widthPx * 0.78f, 0f,
                    intArrayOf(solid100, alpha84, alpha42, transparent),
                    floatArrayOf(0f, 0.32f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
            } else {
                LinearGradient(
                    0f, heightPx * 0.34f, 0f, heightPx * 0.78f,
                    intArrayOf(solid100, alpha84, alpha42, transparent),
                    floatArrayOf(0f, 0.32f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, widthPx.toFloat(), heightPx.toFloat(), Paint().apply { shader = gradient })
        } else {
            drawCenterCropped(canvas, source, Rect(0, 0, widthPx, heightPx))
            canvas.drawColor(0x28000000)
        }

        source.recycle()
        return out
    }

    private fun drawCenterCropped(canvas: Canvas, source: Bitmap, dstRect: Rect) {
        val dstW = dstRect.width().coerceAtLeast(1)
        val dstH = dstRect.height().coerceAtLeast(1)
        val srcRatio = source.width.toFloat() / source.height.toFloat().coerceAtLeast(1f)
        val dstRatio = dstW.toFloat() / dstH.toFloat()

        val srcRect = if (srcRatio > dstRatio) {
            val cropW = (source.height * dstRatio).toInt()
            val left = ((source.width - cropW) / 2).coerceAtLeast(0)
            Rect(left, 0, left + cropW, source.height)
        } else {
            val cropH = (source.width / dstRatio).toInt()
            val top = ((source.height - cropH) / 2).coerceAtLeast(0)
            Rect(0, top, source.width, top + cropH)
        }
        canvas.drawBitmap(source, srcRect, dstRect, Paint(Paint.FILTER_BITMAP_FLAG))
    }
}
