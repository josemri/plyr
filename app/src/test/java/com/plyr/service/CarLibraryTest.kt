package com.plyr.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarLibraryTest {

    private val all = listOf(1, 2, 3, 4, 5)

    @Test
    fun page_devuelve_la_primera_pagina() {
        assertEquals(listOf(1, 2), CarLibrary.page(all, 0, 2))
    }

    @Test
    fun page_devuelve_la_ultima_pagina_incompleta() {
        assertEquals(listOf(5), CarLibrary.page(all, 2, 2))
    }

    @Test
    fun page_fuera_de_rango_devuelve_vacio() {
        assertEquals(emptyList<Int>(), CarLibrary.page(all, 3, 2))
    }

    @Test
    fun page_con_argumentos_invalidos_devuelve_vacio() {
        assertEquals(emptyList<Int>(), CarLibrary.page(all, -1, 2))
        assertEquals(emptyList<Int>(), CarLibrary.page(all, 0, 0))
    }

    @Test
    fun page_no_desborda_con_paginas_grandes() {
        assertEquals(all, CarLibrary.page(all, 0, Int.MAX_VALUE))
        assertEquals(emptyList<Int>(), CarLibrary.page(all, 1, Int.MAX_VALUE))
    }

    @Test
    fun matches_busca_en_titulo_y_artista_sin_mayusculas() {
        assertTrue(CarLibrary.matches("LUNA", "Luna roja", "Artista"))
        assertTrue(CarLibrary.matches("artis", "Canción", "Artista Uno"))
    }

    @Test
    fun matches_consulta_vacia_coincide_con_todo() {
        assertTrue(CarLibrary.matches("   ", "Canción", "Artista"))
    }

    @Test
    fun matches_descarta_lo_que_no_contiene_la_consulta() {
        assertFalse(CarLibrary.matches("mar", "Canción", "Artista"))
    }
}
