package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavegacionDelManualTest {
    @Test
    fun laPaginaSeMantieneEntreCeroYElTotal() {
        val n = NavegacionDelManual(5)
        assertEquals(0, n.pagina)
        assertFalse(n.hayAnterior)
        assertFalse(n.anterior())
        assertEquals(0, n.pagina)
        for (i in 1..4) assertTrue(n.siguiente())
        assertEquals(4, n.pagina)
        assertFalse(n.haySiguiente)
        assertFalse(n.siguiente())
        assertEquals(4, n.pagina)
        assertTrue(n.hayAnterior)
        assertTrue(n.ir(-7) && n.pagina == 0)
        assertTrue(n.ir(99) && n.pagina == 4)
        assertFalse(n.ir(4))
        n.reiniciar()
        assertEquals(0, n.pagina)
    }

    @Test
    fun sinPaginasNoHaceNada() {
        val n = NavegacionDelManual(0)
        assertFalse(n.ir(1))
        assertFalse(n.siguiente())
        assertEquals(0, n.pagina)
    }

    @Test
    fun deslizarALaIzquierdaAvanzaYALaDerechaRetrocede() {
        val n = NavegacionDelManual(4)
        val ancho = 2400f
        val d = 2.625f
        val u = NavegacionDelManual.umbral(ancho, d)
        assertTrue(u >= 0.1f * ancho && u >= 40f * d)
        assertEquals(1, NavegacionDelManual.deslizamiento(-(u + 1f), 0f, ancho, d))
        assertEquals(-1, NavegacionDelManual.deslizamiento(u + 1f, 0f, ancho, d))
        assertEquals(0, NavegacionDelManual.deslizamiento(-(u - 1f), 0f, ancho, d))
        assertEquals(0, NavegacionDelManual.deslizamiento(u - 1f, 0f, ancho, d))
        assertEquals(0, NavegacionDelManual.deslizamiento(-(u + 1f), u * 2f, ancho, d))
        assertEquals(1, NavegacionDelManual.deslizamiento(-(u * 2f), u * 0.5f, ancho, d))
        assertTrue(n.deslizar(-(u + 5f), 0f, ancho, d))
        assertEquals(1, n.pagina)
        assertTrue(n.deslizar(u + 5f, 0f, ancho, d))
        assertEquals(0, n.pagina)
        assertFalse(n.deslizar(u + 5f, 0f, ancho, d))
        assertEquals(0, n.pagina)
        assertFalse(n.deslizar(5f, 3f, ancho, d))
        n.ir(3)
        assertFalse(n.deslizar(-(u + 5f), 0f, ancho, d))
        assertEquals(3, n.pagina)
    }

    @Test
    fun elUmbralEnPantallasPequenasUsaElMinimoEnDp() {
        assertEquals(40f * 3f, NavegacionDelManual.umbral(600f, 3f), 0.001f)
        assertEquals(240f, NavegacionDelManual.umbral(2400f, 1f), 0.001f)
    }

    @Test
    fun cadaPaginaTieneTitulosTextosYDibujosDistintosUsados() {
        val dibujos = HashSet<Pictograma>()
        for (p in ContenidoDelManual.paginas) for (q in p.paneles) dibujos.add(q.dibujo)
        assertEquals(Pictograma.values().size, dibujos.size)
        assertEquals(ContenidoDelManual.paginas.size, ContenidoDelManual.paginas.map { it.titulo }.toSet().size)
    }
}
