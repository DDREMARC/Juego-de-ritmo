package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO = 1f / 60f

class LatidoTest {
    @Test fun `el silencio no tiene fuerza`() {
        assertEquals(0f, calcularFuerza(IntArray(1024)), 0f)
        assertEquals(0f, calcularFuerza(IntArray(0)), 0f)
    }

    @Test fun `los negativos cuentan igual que los positivos`() {
        assertEquals(50f, calcularFuerza(intArrayOf(50, -50, 50, -50)), 0.001f)
        assertEquals(128f, calcularFuerza(IntArray(1024) { -128 }), 0.001f)
    }

    @Test fun `crece rapido y se encoge despacio`() {
        val latido = Latido()
        repeat(4) { latido.avanzar(80f, CUADRO) }
        val arriba = latido.valor
        assertTrue("debe estar casi lleno, fue $arriba", arriba > 0.9f)
        repeat(4) { latido.avanzar(0f, CUADRO) }
        assertTrue("no debe caer de golpe, fue ${latido.valor}", latido.valor > 0.6f)
        repeat(120) { latido.avanzar(0f, CUADRO) }
        assertTrue("al final vuelve a cero, fue ${latido.valor}", latido.valor < 0.01f)
    }

    @Test fun `una cancion suave tambien llena el circulo`() {
        val latido = Latido()
        repeat(30) { latido.avanzar(100f, CUADRO) }
        repeat(60 * 40) { latido.avanzar(8f, CUADRO) }
        assertTrue("fue ${latido.valor}", latido.valor > 0.95f)
    }

    @Test fun `un ruidito casi mudo no parece un golpe`() {
        val latido = Latido()
        repeat(60) { latido.avanzar(0.2f, CUADRO) }
        assertTrue("fue ${latido.valor}", latido.valor < 0.15f)
    }

    @Test fun `se ve igual a 60 y a 120 cuadros por segundo`() {
        val lento = Latido()
        val veloz = Latido()
        lento.avanzar(50f, 0.5f); veloz.avanzar(50f, 0.5f)
        repeat(12) { lento.avanzar(0f, 1f / 60f) }
        repeat(24) { veloz.avanzar(0f, 1f / 120f) }
        assertEquals(lento.valor, veloz.valor, 0.001f)
    }
}
