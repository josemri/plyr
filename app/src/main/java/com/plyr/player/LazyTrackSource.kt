package com.plyr.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.ResolvingDataSource
import com.plyr.database.PlaylistLocalRepository
import com.plyr.network.YouTubeManager
import com.plyr.utils.DownloadedAudioStore
import java.io.IOException
import kotlinx.coroutines.runBlocking

/**
 * Resolución perezosa de pistas por id, para Android Auto.
 *
 * El coche entrega la lista completa de una vez. Resolver cada URL de YouTube
 * antes de responder tardaba tanto que el coche mostraba “Could not load your
 * result”. Aquí el item solo lleva `plyr-track://<id>` y la URL real se resuelve
 * cuando ExoPlayer abre esa pista, así que solo cuesta una red por canción que
 * suena.
 */
@OptIn(UnstableApi::class)
object LazyTrackSource {

    private const val SCHEME = "plyr-track"

    fun uriFor(trackId: String): Uri = Uri.Builder().scheme(SCHEME).authority(trackId).build()

    fun dataSourceFactory(context: Context): DataSource.Factory =
        ResolvingDataSource.Factory(DefaultDataSource.Factory(context)) { spec -> resolve(context, spec) }

    /**
     * Corre en el hilo de carga de ExoPlayer. Cualquier excepción que no sea
     * `IOException` se propaga como fallo de la app, así que se convierte aquí
     * en un error de reproducción de la pista, no en un cierre.
     */
    private fun resolve(context: Context, spec: DataSpec): DataSpec {
        if (spec.uri.scheme != SCHEME) return spec
        val trackId = spec.uri.authority ?: throw IOException("Pista sin id")
        val source = try {
            runBlocking { sourceFor(context, trackId) }
        } catch (e: IOException) {
            throw e
        } catch (e: Exception) {
            throw IOException("Fallo resolviendo la pista", e)
        } ?: throw IOException("Sin fuente reproducible para la pista")
        return spec.buildUpon().setUri(source).build()
    }

    private suspend fun sourceFor(context: Context, trackId: String): Uri? {
        val track = PlaylistLocalRepository(context).findTrackById(trackId) ?: return null
        val videoId = track.youtubeVideoId
            ?: YouTubeManager.resolveVideoId(track.name, track.artists, null)
            ?: return null
        return DownloadedAudioStore.localUri(context, videoId)
            ?: YouTubeManager.getAudioUrl(videoId)?.let(Uri::parse)
    }
}
