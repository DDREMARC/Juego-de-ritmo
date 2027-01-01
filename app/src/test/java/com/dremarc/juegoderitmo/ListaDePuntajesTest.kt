package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListaDePuntajesTest {
    private class Memoria : AlmacenDeRecords {
        override fun leer(): String = ""

        override fun escribir(texto: String) {}
    }

    private fun records(): RecordsDeCanciones = RecordsDeCanciones(Memoria()).also { it.cargar() }

    private fun canciones(vararg datos: Triple<Long, String, String>): InstantaneaDeCanciones {
        val n = datos.size
        return InstantaneaDeCanciones.crear(
            Array(n) { datos[it].second },
            Array(n) { datos[it].third },
            LongArray(n) { 1000L },
            1000L,
            hashes = LongArray(n) { datos[it].first },
            duraciones = IntArray(n) { 200000 },
        )
    }

    @Test
    fun ordenaDeMayorAMenorPuntaje() {
        val r = records()
        r.registrar(1L, 200000, 0, 500, 3)
        r.registrar(2L, 200000, 0, 9000, 8)
        r.registrar(3L, 200000, 1, 2500, 5)
        val l = ListaDePuntajes(r)
        l.actualizar(canciones(Triple(1L, "A", "x"), Triple(2L, "B", ""), Triple(3L, "C", "z")))
        assertEquals(3, l.cantidad)
        assertEquals(listOf("B", "C", "A"), listOf(l.titulos[0], l.titulos[1], l.titulos[2]))
        assertEquals(listOf(9000, 2500, 500), listOf(l.puntos[0], l.puntos[1], l.puntos[2]))
        assertEquals("9 000", l.textosDePuntos[0])
        assertEquals(9000, l.mejor)
        assertEquals("9 000", l.textoDelMejor)
    }

    @Test
    fun conPuntajesIgualesDesempataPorRachaYLuegoPorReciente() {
        val r = records()
        r.registrar(1L, 200000, 0, 100, 2)
        r.registrar(2L, 200000, 0, 100, 9)
        r.registrar(3L, 200000, 0, 100, 9)
        val l = ListaDePuntajes(r)
        l.actualizar(canciones(Triple(1L, "A", ""), Triple(2L, "B", ""), Triple(3L, "C", "")))
        assertEquals(listOf("C", "B", "A"), listOf(l.titulos[0], l.titulos[1], l.titulos[2]))
    }

    @Test
    fun filtraPorModoYTodosLosMuestraTodos() {
        val r = records()
        r.registrar(1L, 200000, 0, 100, 1)
        r.registrar(1L, 200000, 1, 300, 1)
        r.registrar(2L, 200000, 4, 200, 1)
        val l = ListaDePuntajes(r)
        val s = canciones(Triple(1L, "A", ""), Triple(2L, "B", ""))
        l.actualizar(s)
        assertEquals(3, l.cantidad)
        assertTrue(l.fijarFiltro(2))
        assertTrue(l.actualizar(s))
        assertEquals(1, l.cantidad)
        assertEquals("A", l.titulos[0])
        assertEquals(1, l.modos[0])
        assertEquals(300, l.mejor)
        l.fijarFiltro(5)
        l.actualizar(s)
        assertEquals(1, l.cantidad)
        assertEquals("B", l.titulos[0])
        assertEquals(4, l.modos[0])
        l.fijarFiltro(4)
        l.actualizar(s)
        assertEquals(0, l.cantidad)
        assertEquals(AvisoDePuntajes.SIN_PUNTAJES_EN_EL_MODO, l.aviso)
        assertEquals(TextosDeLaLista.SIN_MEJOR, l.textoDelMejor)
        l.fijarFiltro(0)
        l.actualizar(s)
        assertEquals(3, l.cantidad)
    }

    @Test
    fun unaFilaPorCancionYModo() {
        val r = records()
        r.registrar(1L, 200000, 0, 100, 1)
        r.registrar(1L, 200500, 0, 400, 2)
        r.registrar(1L, 200000, 2, 50, 1)
        val l = ListaDePuntajes(r)
        l.actualizar(canciones(Triple(1L, "A", "")))
        assertEquals(2, l.cantidad)
        assertEquals(400, l.puntos[0])
        assertEquals(0, l.modos[1] - 2)
    }

    @Test
    fun laCancionBorradaConservaElPuntaje() {
        val r = records()
        r.registrar(1L, 200000, 0, 700, 4)
        r.registrar(9L, 200000, 3, 800, 6)
        val l = ListaDePuntajes(r)
        l.actualizar(canciones(Triple(1L, "A", "Ana")))
        assertEquals(2, l.cantidad)
        assertEquals(TextosDeLaLista.CANCION_BORRADA, l.titulos[0])
        assertTrue(l.borradas[0])
        assertEquals(800, l.puntos[0])
        assertEquals("Nave · racha 6", l.detalles[0])
        assertEquals("A", l.titulos[1])
        assertFalse(l.borradas[1])
        assertEquals("Ana · Orbe · racha 4", l.detalles[1])
    }

    @Test
    fun laDuracionFueraDeTolerciaNoEsLaMismaCancion() {
        val r = records()
        r.registrar(1L, 260000, 0, 700, 4)
        val l = ListaDePuntajes(r)
        l.actualizar(canciones(Triple(1L, "A", "")))
        assertEquals(TextosDeLaLista.CANCION_BORRADA, l.titulos[0])
    }

    @Test
    fun sinArtistaNoSePoneSeparador() {
        assertEquals("Monigote · racha 2", TextosDeLaLista.detalleDePuntaje("", 4, 2))
        assertEquals("Ana · Piano · racha 12", TextosDeLaLista.detalleDePuntaje("Ana", 1, 12))
    }

    @Test
    fun cancionSinNombreTieneTextoPropio() {
        val r = records()
        r.registrar(1L, 200000, 0, 700, 4)
        val l = ListaDePuntajes(r)
        l.actualizar(canciones(Triple(1L, "", "")))
        assertEquals(TextosDeLaLista.CANCION_SIN_NOMBRE, l.titulos[0])
        assertFalse(l.borradas[0])
    }

    @Test
    fun estadoVacioSinPuntajes() {
        val l = ListaDePuntajes(records())
        assertEquals(AvisoDePuntajes.CARGANDO, l.aviso)
        l.actualizar(null)
        assertEquals(AvisoDePuntajes.CARGANDO, l.aviso)
        l.actualizar(canciones())
        assertEquals(0, l.cantidad)
        assertEquals(AvisoDePuntajes.SIN_PUNTAJES, l.aviso)
        assertEquals("Todavía no tienes puntajes. ¡Juega una canción!", l.textoDelAviso())
        assertEquals(0, l.mejor)
    }

    @Test
    fun soloReconstruyeSiCambiaAlgo() {
        val r = records()
        r.registrar(1L, 200000, 0, 100, 1)
        val l = ListaDePuntajes(r)
        val s = canciones(Triple(1L, "A", ""))
        assertTrue(l.actualizar(s))
        val n = l.reconstrucciones
        for (i in 0 until 1000) assertFalse(l.actualizar(s))
        assertEquals(n, l.reconstrucciones)
        assertFalse(l.fijarFiltro(0))
        assertFalse(l.actualizar(s))
        r.registrar(1L, 200000, 0, 200, 1)
        assertTrue(l.actualizar(s))
        assertEquals(200, l.puntos[0])
        assertTrue(l.actualizar(canciones(Triple(1L, "A", ""))))
    }

    @Test
    fun conMilesDeCancionesUnaReconstruccionBasta() {
        val r = records()
        val n = 5000
        for (i in 0 until RecordsDeCanciones.MAXIMO) r.registrar(i.toLong(), 200000, i % 5, i * 3, 1)
        val datos = Array(n) { Triple(it.toLong(), "c$it", "") }
        val l = ListaDePuntajes(r)
        val s = canciones(*datos)
        l.actualizar(s)
        assertEquals(RecordsDeCanciones.MAXIMO, l.cantidad)
        assertEquals("c399", l.titulos[0])
        for (i in 1 until l.cantidad) assertTrue(l.puntos[i - 1] >= l.puntos[i])
    }

    @Test
    fun elFiltroFueraDeRangoSeAjusta() {
        val l = ListaDePuntajes(records())
        l.fijarFiltro(99)
        assertEquals(5, l.filtro)
        l.fijarFiltro(-4)
        assertEquals(0, l.filtro)
    }

    @Test
    fun colorYTamanoPorPuesto() {
        assertEquals(listOf(255f / 255f, 176f / 255f, 60f / 255f), EstiloDePuntajes.colorDelNumero(0).toList())
        assertEquals(listOf(208f / 255f, 206f / 255f, 196f / 255f), EstiloDePuntajes.colorDelNumero(1).toList())
        assertEquals(listOf(200f / 255f, 130f / 255f, 80f / 255f), EstiloDePuntajes.colorDelNumero(2).toList())
        assertEquals(listOf(122f / 255f, 122f / 255f, 115f / 255f), EstiloDePuntajes.colorDelNumero(3).toList())
        assertEquals(listOf(122f / 255f, 122f / 255f, 115f / 255f), EstiloDePuntajes.colorDelNumero(250).toList())
        assertEquals(120f, EstiloDePuntajes.tamanoDelNumero(0), 0f)
        assertEquals(96f, EstiloDePuntajes.tamanoDelNumero(1), 0f)
        assertEquals(84f, EstiloDePuntajes.tamanoDelPuntaje(0), 0f)
        assertEquals(72f, EstiloDePuntajes.tamanoDelPuntaje(7), 0f)
        assertTrue(EstiloDePuntajes.esVerde(0))
        assertFalse(EstiloDePuntajes.esVerde(1))
    }

    @Test
    fun losNumerosDeLosPuestos() {
        val l = ListaDePuntajes(records())
        assertEquals("1", l.numero(0))
        assertEquals("400", l.numero(399))
    }

    @Test
    fun losFiltrosUsanLosModosDelJuego() {
        assertEquals(listOf("Todos", "Orbe", "Piano", "Ola", "Nave", "Monigote"), TextosDeLaLista.FILTROS_DE_PUNTAJES.toList())
        assertEquals(DisposicionDePuntajes.FILTROS, TextosDeLaLista.FILTROS_DE_PUNTAJES.size)
    }
}
