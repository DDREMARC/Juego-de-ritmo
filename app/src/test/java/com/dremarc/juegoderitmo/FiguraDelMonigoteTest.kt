package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FiguraDelMonigoteTest {
    @Test fun `la capa y la mochila tienen los mismos puntos y todos son finitos`() {
        assertEquals(FiguraDelMonigote.mochilaX.size, FiguraDelMonigote.capaX.size)
        for (i in FiguraDelMonigote.capaX.indices) {
            assertTrue(FiguraDelMonigote.capaX[i].isFinite() && FiguraDelMonigote.capaY[i].isFinite())
            assertTrue(FiguraDelMonigote.mochilaX[i].isFinite() && FiguraDelMonigote.mochilaY[i].isFinite())
        }
    }

    @Test fun `la mochila cerrada queda detras del pecho y la capa se abre hasta -47`() {
        assertTrue(FiguraDelMonigote.mochilaX.all { it <= 0f && it >= -18.5f })
        assertTrue(FiguraDelMonigote.capaX.min() < -44f)
        assertTrue(FiguraDelMonigote.capaX.max() <= 0f)
    }

    @Test fun `mezclar en los extremos da exactamente cada forma`() {
        val n = FiguraDelMonigote.PUNTOS_DE_LA_CAPA
        val d = FloatArray(n)
        FiguraDelMonigote.mezclar(0f, FiguraDelMonigote.mochilaX, FiguraDelMonigote.capaX, d, n)
        for (i in 0 until n) assertEquals(FiguraDelMonigote.mochilaX[i], d[i], 0f)
        FiguraDelMonigote.mezclar(1f, FiguraDelMonigote.mochilaX, FiguraDelMonigote.capaX, d, n)
        for (i in 0 until n) assertEquals(FiguraDelMonigote.capaX[i], d[i], 1e-4f)
    }

    @Test fun `la apertura sube mientras planea y baja al correr sin salirse de cero a uno`() {
        var a = 0f
        var anterior = 0f
        repeat(30) {
            a = FiguraDelMonigote.avanzarApertura(a, true, 0.016f)
            assertTrue(a >= anterior && a <= 1f)
            anterior = a
        }
        assertEquals(1f, a, 0f)
        repeat(60) {
            a = FiguraDelMonigote.avanzarApertura(a, false, 0.016f)
            assertTrue(a <= anterior && a >= 0f)
            anterior = a
        }
        assertEquals(0f, a, 0f)
    }

    @Test fun `abrir tarda menos que cerrar`() {
        assertTrue(FiguraDelMonigote.SEGUNDOS_DE_APERTURA < FiguraDelMonigote.SEGUNDOS_DE_CIERRE)
    }

    @Test fun `el suavizado es monotono y fija los extremos`() {
        var anterior = -1f
        for (i in 0..20) {
            val v = FiguraDelMonigote.suavizado(i / 20f)
            assertTrue(v >= anterior)
            anterior = v
        }
        assertEquals(0f, FiguraDelMonigote.suavizado(-3f), 0f)
        assertEquals(1f, FiguraDelMonigote.suavizado(3f), 0f)
    }

    @Test fun `los miembros empiezan y acaban donde dice la ficha`() {
        val x = FloatArray(FiguraDelMonigote.MUESTRAS_DE_MIEMBRO)
        val y = FloatArray(FiguraDelMonigote.MUESTRAS_DE_MIEMBRO)
        val ultimo = FiguraDelMonigote.MUESTRAS_DE_MIEMBRO - 1
        FiguraDelMonigote.mezclarMiembro(0f, FiguraDelMonigote.PIERNA_A, 0f, x, y)
        assertEquals(-1f, x[0], 1e-4f)
        assertEquals(9f, y[0], 1e-4f)
        assertEquals(4f, x[ultimo], 1e-4f)
        assertEquals(23f, y[ultimo], 1e-4f)
        FiguraDelMonigote.mezclarMiembro(1f, FiguraDelMonigote.BRAZO_A, 0f, x, y)
        assertEquals(19f, x[ultimo], 1e-4f)
        assertEquals(-13f, y[ultimo], 1e-4f)
    }

    @Test fun `el balanceo mueve el pie pero no la cadera y se apaga al planear`() {
        val x = FloatArray(FiguraDelMonigote.MUESTRAS_DE_MIEMBRO)
        val y = FloatArray(FiguraDelMonigote.MUESTRAS_DE_MIEMBRO)
        val ultimo = FiguraDelMonigote.MUESTRAS_DE_MIEMBRO - 1
        FiguraDelMonigote.mezclarMiembro(0f, FiguraDelMonigote.PIERNA_B, 1f, x, y)
        assertEquals(-1f, x[0], 1e-4f)
        assertEquals(-15f + 5f, x[ultimo], 1e-4f)
        FiguraDelMonigote.mezclarMiembro(1f, FiguraDelMonigote.PIERNA_B, 1f, x, y)
        assertEquals(-18f, x[ultimo], 1e-4f)
    }

    @Test fun `la cabeza es una elipse de 9 y medio por 8 y medio`() {
        assertEquals(10.5f, FiguraDelMonigote.cabezaX.max(), 1e-3f)
        assertEquals(-27.5f, FiguraDelMonigote.cabezaY.min(), 1e-3f)
    }

    @Test fun `el ultimo punto de cada curva suave es el punto dado`() {
        val par = FiguraDelMonigote.suavizarAbierta(floatArrayOf(0f, 0f, 5f, 5f, 10f, 0f), 6)
        assertEquals(13, par.first.size)
        assertEquals(10f, par.first.last(), 0f)
        assertEquals(5f, par.first[6], 1e-4f)
    }
}
