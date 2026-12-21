package com.plyr.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

/**
 * Selección del vídeo al buscar una canción. Un directo o un Short que salga
 * primero hace que VLC abra un medio sin duración: la pista suena como `0:00`.
 */
class YouTubeSearchSelectionTest {

    private fun item(id: String, type: StreamType, duration: Long, short: Boolean = false) =
        StreamInfoItem(0, "https://www.youtube.com/watch?v=$id", "name $id", type).apply {
            setDuration(duration)
            setShortFormContent(short)
        }

    @Test
    fun `un directo que sale primero no se elige`() {
        val items = listOf(
            item("LIVEAAAAAAA", StreamType.LIVE_STREAM, -1),
            item("VIDEOAAAAAA", StreamType.VIDEO_STREAM, 200),
        )
        assertEquals("VIDEOAAAAAA", firstPlayableVideoId(items))
    }

    @Test
    fun `un short que sale primero no se elige`() {
        val items = listOf(
            item("SHORTAAAAAA", StreamType.VIDEO_STREAM, 40, short = true),
            item("VIDEOAAAAAA", StreamType.VIDEO_STREAM, 200),
        )
        assertEquals("VIDEOAAAAAA", firstPlayableVideoId(items))
    }

    @Test
    fun `un video sin duracion conocida no se elige`() {
        val items = listOf(
            item("NODURAAAAAA", StreamType.VIDEO_STREAM, 0),
            item("VIDEOAAAAAA", StreamType.VIDEO_STREAM, 200),
        )
        assertEquals("VIDEOAAAAAA", firstPlayableVideoId(items))
    }

    @Test
    fun `sin resultados reproducibles devuelve null`() {
        val items = listOf(item("LIVEAAAAAAA", StreamType.LIVE_STREAM, -1))
        assertNull(firstPlayableVideoId(items))
    }
}
