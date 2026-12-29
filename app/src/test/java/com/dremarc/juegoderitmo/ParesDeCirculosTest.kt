package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParesDeCirculosTest {
    private val pasos = 21

    private fun paraTodos(accion: (Float, Float, Float) -> Unit) {
        for (a in 0 until pasos) for (b in 0 until pasos) {
            val extension = ParesDeCirculos.extension(a / (pasos - 1f))
            val centro = ParesDeCirculos.centro(b / (pasos - 1f), extension)
            accion(extension, centro, a / (pasos - 1f))
        }
    }

    @Test fun `el monigote en el suelo siempre pasa por debajo`() {
        paraTodos { extension, centro, _ ->
            assertFalse("ext $extension c $centro", ParesDeCirculos.toca(centro, extension, Monigote.SUELO_Y, false))
        }
    }

    @Test fun `el monigote en el techo siempre pasa por arriba`() {
        paraTodos { extension, centro, _ ->
            assertFalse("ext $extension c $centro", ParesDeCirculos.toca(centro, extension, Monigote.TECHO_Y, true))
        }
    }

    @Test fun `queda hueco suficiente con margen para el cuerpo en las dos gravedades`() {
        paraTodos { extension, centro, _ ->
            val huecoAbajo = ParesDeCirculos.yInferior(centro, extension) - Monigote.SUELO_Y
            val huecoArriba = Monigote.TECHO_Y - ParesDeCirculos.ySuperior(centro, extension)
            assertTrue(huecoAbajo >= ParesDeCirculos.LARGO_DEL_CUERPO + ParesDeCirculos.MARGEN - 1e-4f)
            assertTrue(huecoArriba >= ParesDeCirculos.LARGO_DEL_CUERPO + ParesDeCirculos.MARGEN - 1e-4f)
        }
    }

    @Test fun `el hueco de margen cubre el latido de los circulos`() {
        assertTrue(ParesDeCirculos.MARGEN > ParesDeCirculos.RADIO * 0.22f * 2f)
    }

    @Test fun `un salto sencillo desde el suelo choca con el par si coincide`() {
        val extension = ParesDeCirculos.EXTENSION_MINIMA
        val centro = ParesDeCirculos.centro(0.5f, extension)
        assertTrue(ParesDeCirculos.toca(centro, extension, centro - 0.02f, false))
        assertTrue(ParesDeCirculos.toca(centro, extension, centro + 0.02f, true))
        assertFalse(ParesDeCirculos.toca(centro, extension, ParesDeCirculos.ySuperior(centro, extension) + 0.001f, false))
    }

    @Test fun `la extension y el centro se mantienen en rango`() {
        paraTodos { extension, centro, _ ->
            assertTrue(extension in ParesDeCirculos.EXTENSION_MINIMA..ParesDeCirculos.EXTENSION_MAXIMA)
            assertTrue(ParesDeCirculos.yInferior(centro, extension) >= ParesDeCirculos.SUELO_LIBRE - 1e-4f)
            assertTrue(ParesDeCirculos.ySuperior(centro, extension) <= ParesDeCirculos.TECHO_LIBRE + 1e-4f)
        }
    }

    @Test fun `los circulos quedan dentro de la banda y unidos por la linea`() {
        val extension = 0.2f
        val centro = 0.5f
        val bajo = ParesDeCirculos.yDelCirculoInferior(centro, extension)
        val alto = ParesDeCirculos.yDelCirculoSuperior(centro, extension)
        assertEquals(ParesDeCirculos.yInferior(centro, extension) + ParesDeCirculos.RADIO, bajo, 1e-6f)
        assertEquals(ParesDeCirculos.ySuperior(centro, extension) - ParesDeCirculos.RADIO, alto, 1e-6f)
        assertTrue(alto > bajo)
    }

    @Test fun `valores fuera de 0 a 1 se recortan`() {
        assertEquals(ParesDeCirculos.EXTENSION_MINIMA, ParesDeCirculos.extension(-3f), 1e-6f)
        assertEquals(ParesDeCirculos.EXTENSION_MAXIMA, ParesDeCirculos.extension(9f), 1e-6f)
    }
}
