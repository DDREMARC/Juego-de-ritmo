package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VibracionDeObstaculosTest {
    @Test
    fun desplazamientoQuedaAcotado() {
        assertTrue(Math.abs(VibracionDeObstaculos.desplazamiento(5f, 3f, 3f)) <= 0.05f + 1e-6f)
        assertEquals(0f, VibracionDeObstaculos.desplazamiento(0f, 1f, 1f), 1e-6f)
    }

    @Test
    fun masPulsoMasAmplitud() {
        assertTrue(VibracionDeObstaculos.desplazamiento(1f, 1f, 0f) > VibracionDeObstaculos.desplazamiento(1f, 0f, 0f))
        assertTrue(VibracionDeObstaculos.desplazamiento(1f, 0f, 1f) > VibracionDeObstaculos.desplazamiento(1f, 0f, 0f))
    }

    @Test
    fun loDibujadoNuncaSuperaElRadioReal() {
        assertTrue(VibracionDeObstaculos.extensionMaxima() <= 1f)
        for (p in listOf(-1f, 0f, 0.5f, 1f, 2f)) {
            assertTrue(VibracionDeObstaculos.escalaDeLatido(p) in 0.88f..0.95f)
        }
    }

    @Test
    fun indiceSiempreValido() {
        for (s in -5..200) for (k in 0..70) {
            assertTrue(VibracionDeObstaculos.indice(k, s, 64) in 0..63)
        }
    }

    @Test
    fun radioDeCreacionVariaEntreMenosYMas() {
        assertEquals(0.65f, VibracionDeObstaculos.radioDeCreacion(1f, 0f, 0f), 1e-5f)
        assertEquals(1.5f, VibracionDeObstaculos.radioDeCreacion(1f, 1f, 1f), 1e-5f)
        assertTrue(VibracionDeObstaculos.radioDeCreacion(1f, 0.5f, 1f) > VibracionDeObstaculos.radioDeCreacion(1f, 0.5f, 0f))
    }
}
