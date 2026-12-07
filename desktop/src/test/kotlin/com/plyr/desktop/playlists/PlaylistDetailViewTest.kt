package com.plyr.desktop.playlists

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.v2.runComposeUiTest
import com.plyr.database.LikedSongs
import com.plyr.database.PlaylistRecord
import com.plyr.database.PlaylistSource
import com.plyr.database.TrackRecord
import com.plyr.desktop.config.DesktopConfig
import com.plyr.desktop.config.Language
import com.plyr.desktop.database.DesktopDatabase
import com.plyr.desktop.database.InMemoryTombstoneStore
import com.plyr.desktop.database.PlaylistRepository
import com.plyr.desktop.download.AudioDownloader
import com.plyr.desktop.download.AudioFetcher
import com.plyr.desktop.download.DownloadController
import com.plyr.desktop.download.DownloadedAudioStore
import com.plyr.desktop.player.PlayerTrack
import com.plyr.desktop.ui.theme.PlyrTheme
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

private const val BASE_TIME = 1_700_000_000_000L

/**
 * Detalle de lista con la UI de descarga offline (M17): el botón descarga las
 * pistas que falten, marca las pistas offline con `↓` y permite borrar la
 * descarga de una pista. La descarga va con un fetcher inyectado (sin red).
 */
