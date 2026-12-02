package com.plyr.service

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.plyr.utils.CoverCache
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Portadas para Android Auto: recorte cuadrado del centro y JPEG reducido.
 *
 * Las miniaturas de YouTube son 16:9 y el coche las ajusta al cuadrado con
 * bandas negras. Las miniaturas están pensadas para recortarse, así que se
 * recorta el centro aquí y el resultado viaja embebido en los metadatos, sin
 * que el coche tenga que descargar nada.
 */
object CarArtwork {

    private const val SIZE = 320
    private const val JPEG_QUALITY = 85
    private const val MAX_RES_MIN_WIDTH = 480

    /** Portada de un vídeo: `maxresdefault` si existe (YouTube devuelve un placeholder pequeño si no), si no `hqdefault`. */
    suspend fun forVideo(context: Context, videoId: String): ByteArray? =
        squareJpeg(context, "https://img.youtube.com/vi/$videoId/maxresdefault.jpg", MAX_RES_MIN_WIDTH)
            ?: squareJpeg(context, "https://img.youtube.com/vi/$videoId/hqdefault.jpg", 0)

    /** Portada de una URL cualquiera (p. ej. la de una lista importada). */
    suspend fun forUrl(context: Context, url: String): ByteArray? = squareJpeg(context, url, 0)

    private suspend fun squareJpeg(context: Context, url: String, minWidth: Int): ByteArray? =
        withContext(Dispatchers.IO) {
            val bytes = CoverCache.load(context, url) ?: return@withContext null
            val source = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return@withContext null
            if (source.width < minWidth) return@withContext null
            val side = minOf(source.width, source.height)
            val square = Bitmap.createBitmap(
                source,
                (source.width - side) / 2,
                (source.height - side) / 2,
                side,
                side,
            )
            val output = if (side > SIZE) Bitmap.createScaledBitmap(square, SIZE, SIZE, true) else square
            ByteArrayOutputStream().use { out ->
                output.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                out.toByteArray()
            }
        }
}
