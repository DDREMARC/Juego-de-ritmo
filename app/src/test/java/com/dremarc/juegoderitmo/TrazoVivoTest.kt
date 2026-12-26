package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrazoVivoTest {
    @Test
    fun senoRapidoSeAcercaAlReal() {
        var x = -20f
        while (x < 20f) {
            assertEquals(sin(x), TrazoAMano.senoRapido(x), 0.0001f)
            x += 0.0137f
        }
    }

    @Test
    fun ondulacionAcotadaYDeterminista() {
        for (semilla in 0 until 300) {
            var t = 0f
            while (t < 10f) {
                val v = TrazoAMano.ondulacion(semilla * 0.37f, semilla, t)
                assertTrue(v in -1.001f..1.001f)
                assertEquals(v, TrazoAMano.ondulacion(semilla * 0.37f, semilla, t), 0f)
                t += 0.173f
            }
        }
    }

    @Test
    fun radioAcotadoYContinuo() {
        for (cuadros in intArrayOf(60, 120)) {
            val dt = 1f / cuadros
            var maxPaso = 0f
            for (semilla in 0 until 100) {
                var anterior = TrazoAMano.radio(1.3f, semilla, 0f, 1.6f)
                var t = dt
                while (t < 5f) {
                    val v = TrazoAMano.radio(1.3f, semilla, t, 1.6f)
                    assertTrue(v in 0.9f..1.1f)
                    maxPaso = maxOf(maxPaso, abs(v - anterior))
                    anterior = v
                    t += dt
                }
            }
            assertTrue("paso $maxPaso a $cuadros", maxPaso < 0.006f / (cuadros / 60f) + 0.0005f)
        }
    }

    @Test
    fun ondulacionContinuaEntreCuadros() {
        for (cuadros in intArrayOf(60, 120)) {
            val dt = 1f / cuadros
            var maxPaso = 0f
            for (semilla in 0 until 100) {
                var anterior = TrazoAMano.ondulacion(2.2f, semilla, 0f)
                var t = dt
                while (t < 5f) {
                    val v = TrazoAMano.ondulacion(2.2f, semilla, t)
                    maxPaso = maxOf(maxPaso, abs(v - anterior))
                    anterior = v
                    t += dt
                }
            }
            assertTrue("paso $maxPaso a $cuadros", maxPaso < 0.14f / (cuadros / 60f) + 0.02f)
        }
    }

    @Test
    fun respiracionYBalanceoPequenos() {
        var t = 0f
        while (t < 20f) {
            for (s in 0 until 50) {
                assertTrue(abs(TrazoAMano.respiracion(t, s, 0.025f) - 1f) <= 0.0251f)
                assertTrue(abs(TrazoAMano.balanceo(t, s, 0.03f)) <= 0.0301f)
            }
            t += 0.05f
        }
    }

    @Test
    fun costoBajo() {
        var acum = 0f
        for (i in 0 until 20000) {
            acum += TrazoAMano.ondulacion(i * 0.1f, i, i * 0.016f)
            acum += TrazoAMano.radio(i * 0.1f, i, i * 0.016f, 1f)
        }
        val inicio = System.nanoTime()
        for (i in 0 until 100000) {
            acum += TrazoAMano.ondulacion(i * 0.1f, i and 255, i * 0.016f)
            acum += TrazoAMano.radio(i * 0.1f, i and 255, i * 0.016f, 1f)
        }
        val ms = (System.nanoTime() - inicio) / 1e6
        assertTrue("ms $ms $acum", ms < 150.0)
    }
}
