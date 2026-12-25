package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RastroDeVozTest {
    @Test fun `interpola entre muestras enlazadas y no hay nada donde no hay rastro`() {
        val r = RastroDeVoz()
        r.agregar(0.2f, 0.2f, false)
        r.agregar(0.4f, 0.6f, true)
        assertEquals(0.4f, r.yEn(0.3f), 1e-4f)
        assertTrue(r.yEn(0.5f).isNaN())
        assertTrue(r.yEn(0.1f).isNaN())
    }

    @Test fun `un hueco entre dos tramos no se une`() {
        val r = RastroDeVoz()
        r.agregar(0.1f, 0.3f, false)
        r.agregar(0.2f, 0.3f, true)
        r.agregar(0.5f, 0.8f, false)
        r.agregar(0.6f, 0.8f, true)
        assertTrue(r.yEn(0.35f).isNaN())
        assertEquals(0.8f, r.yEn(0.55f), 1e-4f)
    }

    @Test fun `el rastro se desplaza y los puntos viejos salen`() {
        val r = RastroDeVoz(8)
        for (i in 0 until 20) r.agregar(1f + i * 0.02f, 0.5f, true)
        assertTrue(r.cantidad <= 8)
        repeat(100) { r.mover(0.05f) }
        assertTrue(r.cantidad <= 1)
    }
}
