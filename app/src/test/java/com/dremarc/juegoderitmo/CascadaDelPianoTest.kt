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
        assertTrue(CascadaDelPiano.altura(0.1f) < 0.07f)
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
        assertTrue(medio > cerca * 2f)
        assertTrue(medio > lejos * 2f)
        assertTrue(lejos >= 0f)
    }

    @Test
    fun lasLineasDeAfueraBajanVerticalesArribaYSeCurvanDeFormaProgresivaHaciaLasTeclas() {
        assertEquals(CascadaDelPiano.ESCALA_LEJOS, CascadaDelPiano.escala(CascadaDelPiano.PROFUNDIDAD_MAXIMA), 0.001f)
        var antes = CascadaDelPiano.escala(0f)
        var d = 0.02f
        while (d <= CascadaDelPiano.PROFUNDIDAD_MAXIMA) {
            val e = CascadaDelPiano.escala(d)
            assertTrue(e <= antes + 1e-5f)
            antes = e
            d += 0.02f
        }
        assertTrue(CascadaDelPiano.escalaDeAltura(0.95f) - CascadaDelPiano.escalaDeAltura(1f) < 0.003f)
        assertTrue(CascadaDelPiano.escala(0.6f) - CascadaDelPiano.escala(1.1f) > 0.03f)
        assertTrue(CascadaDelPiano.escala(0f) - CascadaDelPiano.escala(0.35f) > 0.12f)
        var pendienteAnterior = 0f
        var h = 0.95f
        while (h >= 0.05f) {
            val pendiente = CascadaDelPiano.escalaDeAltura(h - 0.05f) - CascadaDelPiano.escalaDeAltura(h)
            assertTrue("h $h", pendiente >= pendienteAnterior - 1e-6f)
            pendienteAnterior = pendiente
            h -= 0.05f
        }
    }

    @Test
    fun lasLineasNuncaSeAbrenMasQueEnLasTeclasYArribaQuedanComoAntes() {
        var h = -0.1f
        while (h <= 1f) {
            val e = CascadaDelPiano.escalaDeAltura(h)
            if (h >= 0f) assertTrue(e <= CascadaDelPiano.ESCALA_CERCA + 1e-5f)
            assertTrue(e >= CascadaDelPiano.ESCALA_LEJOS - 1e-5f)
            h += 0.01f
        }
        assertTrue(CascadaDelPiano.escalaDeAltura(0.88f) < CascadaDelPiano.ESCALA_LEJOS + 0.01f)
        val mitadEnLasTeclas = 0.5f * 0.9f * CascadaDelPiano.ESCALA_CERCA
        assertTrue(mitadEnLasTeclas < 0.4f)
        assertTrue(0.5f - mitadEnLasTeclas > 0.1f)
    }

    @Test
    fun lasNotasUsanLaMismaCurvaYLlegaranALasTeclasEnElMomento() {
        assertEquals(0f, CascadaDelPiano.altura(0f), 0.01f)
        assertEquals(CascadaDelPiano.ESCALA_CERCA, CascadaDelPiano.escalaDeAltura(CascadaDelPiano.altura(0f)), 0.001f)
        var antes = -1f
        var d = 0f
        while (d <= CascadaDelPiano.PROFUNDIDAD_MAXIMA) {
            val h = CascadaDelPiano.altura(d)
            assertTrue(h >= antes)
            antes = h
            assertEquals(CascadaDelPiano.escala(d), CascadaDelPiano.escalaDeAltura(h), 1e-6f)
            d += 0.01f
        }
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

    @Test
    fun losUltimos300MsSeMuevenCasiLinealYCubrenLaMitadDeLaTecla() {
        val mitadDeTecla = RutaDeToques.TECLA_ALTO * 0.5f
        val recorrido = (CascadaDelPiano.altura(0.3f) - CascadaDelPiano.altura(0f)) * (1f - 0.15f)
        assertTrue(recorrido >= mitadDeTecla)
        val pendiente = CascadaDelPiano.altura(0.05f) / 0.05f
        var d = 0.05f
        while (d <= 0.3f) {
            val p = CascadaDelPiano.altura(d) / d
            assertEquals(pendiente, p, 0.02f)
            d += 0.05f
        }
    }

    @Test
    fun laCurvaNuevaEsMonotonaYUnidaSinSaltos() {
        var antes = CascadaDelPiano.altura(0f)
        var d = 0.001f
        while (d <= 1.1f) {
            val a = CascadaDelPiano.altura(d)
            assertTrue("d $d", a >= antes - 1e-6f)
            assertTrue("salto en $d", a - antes < 0.01f)
            antes = a
            d += 0.001f
        }
        assertEquals(0f, CascadaDelPiano.altura(0f), 1e-6f)
        assertEquals(1f, CascadaDelPiano.altura(1f), 1e-4f)
    }
}
