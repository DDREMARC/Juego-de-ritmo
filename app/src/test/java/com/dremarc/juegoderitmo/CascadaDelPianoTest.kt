package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CascadaDelPianoTest {
    private fun xRelativa(d: Float, lado: Float): Float = lado * CascadaDelPiano.escala(d)

    @Test
    fun cercaDelJugadorEsPlanoYAbierto() {
        assertEquals(0f, CascadaDelPiano.altura(0f), 0.01f)
        assertEquals(CascadaDelPiano.ESCALA_CERCA, CascadaDelPiano.escala(0f), 0.001f)
        assertTrue(CascadaDelPiano.altura(0.1f) < 0.05f)
    }

    @Test
    fun sube_sinParar_hastaElBordeDeArriba() {
        var antes = CascadaDelPiano.altura(0f)
        var d = 0.02f
        while (d <= CascadaDelPiano.PROFUNDIDAD_MAXIMA) {
            val a = CascadaDelPiano.altura(d)
            assertTrue(a >= antes)
            antes = a
            d += 0.02f
        }
        assertEquals(1f, antes, 0.001f)
        assertTrue(CascadaDelPiano.altura(1f) > 0.99f)
        assertTrue(CascadaDelPiano.altura(1.06f) > 0.99f)
    }

    @Test
    fun hayTramoEmpinadoYNoHayHorizonte() {
        val medio = CascadaDelPiano.altura(0.6f) - CascadaDelPiano.altura(0.4f)
        val cerca = CascadaDelPiano.altura(0.2f) - CascadaDelPiano.altura(0f)
        val lejos = CascadaDelPiano.altura(1.1f) - CascadaDelPiano.altura(0.95f)
        assertTrue(medio > cerca * 4f)
        assertTrue(medio > lejos * 2f)
        assertTrue(lejos >= 0f)
    }

    @Test
    fun lasLineasDeAfueraCaenCasiRectasYSoloSeAbrenCercaDeLasTeclas() {
        assertEquals(CascadaDelPiano.ESCALA_LEJOS, CascadaDelPiano.escala(CascadaDelPiano.PROFUNDIDAD_MAXIMA), 0.001f)
        var antes = CascadaDelPiano.escala(0f)
        var d = 0.02f
        while (d <= CascadaDelPiano.PROFUNDIDAD_MAXIMA) {
            val e = CascadaDelPiano.escala(d)
            assertTrue(e <= antes + 1e-5f)
            antes = e
            d += 0.02f
        }
        val arriba = 0.5f * (1f - 0.34f)
        assertTrue(xRelativa(0.6f, arriba) - xRelativa(CascadaDelPiano.PROFUNDIDAD_MAXIMA, arriba) < 0.01f)
        assertTrue(CascadaDelPiano.escala(0f) - CascadaDelPiano.escala(0.35f) > 0.2f)
        assertTrue(CascadaDelPiano.escala(0.6f) - CascadaDelPiano.escala(1.1f) < 0.02f)
    }

    @Test
    fun laAperturaEnArribaCoincideConLoDibujadoPorElUsuario() {
        val ratio = CascadaDelPiano.escala(1.05f)
        val separacion = 1080f * ratio
        assertEquals(477f, separacion, 25f)
        val abajo = 1080f * CascadaDelPiano.escala(0f)
        assertEquals(906f, abajo, 30f)
    }

    @Test
    fun detrasDelJugadorNoColapsa() {
        val a = CascadaDelPiano.altura(-0.25f)
        val b = CascadaDelPiano.altura(-0.1f)
        val c = CascadaDelPiano.altura(0f)
        assertTrue(a < b)
        assertTrue(b < c)
        assertTrue(a >= -0.1f)
        assertTrue(CascadaDelPiano.escala(-0.25f) > CascadaDelPiano.escala(-0.1f))
    }
}