@OptIn(ExperimentalTestApi::class)
class PlaylistDetailViewTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private lateinit var database: DesktopDatabase
    private lateinit var repository: PlaylistRepository
    private lateinit var scope: CoroutineScope
    private lateinit var controller: PlaylistsController
    private lateinit var downloadStore: DownloadedAudioStore
    private lateinit var downloadScope: CoroutineScope

    @Before
    fun setUp() {
        DesktopConfig.installSettings(MapSettings())
        DesktopConfig.language = Language.ENGLISH
        database = DesktopDatabase.inMemory()
        repository = PlaylistRepository(database, InMemoryTombstoneStore())
        scope = CoroutineScope(Dispatchers.Unconfined)
        controller = PlaylistsController(scope, repository)
        downloadStore = DownloadedAudioStore(directory = tmp.newFolder().toPath())
        downloadScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    @After
    fun tearDown() {
        downloadScope.cancel()
        scope.cancel()
        database.close()
    }

    private fun downloadController() = DownloadController(
        scope = downloadScope,
        store = downloadStore,
        downloader = AudioDownloader(
            store = downloadStore,
            resolveAudioUrl = { "https://audio/$it" },
            fetcher = AudioFetcher { _, sink, _ ->
                sink.write(byteArrayOf(1))
                true
            },
            retryDelayMs = 0,
        ),
    )

    private fun track(id: String, position: Int, videoId: String) = TrackRecord(
        id = id,
        playlistId = "p1",
        remoteTrackId = "r_$id",
        name = "Song $id",
        artists = "Artist",
        youtubeVideoId = videoId,
        audioUrl = null,
        position = position,
        lastSyncTime = BASE_TIME,
    )

    private fun seedPlaylist() {
        repository.savePlaylist(
            PlaylistRecord(
                remoteId = "p1",
                name = "Lista",
                description = null,
                trackCount = 2,
                imageUrl = null,
                lastSyncTime = BASE_TIME,
                source = PlaylistSource.LOCAL,
                sourceId = null,
            ),
            listOf(track("t1", 0, "vidA"), track("t2", 1, "vidB")),
        )
        controller.selectPlaylist("p1")
    }

    /**
     * Lista de Spotify (compartible) con descripción, para comprobar las
     * etiquetas de la botonera y la línea de descripción que pide la paridad con
     * Android (M33).
     */
    private fun seedShareablePlaylist() {
        val spotifyId = "0123456789abcdefghijkl"
        repository.savePlaylist(
            PlaylistRecord(
                remoteId = "p1",
                name = "Lista",
                description = "Imported from Spotify",
                trackCount = 2,
                imageUrl = null,
                lastSyncTime = BASE_TIME,
                source = PlaylistSource.SPOTIFY,
                sourceId = spotifyId,
            ),
            listOf(track("t1", 0, "vidA"), track("t2", 1, "vidB")),
        )
        controller.selectPlaylist("p1")
    }

    @Test
    fun descargaLaListaYMuestraElIndicadorPorPista() = runComposeUiTest {
        seedPlaylist()
        val download = downloadController()

        // `PlaylistDetailView` emite varios hijos de nivel raíz, así que se
        // envuelve en una `Column` igual que hace `PlaylistsScreen`; si no, los
        // hijos se solaparían en (0,0) y los clics acertarían al nodo de encima.
        setContent {
            val state by controller.state.collectAsState()
            PlyrTheme {
                Column {
                    PlaylistDetailView(
                        controller = controller,
                        downloadController = download,
                        state = state,
                        onPlayTracks = { _, _ -> },
                        onBack = {},
                    )
                }
            }
        }

        waitUntil(timeoutMillis = 10_000) { onAllNodesWithTag("playlist_download").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("playlist_download").assertIsDisplayed()
        onNodeWithTag("playlist_download").performClick()

        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithTag("track_downloaded_r_t1", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() &&
                onAllNodesWithTag("track_downloaded_r_t2", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(downloadStore.isDownloaded("vidA"))
        assertTrue(downloadStore.isDownloaded("vidB"))

        // El botón de la lista pasa a ofrecer `<clr>` (ya está todo offline).
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithTag("playlist_download").fetchSemanticsNodes().isNotEmpty()
        }

        // Borrar la descarga de una sola pista.
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithTag("track_delete_download_r_t1").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("track_delete_download_r_t1").performClick()
        waitUntil(timeoutMillis = 5_000) { !downloadStore.isDownloaded("vidA") }
        waitUntil(timeoutMillis = 5_000) {
            onAllNodesWithTag("track_downloaded_r_t1", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()
        }
        assertFalse(downloadStore.isDownloaded("vidA"))
        assertTrue(downloadStore.isDownloaded("vidB"))
    }

    @Test
    fun elBotonAleatorioBarajaLaLista() = runComposeUiTest {
        seedPlaylist()
        var randomTracks: List<TrackRecord>? = null

        setContent {
            val state by controller.state.collectAsState()
            PlyrTheme {
                Column {
                    PlaylistDetailView(
                        controller = controller,
                        downloadController = downloadController(),
                        state = state,
                        onPlayTracks = { _, _ -> },
                        onBack = {},
                        isRandomizing = false,
                        onPlayRandom = { randomTracks = it },
                    )
                }
            }
        }

        waitUntil(timeoutMillis = 10_000) { onAllNodesWithTag("playlist_random").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("playlist_random").assertIsDisplayed()
        onNodeWithTag("playlist_random").performClick()

        assertEquals(2, randomTracks?.size)
    }

    @Test
    fun enModoAleatorioElBotonPara() = runComposeUiTest {
        seedPlaylist()
        var stopped = false

        setContent {
            val state by controller.state.collectAsState()
            PlyrTheme {
                Column {
                    PlaylistDetailView(
                        controller = controller,
                        downloadController = downloadController(),
                        state = state,
                        onPlayTracks = { _, _ -> },
                        onBack = {},
                        isRandomizing = true,
                        onStopRandomize = { stopped = true },
                    )
                }
            }
        }

        waitUntil(timeoutMillis = 10_000) { onAllNodesWithTag("playlist_random").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("playlist_random").performClick()

        assertTrue(stopped)
    }

    @Test
    fun enModoEdicionAnadePistasBuscandoEnYouTube() = runComposeUiTest {
        seedPlaylist()
        controller.enterEditMode()
        val found = PlayerTrack(id = "vid_x", title = "Nueva", artist = "Art", videoId = "vid_x")

        setContent {
            val state by controller.state.collectAsState()
            PlyrTheme {
                Column {
                    PlaylistDetailView(
                        controller = controller,
                        downloadController = downloadController(),
                        state = state,
                        onPlayTracks = { _, _ -> },
                        onBack = {},
                        searchTracks = { listOf(found) },
                    )
                }
            }
        }

        waitUntil(timeoutMillis = 10_000) { onAllNodesWithTag("playlist_add_search").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("playlist_add_search").performTextInput("nueva")
        onNodeWithTag("playlist_add_search_button").performClick()
        onNodeWithTag("playlist_add_result_0").performClick()

        val stored = repository.tracksByPlaylist("p1")
        assertEquals(3, stored.size)
        assertTrue(stored.any { it.youtubeVideoId == "vid_x" })
    }

    @Test
    fun elMenuDeLaPistaOfreceMeGustaYAnadirACola() = runComposeUiTest {
        seedPlaylist()
        var queued: TrackRecord? = null

        setContent {
            val state by controller.state.collectAsState()
            PlyrTheme {
                Column {
                    PlaylistDetailView(
                        controller = controller,
                        downloadController = downloadController(),
                        state = state,
                        onPlayTracks = { _, _ -> },
                        onBack = {},
                        onAddToQueue = { queued = it },
                    )
                }
            }
        }

        waitUntil(timeoutMillis = 10_000) { onAllNodesWithTag("track_menu_r_t1").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("track_menu_r_t1").performClick()
        onNodeWithTag("track_add_queue", useUnmergedTree = true).performClick()
        assertEquals("r_t1", queued?.remoteTrackId)

        onNodeWithTag("track_menu_r_t2").performClick()
        onNodeWithTag("track_like", useUnmergedTree = true).performClick()
        assertTrue(repository.tracksByPlaylist(LikedSongs.ID).any { it.youtubeVideoId == "vidB" })
    }

    @Test
    fun laBotoneraUsaLasEtiquetasDeAndroidYSinPlayAll() = runComposeUiTest {
        seedShareablePlaylist()

        setContent {
            val state by controller.state.collectAsState()
            PlyrTheme {
                Column {
                    PlaylistDetailView(
                        controller = controller,
                        downloadController = downloadController(),
                        state = state,
                        onPlayTracks = { _, _ -> },
                        onBack = {},
                    )
                }
            }
        }

        // El atrás va a la izquierda del `rnd` (M33) y el play all desaparece.
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithTag("back_from_playlist_detail").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("back_from_playlist_detail").assertIsDisplayed()
        onNodeWithTag("playlist_random").assertIsDisplayed()
        assertTrue(onAllNodesWithTag("playlist_play_all").fetchSemanticsNodes().isEmpty())

        // Las etiquetas son las mismas que las de Android.
        onNodeWithTag("playlist_share").assertTextEquals("<shr>")
        onNodeWithTag("playlist_download").assertTextEquals("<dwn>")
        onNodeWithTag("playlist_edit").assertTextEquals("<edt>")
    }

    @Test
    fun laDescripcionSaleBajoElTituloConTilde() = runComposeUiTest {
        seedShareablePlaylist()

        setContent {
            val state by controller.state.collectAsState()
            PlyrTheme {
                Column {
                    PlaylistDetailView(
                        controller = controller,
                        downloadController = downloadController(),
                        state = state,
                        onPlayTracks = { _, _ -> },
                        onBack = {},
                    )
                }
            }
        }

        // `~` delante y en su propio nodo, para colgarla del título en Android.
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithTag("playlist_description").fetchSemanticsNodes().isNotEmpty() }
        onNodeWithTag("playlist_description").assertIsDisplayed()
        onNodeWithTag("playlist_description").assertTextEquals("~Imported from Spotify")
    }
}
