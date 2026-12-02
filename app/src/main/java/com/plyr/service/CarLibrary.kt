package com.plyr.service

/**
 * Lógica pura de la biblioteca de Android Auto: paginación y búsqueda.
 *
 * Vive fuera de [PlyrMediaLibraryService] para poder testearla sin Android.
 */
object CarLibrary {

    /** Página [page] (base 0) de [all]; vacía si la página no existe. */
    fun <T> page(all: List<T>, page: Int, pageSize: Int): List<T> {
        if (page < 0 || pageSize <= 0) return emptyList()
        val start = (page.toLong() * pageSize).coerceAtMost(all.size.toLong()).toInt()
        val end = (start.toLong() + pageSize).coerceAtMost(all.size.toLong()).toInt()
        return all.subList(start, end)
    }

    /** `true` si [query] aparece en el título o en los artistas (sin distinguir mayúsculas). Consulta vacía coincide con todo. */
    fun matches(query: String, title: String, artists: String): Boolean {
        val q = query.trim().lowercase()
        return q.isEmpty() || title.lowercase().contains(q) || artists.lowercase().contains(q)
    }
}
