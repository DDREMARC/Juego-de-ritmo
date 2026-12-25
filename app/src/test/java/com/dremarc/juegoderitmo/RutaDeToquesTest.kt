package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val ANCHO = 1600f
private const val ALTO = 720f

class RutaDeToquesTest {
    @Test fun `un dedo a la izquierda mueve el orbe y uno a la derecha toca notas a la vez`() {
        val ruta = RutaDeToques()
        assertEquals(Zona.ARRASTRE, ruta.alTocar(0, 300f, 400f, ANCHO, ALTO, true))
        assertEquals(Zona.NOTA, ruta.alTocar(1, 1300f, 400f, ANCHO, ALTO, true))
        assertEquals(Zona.ARRASTRE, ruta.zonaDe(0))
        assertEquals(Zona.NOTA, ruta.zonaDe(1))
        assertTrue(ruta.hayDedoEnArrastre())
    }

    @Test fun `los carriles se reparten de izquierda a derecha`() {
        val ruta = RutaDeToques()
        val x = FloatArray(4) { RutaDeToques.centroDeCarril(it, ANCHO) }
        for (i in 0 until 4) {
            ruta.alTocar(i, x[i], 300f, ANCHO, ALTO, true)
            assertEquals(i, ruta.carrilDe(i))
        }
        for (i in 1 until 4) assertTrue(x[i] > x[i - 1])
    }

    @Test fun `sin notas activas esa zona tambien arrastra`() {
        val ruta = RutaDeToques()
        assertEquals(Zona.ARRASTRE, ruta.alTocar(0, 1300f, 400f, ANCHO, ALTO, false))
    }

    @Test fun `la botonera de musica queda abajo a la derecha y manda sobre las notas`() {
        val ruta = RutaDeToques()
        val centro = FloatArray(2)
        for (i in 0 until 3) {
            RutaDeToques.centroDeBoton(i, ANCHO, ALTO, centro)
            assertEquals(Zona.MUSICA, ruta.alTocar(0, centro[0], centro[1], ANCHO, ALTO, true))
            assertEquals(i, ruta.botonDe(0))
        }
        assertEquals(Zona.NOTA, ruta.alTocar(0, 1300f, ALTO * 0.3f, ANCHO, ALTO, true))
    }

    @Test fun `un dedo que empieza en un boton no arrastra aunque se deslice`() {
        val ruta = RutaDeToques()
        val centro = FloatArray(2)
        RutaDeToques.centroDeBoton(1, ANCHO, ALTO, centro)
        ruta.alTocar(0, centro[0], centro[1], ANCHO, ALTO, false)
        assertFalse(ruta.hayDedoEnArrastre())
        assertEquals(Zona.MUSICA, ruta.zonaDe(0))
    }

    @Test fun `al soltar el dedo la zona queda libre y se puede reusar`() {
        val ruta = RutaDeToques()
        ruta.alTocar(2, 100f, 300f, ANCHO, ALTO, true)
        ruta.alSoltar(2)
        assertEquals(Zona.NINGUNA, ruta.zonaDe(2))
        assertFalse(ruta.hayDedoEnArrastre())
        assertEquals(Zona.NOTA, ruta.alTocar(2, 1300f, 300f, ANCHO, ALTO, true))
    }

    @Test fun `dedos fuera de rango se ignoran`() {
        val ruta = RutaDeToques()
        assertEquals(Zona.NINGUNA, ruta.alTocar(99, 100f, 100f, ANCHO, ALTO, true))
        assertEquals(Zona.NINGUNA, ruta.zonaDe(-1))
    }

    @Test fun `las zonas no se pisan en pantallas de otras proporciones`() {
        for ((a, h) in listOf(1280f to 720f, 2400f to 1080f, 960f to 540f)) {
            assertEquals(-1, RutaDeToques.botonDeMusica(a * 0.5f, h * 0.3f, a, h))
            assertEquals(-1, RutaDeToques.carrilDeNota(a * 0.3f, h * 0.5f, a, h))
            assertTrue(RutaDeToques.carrilDeNota(a * 0.8f, h * 0.5f, a, h) >= 0)
            assertEquals(-1, RutaDeToques.carrilDeNota(a * 0.9f, h * 0.02f, a, h))
        }
    }
}
