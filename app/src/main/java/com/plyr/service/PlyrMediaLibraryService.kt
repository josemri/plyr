package com.plyr.service

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaLibraryService.LibraryParams
import androidx.media3.session.MediaLibraryService.MediaLibrarySession
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.plyr.database.PlaylistEntity
import com.plyr.database.PlaylistLocalRepository
import com.plyr.database.TrackEntity
import com.plyr.player.ExoAudioPlayer
import com.plyr.player.LazyTrackSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Biblioteca de Android Auto.
 *
 * No tiene reproductor propio: se enlaza a [MusicService] y monta su
 * [MediaLibrarySession] sobre el [ExoAudioPlayer] compartido. La app y el coche
 * usan así la misma cola y el mismo reproductor.
 */
class PlyrMediaLibraryService : MediaLibraryService() {

    private var musicService: MusicService? = null
    private var mediaLibrarySession: MediaLibrarySession? = null

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val service = (binder as? MusicService.MusicBinder)?.getService() ?: return
            musicService = service
            val player = service.audioPlayer?.let { (it as? ExoAudioPlayer)?.player } ?: return
            if (mediaLibrarySession == null) {
                mediaLibrarySession = MediaLibrarySession.Builder(this@PlyrMediaLibraryService, player, LibraryCallback())
                    .setId(SESSION_ID)
                    .build()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            musicService = null
        }
    }

    override fun onCreate() {
        super.onCreate()
        Intent(this, MusicService::class.java).also {
            startService(it)
            bindService(it, connection, BIND_AUTO_CREATE)
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaLibrarySession

    override fun onDestroy() {
        serviceScope.cancel()
        try { unbindService(connection) } catch (_: Exception) { }
        musicService = null
        mediaLibrarySession?.release()
        mediaLibrarySession = null
        super.onDestroy()
    }

    private inner class LibraryCallback : MediaLibrarySession.Callback {

        @OptIn(UnstableApi::class)
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val libraryParams = LibraryParams.Builder()
                .setExtras(Bundle().apply { putBoolean(CONTENT_STYLE_SUPPORTED, true) })
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(rootNode(), libraryParams))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<com.google.common.collect.ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<com.google.common.collect.ImmutableList<MediaItem>>>()
            serviceScope.launch {
                try {
                    future.set(LibraryResult.ofItemList(childrenPage(parentId, page, pageSize), params))
                } catch (t: Throwable) {
                    Log.e(TAG, "onGetChildren error parentId=$parentId", t)
                    future.set(LibraryResult.ofError(SessionError.ERROR_UNKNOWN))
                }
            }
            return future
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val future = SettableFuture.create<LibraryResult<MediaItem>>()
            serviceScope.launch {
                try {
                    val item = itemFor(mediaId)
                    future.set(
                        if (item != null) LibraryResult.ofItem(item, null)
                        else LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
                    )
                } catch (t: Throwable) {
                    Log.e(TAG, "onGetItem error mediaId=$mediaId", t)
                    future.set(LibraryResult.ofError(SessionError.ERROR_UNKNOWN))
                }
            }
            return future
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            val future = SettableFuture.create<LibraryResult<Void>>()
            serviceScope.launch {
                try {
                    val count = searchTracks(query).size
                    session.notifySearchResultChanged(browser, query, count, params)
                    future.set(LibraryResult.ofVoid(params))
                } catch (t: Throwable) {
                    Log.e(TAG, "onSearch error", t)
                    future.set(LibraryResult.ofError(SessionError.ERROR_UNKNOWN))
                }
            }
            return future
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<com.google.common.collect.ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<com.google.common.collect.ImmutableList<MediaItem>>>()
            serviceScope.launch {
                try {
                    val pageTracks = CarLibrary.page(searchTracks(query), page, pageSize)
                    future.set(LibraryResult.ofItemList(pageTracks.mapConcurrently { trackNode(it) }, params))
                } catch (t: Throwable) {
                    Log.e(TAG, "onGetSearchResult error", t)
                    future.set(LibraryResult.ofError(SessionError.ERROR_UNKNOWN))
                }
            }
            return future
        }

        @OptIn(UnstableApi::class)
        @SuppressLint("UnsafeOptInUsageError")
        override fun onSetMediaItems(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            serviceScope.launch {
                try {
                    // El coche solo manda el mediaId: sin metadatos el reproductor
                    // no tiene título (notificación "plyr is running", tarjeta sin nombre).
                    val tracks = allTracks().associateBy { it.id }
                    val resolved = mediaItems.mapIndexed { index, item ->
                        if (!item.mediaId.startsWith(TRACK_PREFIX)) return@mapIndexed item
                        val trackId = item.mediaId.removePrefix(TRACK_PREFIX)
                        val track = tracks[trackId]
                        // Portada solo de la pista que empieza: una por ítem retrasaría la respuesta.
                        val artwork = if (index == startIndex) {
                            track?.youtubeVideoId?.let { CarArtwork.forVideo(this@PlyrMediaLibraryService, it) }
                        } else {
                            null
                        }
                        MediaItem.Builder()
                            .setMediaId(item.mediaId)
                            .setUri(LazyTrackSource.uriFor(trackId))
                            .setMediaMetadata(
                                MediaMetadata.Builder()
                                    .setTitle(track?.name ?: item.mediaMetadata.title)
                                    .setArtist(track?.artists ?: item.mediaMetadata.artist)
                                    .setIsPlayable(true)
                                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                                    .artwork(artwork)
                                    .build()
                            )
                            .build()
                    }
                    future.set(MediaSession.MediaItemsWithStartPosition(resolved, startIndex, startPositionMs))
                } catch (t: Throwable) {
                    Log.e(TAG, "onSetMediaItems error", t)
                    future.setException(t)
                }
            }
            return future
        }
    }

    private suspend fun childrenPage(parentId: String, page: Int, pageSize: Int): List<MediaItem> {
        val repo = PlaylistLocalRepository(this)
        return when {
            parentId == ROOT_ID -> listOf(listasNode(), favoritasNode())
            parentId == PLAYLISTS_NODE -> {
                val all = PlaylistLocalRepository.visiblePlaylists(repo.getAllPlaylists())
                CarLibrary.page(all, page, pageSize).mapConcurrently { playlistNode(it) }
            }
            parentId == LIKED_NODE -> {
                val all = repo.getTracksByPlaylistSync(PlaylistLocalRepository.LIKED_SONGS_ID)
                CarLibrary.page(all, page, pageSize).mapConcurrently { trackNode(it) }
            }
            parentId.startsWith(PLAYLIST_PREFIX) -> {
                val all = repo.getTracksByPlaylistSync(parentId.removePrefix(PLAYLIST_PREFIX))
                CarLibrary.page(all, page, pageSize).mapConcurrently { trackNode(it) }
            }
            else -> emptyList()
        }
    }

    private suspend fun itemFor(mediaId: String): MediaItem? {
        val repo = PlaylistLocalRepository(this)
        return when {
            mediaId == ROOT_ID -> rootNode()
            mediaId == PLAYLISTS_NODE -> listasNode()
            mediaId == LIKED_NODE -> favoritasNode()
            mediaId.startsWith(PLAYLIST_PREFIX) -> {
                val id = mediaId.removePrefix(PLAYLIST_PREFIX)
                PlaylistLocalRepository.visiblePlaylists(repo.getAllPlaylists())
                    .firstOrNull { it.remoteId == id }
                    ?.let { playlistNode(it) }
            }
            mediaId.startsWith(TRACK_PREFIX) ->
                repo.findTrackById(mediaId.removePrefix(TRACK_PREFIX))?.let { trackNode(it) }
            else -> null
        }
    }

    private suspend fun allTracks(): List<TrackEntity> {
        val repo = PlaylistLocalRepository(this)
        return repo.getAllPlaylists()
            .flatMap { repo.getTracksByPlaylistSync(it.remoteId) }
            .distinctBy { it.id }
    }

    private suspend fun searchTracks(query: String): List<TrackEntity> {
        val repo = PlaylistLocalRepository(this)
        return PlaylistLocalRepository.visiblePlaylists(repo.getAllPlaylists())
            .flatMap { repo.getTracksByPlaylistSync(it.remoteId) }
            .distinctBy { it.id }
            .filter { CarLibrary.matches(query, it.name, it.artists) }
    }

    private suspend fun playlistNode(pl: PlaylistEntity): MediaItem {
        val artwork = pl.imageUrl?.let { CarArtwork.forUrl(this, it) }
        return MediaItem.Builder()
            .setMediaId("$PLAYLIST_PREFIX${pl.remoteId}")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setTitle(pl.name)
                    .setSubtitle("${pl.trackCount} pistas")
                    .setMediaType(MediaMetadata.MEDIA_TYPE_PLAYLIST)
                    .setExtras(styleHints(playable = gridStyle()))
                    .artwork(artwork)
                    .build()
            )
            .build()
    }

    private suspend fun trackNode(tr: TrackEntity): MediaItem {
        val artwork = tr.youtubeVideoId?.let { CarArtwork.forVideo(this, it) }
        return MediaItem.Builder()
            .setMediaId("$TRACK_PREFIX${tr.id}")
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setTitle(tr.name)
                    .setArtist(tr.artists)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .artwork(artwork)
                    .build()
            )
            .build()
    }

    private fun rootNode(): MediaItem =
        folderNode(ROOT_ID, "plyr", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED, styleHints(browsable = categoryGridStyle()))

    private fun listasNode(): MediaItem =
        folderNode(PLAYLISTS_NODE, "Listas", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS, styleHints(browsable = categoryGridStyle()))

    private fun favoritasNode(): MediaItem =
        folderNode(LIKED_NODE, "Favoritas", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS, styleHints(playable = gridStyle()))

    private fun folderNode(id: String, title: String, mediaType: Int, extras: Bundle): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setTitle(title)
                    .setMediaType(mediaType)
                    .setExtras(extras)
                    .build()
            )
            .build()

    /** Indica a Android Auto cómo pintar los hijos de este nodo: rejilla o lista. */
    @OptIn(UnstableApi::class)
    private fun gridStyle(): Int = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM

    @OptIn(UnstableApi::class)
    private fun categoryGridStyle(): Int = MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_CATEGORY_GRID_ITEM

    @OptIn(UnstableApi::class)
    private fun styleHints(browsable: Int? = null, playable: Int? = null): Bundle = Bundle().apply {
        browsable?.let { putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE, it) }
        playable?.let { putInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE, it) }
    }

    private fun MediaMetadata.Builder.artwork(bytes: ByteArray?): MediaMetadata.Builder =
        if (bytes == null) this else setArtworkData(bytes, MediaMetadata.PICTURE_TYPE_FRONT_COVER)

    private suspend fun <T> List<T>.mapConcurrently(transform: suspend (T) -> MediaItem): List<MediaItem> =
        coroutineScope { map { async { transform(it) } }.awaitAll() }

    @OptIn(UnstableApi::class)
    companion object {
        const val ROOT_ID = "root"
        const val PLAYLISTS_NODE = "playlists"
        const val LIKED_NODE = "liked"
        private const val PLAYLIST_PREFIX = "pl_"
        private const val TRACK_PREFIX = "tr_"
        private const val SESSION_ID = "plyr-auto"
        private const val CONTENT_STYLE_SUPPORTED = "android.media.browse.CONTENT_STYLE_SUPPORTED"
        private const val TAG = "PlyrMediaLib"
    }
}
