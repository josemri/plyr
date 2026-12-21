package com.plyr.network

import com.plyr.utils.UrlParser
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.schabi.newpipe.extractor.stream.StreamType

/**
 * Primer resultado que se puede reproducir como pista. Se salta directos (no
 * tienen duración y VLC los deja en `0:00`) y Shorts.
 */
internal fun firstPlayableVideoId(items: List<StreamInfoItem>): String? =
    items.firstOrNull(::isPlayableSong)?.let { UrlParser.extractYoutubeVideoId(it.url) }

/** Vídeo normal con duración conocida: ni directo, ni Short. */
internal fun isPlayableSong(item: StreamInfoItem): Boolean =
    item.streamType != StreamType.LIVE_STREAM && item.duration > 0 && !item.isShortFormContent
