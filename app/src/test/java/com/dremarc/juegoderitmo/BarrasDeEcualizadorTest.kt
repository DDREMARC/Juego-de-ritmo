package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BarrasDeEcualizadorTest {
    private fun correr(b: BarrasDeEcualizador, segundos: Float, niveles: FloatArray, espectro: FloatArray? = null) {
        var t = 0f
        while (t < segundos) {
            b.avanzar(1f / 60f, niveles, espectro, espectro?.size ?: 0)
            t += 1f / 60f
        }
    }

    @Test
    fun centroEsLaMasAlta() {
        val b = BarrasDeEcualizador(15)
        correr(b, 1f, floatArrayOf(1f, 1f, 1f))
        for (i in 0 until 7) assertTrue(b.altura(i) < b.altura(i + 1))
        for (i in 7 until 14) assertTrue(b.altura(i) > b.altura(i + 1))
        assertEquals(1f, b.altura(7), 0.02f)
        assertTrue(b.altura(0) < 0.4f)
    }

    @Test
    fun subeRapidoYBajaDespacio() {
        val b = BarrasDeEcualizador(15)
        correr(b, 0.15f, floatArrayOf(1f, 1f, 1f))
        val alto = b.altura(7)
        assertTrue(alto > 0.9f)
        correr(b, 0.15f, floatArrayOf(0f, 0f, 0f))
        assertTrue(b.altura(7) > 0.4f)
        assertTrue(b.altura(7) < alto)
        correr(b, 2f, floatArrayOf(0f, 0f, 0f))
        assertTrue(b.altura(7) < 0.02f)
    }

    @Test
    fun cadaBandaMueveSuLado() {
        val b = BarrasDeEcualizador(15)
        correr(b, 1f, floatArrayOf(1f, 0f, 0f))
        assertTrue(b.altura(2) > b.altura(12) + 0.2f)
        b.reiniciar()
        correr(b, 1f, floatArrayOf(0f, 0f, 1f))
        assertTrue(b.altura(12) > b.altura(2) + 0.2f)
    }

    @Test
    fun espectroAporta() {
        val b = BarrasDeEcualizador(15)
        val e = floatArrayOf(1f, 1f, 1f, 0f, 0f, 0f, 0f, 0f)
        correr(b, 1f, floatArrayOf(0f, 0f, 0f), e)
        assertTrue(b.altura(2) > b.altura(12))
    }

    @Test
    fun enSilencioTodasSeVuelvenUnPunto() {
        val b = BarrasDeEcualizador(15)
        correr(b, 0.5f, floatArrayOf(1f, 1f, 1f))
        assertTrue(!b.esPunto(7))
        correr(b, 4f, floatArrayOf(0f, 0f, 0f))
        for (i in 0 until 15) {
            assertTrue(b.esPunto(i))
            assertEquals(0f, BarrasDeEcualizador.mitadDeBarra(b.altura(i), 20f), 0f)
        }
    }

    @Test
    fun ruidoBajoNoLevantaBarras() {
        val b = BarrasDeEcualizador(15)
        correr(b, 1f, floatArrayOf(0.06f, 0.06f, 0.06f))
        for (i in 0 until 15) assertTrue(b.esPunto(i))
    }

    @Test
    fun unGolpeSaltaClaroEnPocosCuadros() {
        val b = BarrasDeEcualizador(15)
        correr(b, 0.1f, floatArrayOf(1f, 1f, 1f))
        assertTrue(BarrasDeEcualizador.mitadDeBarra(b.altura(7), 20f) > 17f)
        assertEquals(0f, BarrasDeEcualizador.mitadDeBarra(0.01f, 20f), 0f)
        assertEquals(20f, BarrasDeEcualizador.mitadDeBarra(1.5f, 20f), 0f)
    }
}
