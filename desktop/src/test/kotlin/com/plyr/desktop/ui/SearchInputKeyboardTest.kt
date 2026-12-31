package com.plyr.desktop.ui

import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import com.plyr.desktop.search.SearchState
import com.plyr.desktop.ui.screens.SearchScreen
import com.plyr.desktop.ui.theme.PlyrTheme
import com.plyr.receivers.MediaCommand
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Regresión: escribir un espacio con el buscador enfocado no debe llegar al
 * `onKeyEvent` de la raíz como `PLAY_PAUSE` y parar la canción.
 */
@OptIn(ExperimentalTestApi::class)
class SearchInputKeyboardTest {

    @Test
    fun espacioEnElBuscadorNoDisparaPlayPause() = runComposeUiTest {
        var playPauseCommands = 0
        var query by mutableStateOf("")

        setContent {
            PlyrTheme {
                Box(
                    Modifier
                        .fillMaxSize()
                        .focusable()
                        .onKeyEvent { event ->
                            if (KeyboardShortcuts.commandFor(event) == MediaCommand.PLAY_PAUSE) {
                                playPauseCommands++
                            }
                            false
                        },
                ) {
                    SearchScreen(
                        state = SearchState(query = query),
                        onQueryChange = { query = it },
                        onSearch = {},
                        onPlayResult = {},
                    )
                }
            }
        }

        onNodeWithTag("search_input").performClick()
        onNodeWithTag("search_input").performKeyInput { pressKey(Key.Spacebar) }

        assertEquals("el espacio no debe subir como atajo de reproducción", 0, playPauseCommands)
        onNodeWithTag("search_input").performTextInput("daft")
        assertEquals("el campo sigue admitiendo texto", "daft", query)
    }

    @Test
    fun espacioFueraDelBuscadorSiDisparaPlayPause() = runComposeUiTest {
        var playPauseCommands = 0
        var query = ""
        val shortcutsFocus = FocusRequester()

        setContent {
            PlyrTheme {
                LaunchedEffect(Unit) { shortcutsFocus.requestFocus() }
                Box(
                    Modifier
                        .fillMaxSize()
                        .focusRequester(shortcutsFocus)
                        .focusable()
                        .onKeyEvent { event ->
                            if (KeyboardShortcuts.commandFor(event) == MediaCommand.PLAY_PAUSE) {
                                playPauseCommands++
                            }
                            false
                        },
                ) {
                    SearchScreen(
                        state = SearchState(query = query),
                        onQueryChange = { query = it },
                        onSearch = {},
                        onPlayResult = {},
                    )
                }
            }
        }

        onRoot().performClick()
        onRoot().performKeyInput { pressKey(Key.Spacebar) }

        assertEquals("sin campo enfocado el espacio sigue siendo play/pausa", 1, playPauseCommands)
        assertEquals("y no se escribe en el buscador", "", query)
    }
}
