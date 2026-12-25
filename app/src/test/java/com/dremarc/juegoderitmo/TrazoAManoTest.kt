package com.dremarc.juegoderitmo

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrazoAManoTest {
    @Test fun `es siempre igual para la misma semilla`() {
        for (angulo in listOf(0f, 1f, 3f, 6f)) {
            assertEquals(TrazoAMano.radio(angulo, 7), TrazoAMano.radio(angulo, 7), 0f)
            assertEquals(TrazoAMano.ondulacion(angulo, 9), TrazoAMano.ondulacion(angulo, 9), 0f)
        }
    }

    @Test fun `cada elemento tiene su propio temblor`() {
        var distintos = 0
        for (semilla in 1..10) {
            if (abs(TrazoAMano.radio(1f, semilla) - TrazoAMano.radio(1f, semilla + 100)) > 0.005f) distintos++
        }
        assertTrue("distintos $distintos", distintos >= 8)
    }

    @Test fun `el temblor es chico y no deforma el boton`() {
        for (semilla in 0..50) {
            var a = 0f
            while (a < 6.5f) {
                val r = TrazoAMano.radio(a, semilla)
                assertTrue("r=$r", r in 0.9f..1.1f)
                a += 0.1f
            }
        }
    }

    @Test fun `el trazo se pasa un poco al cerrar como lapiz sobre papel`() {
        for (semilla in 0..20) {
            val inicio = TrazoAMano.radio(0f, semilla) * TrazoAMano.cierre(0f)
            val fin = TrazoAMano.radio(6.2831855f + TrazoAMano.SOLAPE_EN_RADIANES, semilla) * TrazoAMano.cierre(1f)
            assertTrue("semilla $semilla", abs(inicio - fin) > 0.02f)
        }
        assertTrue(TrazoAMano.SOLAPE_EN_RADIANES > 0.2f)
    }

    @Test fun `la linea ondulada queda acotada`() {
        for (semilla in 0..20) {
            var x = 0f
            while (x < 5f) {
                assertTrue(TrazoAMano.ondulacion(x, semilla) in -1f..1f)
                x += 0.05f
            }
        }
    }
}
