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

    @Test
    fun elPuntoMasLejanoDelDibujoNoPasaDelRadioDeGolpe() {
        for (i in 1..6) {
            val d = Dibujos.de("obstacle_$i")
            for (p in listOf(0f, 0.5f, 1f)) {
                val latido = VibracionDeObstaculos.escalaDeDibujo(d.radioMaximo, p)
                val peor = latido * d.radioMaximo * 1.025f * (1f + VibracionDeObstaculos.maximoDeDesplazamiento())
                assertTrue("obstacle_$i $peor", peor <= 1f)
            }
        }
    }

    @Test
    fun elAroNuncaPasaDelRadioDeGolpe() {
        for (amplitud in listOf(1f, 1.3f, 1.6f)) {
            val tope = TrazoAMano.radioMaximo(amplitud)
            for (s in 0..200) for (k in 0..44) {
                val f = TrazoAMano.radio(k * 6.2831855f / 44f, s, s * 0.37f, amplitud)
                assertTrue(f / tope <= 1f + 1e-5f)
            }
        }
    }
}
