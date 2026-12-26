package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CascadaDelPianoTest {
    @Test
    fun cercaDelJugadorEsPlanoYSinSalto() {
        assertEquals(0f, CascadaDelPiano.altura(0f), 0.01f)
        assertEquals(1f, CascadaDelPiano.escala(0f), 0.001f)
        assertTrue(CascadaDelPiano.altura(0.1f) < 0.05f)
    }

    @Test
    fun sube_sinParar_hastaArriba() {
        var antes = CascadaDelPiano.altura(0f)
        var d = 0.02f
        while (d <= CascadaDelPiano.PROFUNDIDAD_MAXIMA) {
            val a = CascadaDelPiano.altura(d)
            assertTrue(a >= antes)
            antes = a
            d += 0.02f
        }
        assertTrue(antes > 0.95f)
    }

    @Test
    fun hayTramoEmpinadoYNoHayHorizonte() {
        val medio = CascadaDelPiano.altura(0.8f) - CascadaDelPiano.altura(0.6f)
        val cerca = CascadaDelPiano.altura(0.2f) - CascadaDelPiano.altura(0f)
        val lejos = CascadaDelPiano.altura(1.6f) - CascadaDelPiano.altura(1.4f)
        assertTrue(medio > cerca * 4f)
        assertTrue(medio > lejos * 2f)
        assertTrue(lejos > 0f)
    }

    @Test
    fun laEscalaEstrechaSinColapsar() {
        assertTrue(CascadaDelPiano.escala(1f) < 1f)
        assertTrue(CascadaDelPiano.escala(1.6f) > 0.3f)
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
