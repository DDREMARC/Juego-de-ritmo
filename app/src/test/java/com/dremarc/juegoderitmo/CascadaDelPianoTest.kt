package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CascadaDelPianoTest {
    @Test
    fun lasTeclasEstanEnLaEscalaUnoYElHorizonteEnSuY() {
        assertEquals(0f, CascadaDelPiano.altura(0f), 1e-6f)
        assertEquals(1f, CascadaDelPiano.altura(1f), 1e-6f)
        assertEquals(1f, CascadaDelPiano.escala(0f), 1e-6f)
        assertEquals(CascadaDelPiano.ESCALA_LEJOS, CascadaDelPiano.escala(1f), 1e-6f)
        assertEquals(175f / 830f, CascadaDelPiano.ESCALA_LEJOS, 1e-6f)
    }

    @Test
    fun laAlturaSubeEnLineaRectaYSeAcotaEnElHorizonte() {
        assertEquals(0.5f, CascadaDelPiano.altura(0.5f), 1e-6f)
        assertEquals(1f, CascadaDelPiano.altura(1.08f), 1e-6f)
        assertEquals(CascadaDelPiano.D_MINIMA, CascadaDelPiano.altura(-5f), 1e-6f)
        var antes = CascadaDelPiano.altura(CascadaDelPiano.D_MINIMA)
        var d = CascadaDelPiano.D_MINIMA + 0.01f
        while (d <= CascadaDelPiano.PROFUNDIDAD_MAXIMA) {
            val a = CascadaDelPiano.altura(d)
            assertTrue(a >= antes)
            antes = a
            d += 0.01f
        }
    }

    @Test
    fun laEscalaDisminuyeSinParadaHaciaElHorizonte() {
        var antes = CascadaDelPiano.escala(CascadaDelPiano.D_MINIMA)
        var d = CascadaDelPiano.D_MINIMA + 0.01f
        while (d <= 1f) {
            val e = CascadaDelPiano.escala(d)
            assertTrue(e <= antes + 1e-6f)
            antes = e
            d += 0.01f
        }
    }

    @Test
    fun pisoYCimaSonLasFraccionesDeLasTeclasYDelHorizonte() {
        assertEquals(1f - 890f / 1080f, CascadaDelPiano.PISO, 1e-6f)
        assertEquals(1f - 235f / 1080f, CascadaDelPiano.CIMA, 1e-6f)
    }

    @Test
    fun laMitadDeLaTeclaCabeEnLaBandaDeNotas() {
        assertEquals(90f / 1080f, RutaDeToques.TECLA_ALTO * 0.5f, 1e-6f)
        val centro = RutaDeToques.yCentroDeTecla(1080f)
        assertEquals(1080f - 890f, centro, 0.01f)
        assertEquals(1080f - 800f, centro + RutaDeToques.mediaAltoDeTecla(1080f), 0.01f)
    }
}
