package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ParticulasTest {
    @Test fun `nacen en el punto y se alejan`() {
        val p = Particulas()
        p.emitir(10, 5f, 7f, 100f)
        assertEquals(10, p.cantidad)
        for (i in 0 until p.cantidad) {
            assertEquals(5f, p.x(i), 0f)
            assertEquals(1f, p.vida(i), 0f)
        }
        p.avanzar(0.1f)
        assertTrue((0 until p.cantidad).any { p.x(it) != 5f || p.y(it) != 7f })
    }

    @Test fun `mueren con el tiempo`() {
        val p = Particulas()
        p.emitir(50, 0f, 0f, 100f, segundosDeVida = 0.5f)
        repeat(60) { p.avanzar(1f / 60f) }
        assertEquals(0, p.cantidad)
    }

    @Test fun `la vida baja de 1 a 0`() {
        val p = Particulas()
        p.emitir(5, 0f, 0f, 100f, segundosDeVida = 1f)
        p.avanzar(0.3f)
        for (i in 0 until p.cantidad) assertTrue(p.vida(i) < 1f && p.vida(i) > 0f)
    }

    @Test fun `no pasan de su capacidad`() {
        val p = Particulas(capacidad = 20)
        repeat(10) { p.emitir(10, 0f, 0f, 50f) }
        assertEquals(20, p.cantidad)
    }

    @Test fun `el hueco de una particula muerta se llena sin saltarse ninguna`() {
        val p = Particulas()
        p.emitir(5, 0f, 0f, 10f, segundosDeVida = 0.2f)
        p.emitir(5, 0f, 0f, 10f, segundosDeVida = 5f)
        p.avanzar(0.5f)
        assertEquals(5, p.cantidad)
    }
}
