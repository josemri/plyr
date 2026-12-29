package com.plyr.desktop.ui.screens

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.v2.runComposeUiTest
import com.plyr.desktop.player.PlayerTrack
import com.plyr.desktop.search.SearchState
import com.plyr.desktop.ui.components.TrackMenuActions
import com.plyr.desktop.ui.theme.PlyrTheme
import com.plyr.network.YouTubePlaylistInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tests de UI de la pantalla de búsqueda (M7): resultados, estados vacío/carga/
 * error y el callback de reproducción. Se renderiza con estado falso, así que no
 * toca ni red ni motor de audio.
 */
@OptIn(ExperimentalTestApi::class)
class SearchScreenTest {

    private fun track(id: String) = PlayerTrack(id = id, title = "Track $id", artist = "Artist $id", duration = "3:00")

    @Test
    fun muestraResultadosYAlPulsarReproduce() = runComposeUiTest {
        var played: Int? = null
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(query = "daft punk", results = listOf(track("a"), track("b"))),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = { played = it },
                )
            }
        }

        onNodeWithText("1. Track a").assertIsDisplayed()
        onNodeWithText("2. Track b").assertIsDisplayed()

        onNodeWithTag("search_result_1").performClick()
        assertEquals(1, played)
    }

    @Test
    fun estadoVacioMuestraMensaje() = runComposeUiTest {
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(query = "nada"),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                )
            }
        }

        onNodeWithTag("search_empty").assertIsDisplayed()
    }

    @Test
    fun estadoDeCargaMuestraIndicador() = runComposeUiTest {
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(query = "x", isLoading = true),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                )
            }
        }

        onNodeWithTag("search_loading").assertIsDisplayed()
    }

    @Test
    fun estadoDeErrorMuestraElMensaje() = runComposeUiTest {
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(query = "x", error = "red caída"),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                )
            }
        }

        onNodeWithTag("search_error").assertIsDisplayed()
    }

    @Test
    fun noHayBotonDeCierreNiDeBusquedaYEnterLanzaLaConsulta() = runComposeUiTest {
        var searched: String? = null
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(query = "daft punk"),
                    onQueryChange = {},
                    onSearch = { searched = it },
                    onPlayResult = {},
                )
            }
        }

        onNodeWithTag("back_from_SEARCH").assertDoesNotExist()
        onNodeWithTag("search_button").assertDoesNotExist()

        onNodeWithTag("search_input").performImeAction()
        assertEquals("daft punk", searched)
    }

    @Test
    fun muestraListasYAlPulsarAbreElDetalle() = runComposeUiTest {
        var opened: YouTubePlaylistInfo? = null
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(
                        query = "mix",
                        playlists = listOf(YouTubePlaylistInfo("PL1", "Mix", "DJ", 3, null)),
                    ),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                    onOpenPlaylist = { opened = it },
                )
            }
        }

        onNodeWithTag("search_playlist_PL1").assertIsDisplayed()
        onNodeWithTag("search_playlist_PL1").performClick()

        assertEquals("PL1", opened?.playlistId)
    }

    @Test
    fun seccionDeVideosPlegadaOcultaSusResultados() = runComposeUiTest {
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(
                        query = "x",
                        results = listOf(track("a")),
                        videosExpanded = false,
                    ),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                )
            }
        }

        onNodeWithTag("search_videos_header").assertIsDisplayed()
        onNodeWithTag("search_result_0").assertDoesNotExist()
    }

    @Test
    fun plegarVideosInvocaElCallback() = runComposeUiTest {
        var toggled = false
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(query = "x", results = listOf(track("a"))),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                    onToggleVideos = { toggled = true },
                )
            }
        }

        onNodeWithTag("search_videos_header").performClick()

        assertTrue(toggled)
    }

    @Test
    fun seccionDeListasPlegadaOcultaSusListas() = runComposeUiTest {
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(
                        query = "x",
                        playlists = listOf(YouTubePlaylistInfo("PL1", "Mix", "DJ", 3, null)),
                        playlistsExpanded = false,
                    ),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                    onOpenPlaylist = {},
                )
            }
        }

        onNodeWithTag("search_playlists_header").assertIsDisplayed()
        onNodeWithTag("search_playlist_PL1").assertDoesNotExist()
    }

    // --- M21: paginación («cargar más») ---

    @Test
    fun cargarMasApareceConElUmbralYUnaPaginaDetras() = runComposeUiTest {
        var loaded = false
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(
                        query = "x",
                        results = (1..10).map { track("t$it") },
                        hasMore = true,
                    ),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                    onLoadMore = { loaded = true },
                )
            }
        }

        onNodeWithTag("search_load_more").assertIsDisplayed()
        onNodeWithTag("search_load_more").performClick()

        assertTrue(loaded)
    }

    @Test
    fun sinPaginaDetrasNoSeOfreceCargarMas() = runComposeUiTest {
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(
                        query = "x",
                        results = (1..15).map { track("t$it") },
                        hasMore = false,
                    ),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                )
            }
        }

        onNodeWithTag("search_load_more").assertDoesNotExist()
    }

    @Test
    fun porDebajoDelUmbralNoSeOfreceCargarMas() = runComposeUiTest {
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(
                        query = "x",
                        results = (1..5).map { track("t$it") },
                        hasMore = true,
                    ),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                )
            }
        }

        onNodeWithTag("search_load_more").assertDoesNotExist()
    }

    @Test
    fun mientrasCargaMasSeMuestraElIndicador() = runComposeUiTest {
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(
                        query = "x",
                        results = (1..10).map { track("t$it") },
                        hasMore = true,
                        isLoadingMore = true,
                    ),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                )
            }
        }

        onNodeWithTag("search_loading_more").assertIsDisplayed()
        onNodeWithTag("search_load_more").assertDoesNotExist()
    }

    // --- M22: menú de acciones por pista ---

    @Test
    fun elMenuDeUnResultadoOfreceAcciones() = runComposeUiTest {
        val liked = mutableListOf<PlayerTrack>()
        var queued: PlayerTrack? = null

        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(query = "x", results = listOf(track("a"))),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                    menuActions = TrackMenuActions(
                        isLiked = { false },
                        onToggleLike = { liked += it },
                        onAddToQueue = { queued = it },
                        onShare = {},
                    ),
                )
            }
        }

        onNodeWithTag("search_menu_0").performClick()
        onNodeWithTag("track_like", useUnmergedTree = true).performClick()

        assertEquals(listOf(track("a")), liked)

        onNodeWithTag("search_menu_0").performClick()
        onNodeWithTag("track_add_queue", useUnmergedTree = true).performClick()

        assertEquals(track("a"), queued)
    }

    @Test
    fun sinAccionesNoSeMuestraElMenu() = runComposeUiTest {
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(query = "x", results = listOf(track("a"))),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                )
            }
        }

        onNodeWithTag("search_menu_0").assertDoesNotExist()
    }

    // --- Resultados en scroll vertical; carrusel solo para listas ---

    @Test
    fun lasCancionesSalenEnListaVerticalSinPaquetes() = runComposeUiTest {
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(query = "x", results = (1..7).map { track("t$it") }),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                )
            }
        }

        onNodeWithTag("search_pack_0").assertDoesNotExist()
        onNodeWithTag("search_songs_carousel").assertDoesNotExist()
        for (i in 0..6) onNodeWithTag("search_result_$i").assertIsDisplayed()

        onNodeWithText("1. Track t1").assertIsDisplayed()
        onNodeWithText("6. Track t6").assertIsDisplayed()
        onNodeWithText("7. Track t7").assertIsDisplayed()

        // Confirmación de que es una columna: cada fila está más abajo que la anterior.
        val bounds = (0..6).map { onNodeWithTag("search_result_$it").getBoundsInRoot().top }
        assertEquals(bounds.sorted(), bounds)
    }

    @Test
    fun elCarruselDeListasMuestraTarjetasConSuTitulo() = runComposeUiTest {
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(
                        query = "mix",
                        playlists = listOf(
                            YouTubePlaylistInfo("PL1", "Mix", "DJ", 3, null),
                            YouTubePlaylistInfo("PL2", "Otra", "Alguien", 9, null),
                        ),
                    ),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                    onOpenPlaylist = {},
                )
            }
        }

        onNodeWithTag("search_playlists_carousel").assertIsDisplayed()
        onNodeWithText("Mix").assertIsDisplayed()
        onNodeWithText("Otra").assertIsDisplayed()
    }

    @Test
    fun elCarruselDeListasSeMueveConLosBotones() = runComposeUiTest {
        setContent {
            PlyrTheme {
                SearchScreen(
                    state = SearchState(
                        query = "mix",
                        playlists = (1..10).map {
                            YouTubePlaylistInfo("PL$it", "Mix $it", "DJ", 3, null)
                        },
                    ),
                    onQueryChange = {},
                    onSearch = {},
                    onPlayResult = {},
                    onOpenPlaylist = {},
                )
            }
        }

        onNodeWithTag("search_playlists_prev").assertIsDisplayed()
        onNodeWithTag("search_playlists_next").assertIsDisplayed()
        val before = onNodeWithTag("search_playlist_PL1").getBoundsInRoot().left
        onNodeWithTag("search_playlists_next").performClick()
        val after = onNodeWithTag("search_playlist_PL1").getBoundsInRoot().left
        assertTrue("al pulsar > el carrusel se desplaza a la izquierda", after < before)

        onNodeWithTag("search_playlists_prev").performClick()
        val back = onNodeWithTag("search_playlist_PL1").getBoundsInRoot().left
        assertEquals(before.value, back.value, 1f)
    }
}
