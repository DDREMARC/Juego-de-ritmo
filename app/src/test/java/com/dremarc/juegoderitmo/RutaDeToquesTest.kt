package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val ANCHO = 1600f
private const val ALTO = 720f

private fun ruta(margenDerecho: Float = 0f, margenSuperior: Float = 0f, ancho: Float = ANCHO, alto: Float = ALTO) =
    RutaDeToques().also { it.configurarPanel(ancho, alto, margenDerecho, margenSuperior, 2f) }

class RutaDeToquesTest {
    @Test fun `un dedo a la izquierda mueve el jugador y uno a la derecha toca notas a la vez`() {
        val ruta = ruta()
        assertEquals(Zona.ARRASTRE, ruta.alTocar(0, 300f, 400f, ANCHO, ALTO, true))
        assertEquals(Zona.NOTA, ruta.alTocar(1, 1300f, 400f, ANCHO, ALTO, true))
        assertEquals(Zona.ARRASTRE, ruta.zonaDe(0))
        assertEquals(Zona.NOTA, ruta.zonaDe(1))
        assertTrue(ruta.hayDedoEnArrastre())
    }

    @Test fun `los carriles se reparten de izquierda a derecha`() {
        val ruta = ruta()
        val x = FloatArray(4) { RutaDeToques.centroDeCarril(it, ANCHO) }
        for (i in 0 until 4) {
            ruta.alTocar(i, x[i], 300f, ANCHO, ALTO, true)
            assertEquals(i, ruta.carrilDe(i))
        }
        for (i in 1 until 4) assertTrue(x[i] > x[i - 1])
    }

    @Test fun `sin notas activas esa zona tambien arrastra`() {
        assertEquals(Zona.ARRASTRE, ruta().alTocar(0, 1300f, 400f, ANCHO, ALTO, false))
    }

    @Test fun `los botones de musica estan arriba a la derecha junto al orbe y mandan sobre todo`() {
        val ruta = ruta()
        for (i in 0 until 3) {
            assertEquals(Zona.MUSICA, ruta.alTocar(0, ruta.xDelBoton(i), ruta.yDelBoton(), ANCHO, ALTO, true))
            assertEquals(i, ruta.botonDe(0))
        }
        assertTrue(ruta.xDelBoton(0) < ruta.xDelBoton(1) && ruta.xDelBoton(1) < ruta.xDelBoton(2))
        assertTrue(ruta.xDelBoton(2) < ruta.orbeX)
        assertTrue(ruta.yDelBoton() > ALTO * 0.8f && ruta.orbeX > ANCHO * 0.85f)
    }

    @Test fun `tocar el orbe o el panel no mueve al jugador ni cuenta como nota`() {
        val ruta = ruta()
        assertEquals(Zona.PANEL, ruta.alTocar(0, ruta.orbeX, ruta.orbeY, ANCHO, ALTO, true))
        assertFalse(ruta.hayDedoEnArrastre())
        assertEquals(Zona.PANEL, ruta.alTocar(1, ruta.panelIzquierda + 2f, ALTO - 3f, ANCHO, ALTO, true))
        assertFalse(ruta.hayDedoEnArrastre())
    }

    @Test fun `las notas quedan debajo del panel y no se pisan con el`() {
        val ruta = ruta()
        assertTrue(ruta.panelAbajo > ALTO * RutaDeToques.NOTAS_ARRIBA)
        assertEquals(Zona.NOTA, ruta.alTocar(0, 1300f, ALTO * RutaDeToques.NOTAS_ARRIBA - 4f, ANCHO, ALTO, true))
    }

    @Test fun `el panel respeta los margenes de la camara`() {
        val sin = ruta()
        val con = ruta(margenDerecho = 80f, margenSuperior = 60f)
        assertEquals(sin.orbeX - 80f, con.orbeX, 0.01f)
        assertEquals(sin.orbeY - 60f, con.orbeY, 0.01f)
        assertTrue(con.orbeX + con.orbeR <= ANCHO - 80f)
        assertTrue(con.orbeY + con.orbeR <= ALTO - 60f)
    }

    @Test fun `un dedo que empieza en un boton no arrastra aunque se deslice`() {
        val ruta = ruta()
        ruta.alTocar(0, ruta.xDelBoton(1), ruta.yDelBoton(), ANCHO, ALTO, false)
        assertFalse(ruta.hayDedoEnArrastre())
        assertEquals(Zona.MUSICA, ruta.zonaDe(0))
    }

    @Test fun `al soltar el dedo la zona queda libre y se puede reusar`() {
        val ruta = ruta()
        ruta.alTocar(2, 100f, 300f, ANCHO, ALTO, true)
        ruta.alSoltar(2)
        assertEquals(Zona.NINGUNA, ruta.zonaDe(2))
        assertFalse(ruta.hayDedoEnArrastre())
        assertEquals(Zona.NOTA, ruta.alTocar(2, 1300f, 300f, ANCHO, ALTO, true))
    }

    @Test fun `dedos fuera de rango se ignoran`() {
        val ruta = ruta()
        assertEquals(Zona.NINGUNA, ruta.alTocar(99, 100f, 100f, ANCHO, ALTO, true))
        assertEquals(Zona.NINGUNA, ruta.zonaDe(-1))
    }

    @Test fun `las zonas no se pisan en pantallas de otras proporciones`() {
        for ((a, h) in listOf(1280f to 720f, 2400f to 1080f, 960f to 540f)) {
            val r = ruta(ancho = a, alto = h)
            assertEquals(-1, r.botonDeMusica(a * 0.5f, h * 0.3f))
            assertEquals(-1, RutaDeToques.carrilDeNota(a * 0.3f, h * 0.5f, a, h))
            assertTrue(RutaDeToques.carrilDeNota(a * 0.8f, h * 0.5f, a, h) >= 0)
            assertEquals(-1, RutaDeToques.carrilDeNota(a * 0.9f, h * 0.02f, a, h))
            assertTrue(r.panelAbajo > h * RutaDeToques.NOTAS_ARRIBA)
        }
    }
}
