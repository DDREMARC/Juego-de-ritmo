package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SelectorDeModoTest {
    @Test
    fun lasOpcionesSonLasSeisEnOrden() {
        assertEquals(listOf("Al azar", "Orbe", "Piano", "Ola", "Nave", "Monigote"), SelectorDeModo.NOMBRES.toList())
    }

    @Test
    fun alAzarNoElijeModo() {
        val s = SelectorDeModo()
        assertEquals("Al azar", s.nombre)
        assertEquals(Partida.SIN_ELECCION, s.modoElegido)
    }

    @Test
    fun siguienteYAnteriorDanLaVuelta() {
        val s = SelectorDeModo()
        s.anterior()
        assertEquals("Monigote", s.nombre)
        assertEquals(ColaDeModos.MONIGOTE, s.modoElegido)
        s.siguiente()
        assertEquals("Al azar", s.nombre)
        for (k in 1..5) s.siguiente()
        assertEquals("Monigote", s.nombre)
        s.siguiente()
        assertEquals(SelectorDeModo.AL_AZAR, s.indice)
    }

    @Test
    fun cadaOpcionEquivaleAUnModoDeLaCola() {
        val s = SelectorDeModo()
        val esperados = intArrayOf(ColaDeModos.ORBE, ColaDeModos.PIANO, ColaDeModos.OLA, ColaDeModos.NAVE, ColaDeModos.MONIGOTE)
        for (k in esperados.indices) {
            s.siguiente()
            assertEquals(esperados[k], s.modoElegido)
            assertEquals(TextosDeLaLista.nombreDeModo(esperados[k]), s.nombre)
        }
    }

    @Test
    fun laEleccionGuardadaSeRestauraYLoInvalidoVuelveAAlAzar() {
        assertEquals(3, SelectorDeModo(3).indice)
        assertEquals(0, SelectorDeModo(-1).indice)
        assertEquals(0, SelectorDeModo(99).indice)
        val s = SelectorDeModo()
        s.ir(4)
        assertEquals(4, SelectorDeModo(s.indice).indice)
        s.ir(40)
        assertEquals(0, s.indice)
    }
}

class DisposicionDelSelectorTest {
    private fun preparar(relacion: Float, alto: Float, d: Float, margen: Float): Triple<DisposicionDelSelector, DisposicionDelMenu, RutaDeToques> {
        val ancho = alto * relacion
        val ruta = RutaDeToques()
        ruta.configurarPanel(ancho, alto, margen, 0f, d)
        val sel = DisposicionDelSelector()
        sel.configurar(ancho, alto, d, margen, margen, ruta.panelIzquierda, ruta.panelAbajo)
        val menu = DisposicionDelMenu()
        menu.configurar(ancho, alto, d, margen, 0f, margen, ruta.panelIzquierda, ruta.panelAbajo, 0.7f * 46f * d, 0.7f * 24f * d, 0.7f * 16f * d, 224f / 384f)
        for (s in 0 until DisposicionDelMenu.CANTIDAD) menu.natural[s] = 0.3f * menu.maximoDeTexto(s)
        menu.principal()
        return Triple(sel, menu, ruta)
    }

    private fun cruza(sel: DisposicionDelSelector, s: Int, x0: Float, y0: Float, x1: Float, y1: Float): Boolean =
        sel.x0[s] < x1 && x0 < sel.x1[s] && sel.y0[s] < y1 && y0 < sel.y1[s]

    @Test
    fun enLaReferenciaTieneLasPosicionesDelBoceto() {
        val (sel, _, _) = preparar(2400f / 1080f, 1080f, 2.625f, 0f)
        assertTrue(sel.visible)
        assertEquals(1f, sel.factor, 0f)
        assertEquals(2010f, sel.centroX(DisposicionDelSelector.ICONO), 0.6f)
        assertEquals(1080f - 540f, sel.centroY(DisposicionDelSelector.ICONO), 0.6f)
        assertEquals(1080f - 350f, sel.centroY(DisposicionDelSelector.ETIQUETA), 0.6f)
        assertEquals(1080f - 725f, sel.centroY(DisposicionDelSelector.NOMBRE), 0.6f)
        for (k in 0 until DisposicionDelSelector.PUNTOS) {
            val s = DisposicionDelSelector.PUNTO0 + k
            assertEquals(1900f + 44f * k, sel.centroX(s), 0.6f)
            assertEquals(1080f - 815f, sel.centroY(s), 0.6f)
        }
    }

    @Test
    fun laFlechaSeDetectaEnSuAreaGenerosa() {
        val (sel, _, _) = preparar(2400f / 1080f, 1080f, 2.625f, 0f)
        assertEquals(-1, sel.flechaEn(1790f, 1080f - 540f))
        assertEquals(1, sel.flechaEn(2225f, 1080f - 540f))
        assertEquals(-1, sel.flechaEn(1750f, 1080f - 470f))
        assertEquals(0, sel.flechaEn(2010f, 1080f - 540f))
        assertEquals(0, sel.flechaEn(1790f, 1080f - 900f))
        assertTrue(sel.x1[DisposicionDelSelector.FLECHA_IZQ] - sel.x0[DisposicionDelSelector.FLECHA_IZQ] >= 100f)
    }

    @Test
    fun noSeSolapaConBotonesPanelNiMirixEn16x9Y20x9() {
        for (relacion in floatArrayOf(16f / 9f, 20f / 9f, 2400f / 1080f, 19.5f / 9f)) for (alto in floatArrayOf(720f, 1080f, 1440f)) for (margen in floatArrayOf(0f, 60f)) {
            val (sel, menu, ruta) = preparar(relacion, alto, 2.625f, margen)
            val etiqueta = "r$relacion a$alto m$margen"
            assertTrue(etiqueta, sel.visible)
            for (s in 0 until DisposicionDelSelector.CANTIDAD) {
                assertTrue("$etiqueta panel $s", !(sel.x1[s] > ruta.panelIzquierda + 0.6f && sel.y1[s] > ruta.panelAbajo + 0.6f))
                assertTrue("$etiqueta dentro $s", sel.x0[s] >= -0.6f && sel.x1[s] <= alto * relacion + 0.6f && sel.y0[s] >= -0.6f && sel.y1[s] <= alto + 0.6f)
                for (b in intArrayOf(DisposicionDelMenu.AJUSTES, DisposicionDelMenu.PUNTAJES, DisposicionDelMenu.CANCIONES, DisposicionDelMenu.JUGAR, DisposicionDelMenu.TITULO)) {
                    assertFalse("$etiqueta menu $b con $s", cruza(sel, s, menu.x0[b], menu.y0[b], menu.x1[b], menu.y1[b]))
                }
                val mirixDerecha = alto * relacion * 0.3f
                assertTrue("$etiqueta mirix $s", sel.x0[s] > mirixDerecha)
            }
        }
    }

    @Test
    fun siChocaConElPanelSeEncogeOSeOculta() {
        val sel = DisposicionDelSelector()
        sel.configurar(2400f, 1080f, 2.625f, 0f, 0f, 1700f, 700f)
        assertTrue(sel.factor < 1f)
        if (sel.visible) {
            assertTrue(sel.y1[DisposicionDelSelector.ETIQUETA] <= 700f)
        }
        sel.configurar(2400f, 1080f, 2.625f, 0f, 0f, 1700f, 300f)
        assertFalse(sel.visible)
        assertEquals(0, sel.flechaEn(1790f, 540f))
    }
}
