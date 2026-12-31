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
    @Test fun `con un dedo arrastrando otro dedo toca notas en cualquier parte de la pista`() {
        val ruta = ruta()
        assertEquals(Zona.ARRASTRE, ruta.alTocar(0, 300f, 600f, ANCHO, ALTO, true))
        assertEquals(Zona.NOTA, ruta.alTocar(1, 1000f, 500f, ANCHO, ALTO, true))
        assertEquals(Zona.ARRASTRE, ruta.zonaDe(0))
        assertEquals(Zona.NOTA, ruta.zonaDe(1))
        assertTrue(ruta.hayDedoEnArrastre())
    }

    @Test fun `un dedo solo toca notas en la banda cercana y arrastra arriba de ella`() {
        val ruta = ruta()
        val x = RutaDeToques.centroDeCarril(1, ANCHO, 3)
        val y = RutaDeToques.yCentroDeTecla(ALTO)
        assertEquals(Zona.NOTA, ruta.alTocar(0, x, y, ANCHO, ALTO, true, 3))
        assertEquals(Zona.ARRASTRE, ruta.alTocar(1, x, ALTO * 0.6f, ANCHO, ALTO, true, 3))
    }

    @Test fun `los carriles se reparten de izquierda a derecha`() {
        val ruta = ruta()
        val x = FloatArray(4) { RutaDeToques.centroDeCarril(it, ANCHO) }
        for (i in 0 until 4) {
            ruta.alTocar(i, x[i], 100f, ANCHO, ALTO, true)
            assertEquals(i, ruta.carrilDe(i))
        }
        for (i in 1 until 4) assertTrue(x[i] > x[i - 1])
    }

    @Test fun `sin notas activas esa zona tambien arrastra`() {
        assertEquals(Zona.ARRASTRE, ruta().alTocar(0, 1300f, 100f, ANCHO, ALTO, false))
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

    @Test fun `la banda de notas queda debajo del panel y no se pisan`() {
        val ruta = ruta()
        assertTrue(ruta.panelAbajo > ALTO * RutaDeToques.BANDA_DE_NOTAS)
        assertEquals(Zona.NOTA, ruta.alTocar(0, RutaDeToques.centroDeCarril(2, ANCHO, 3), RutaDeToques.yCentroDeTecla(ALTO), ANCHO, ALTO, true, 3))
    }

    @Test fun `la tecla es un rombo y el toque lo respeta con margen`() {
        for (carril in 0 until 3) {
            val cx = RutaDeToques.centroDeCarril(carril, ANCHO, 3)
            val cy = RutaDeToques.yCentroDeTecla(ALTO)
            val rx = RutaDeToques.mediaAnchoDeTecla(ANCHO, 3)
            val ry = RutaDeToques.mediaAltoDeTecla(ALTO)
            val inc = RutaDeToques.inclinacionDeTecla(cx, ANCHO, ALTO)
            assertEquals(carril, RutaDeToques.carrilDeNota(cx, cy, ANCHO, ALTO, false, 3))
            assertEquals(carril, RutaDeToques.carrilDeNota(cx + rx, cy, ANCHO, ALTO, false, 3))
            assertEquals(carril, RutaDeToques.carrilDeNota(cx - inc * ry, cy - ry, ANCHO, ALTO, false, 3))
            assertEquals(carril, RutaDeToques.carrilDeNota(cx + inc * ry * 0.49f - rx * 0.49f, cy + ry * 0.49f, ANCHO, ALTO, false, 3))
            assertEquals(carril, RutaDeToques.carrilDeNota(cx + inc * ry * 0.9f, cy + ry * 0.9f, ANCHO, ALTO, false, 3))
            assertEquals(carril, RutaDeToques.carrilDeNota(cx, 1f, ANCHO, ALTO, false, 3))
            assertEquals(carril, RutaDeToques.carrilDeNota(cx + rx * 0.9f, ALTO * RutaDeToques.BANDA_DE_NOTAS, ANCHO, ALTO, false, 3))
            assertEquals(-1, RutaDeToques.carrilDeNota(cx, ALTO * RutaDeToques.BANDA_DE_NOTAS + 2f, ANCHO, ALTO, false, 3))
            assertEquals(-1, RutaDeToques.carrilDeNota(cx + rx * 3f, ALTO * 0.6f, ANCHO, ALTO, false, 3))
            assertEquals(carril, RutaDeToques.carrilDeNota(cx + rx * 0.9f, cy + ry * 0.9f, ANCHO, ALTO, true, 3))
        }
    }

    @Test fun `los rombos no se solapan ni se salen de su carril`() {
        val rx = RutaDeToques.mediaAnchoDeTecla(ANCHO, 3)
        val paso = RutaDeToques.centroDeCarril(1, ANCHO, 3) - RutaDeToques.centroDeCarril(0, ANCHO, 3)
        assertTrue(rx * 2f < paso)
        assertTrue(RutaDeToques.yCentroDeTecla(ALTO) + RutaDeToques.mediaAltoDeTecla(ALTO) * RutaDeToques.MARGEN_DE_TECLA < ALTO * RutaDeToques.BANDA_DE_NOTAS + ALTO * 0.02f)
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
        ruta.alTocar(2, 100f, 100f, ANCHO, ALTO, true)
        ruta.alSoltar(2)
        assertEquals(Zona.NINGUNA, ruta.zonaDe(2))
        assertFalse(ruta.hayDedoEnArrastre())
        assertEquals(Zona.NOTA, ruta.alTocar(2, 1300f, 100f, ANCHO, ALTO, true))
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
            assertEquals(-1, RutaDeToques.carrilDeNota(a * 0.3f, h * 0.5f, a, h, false))
            assertTrue(RutaDeToques.carrilDeNota(a * 0.8f, h * 0.5f, a, h, true) >= 0)
            assertTrue(RutaDeToques.carrilDeNota(RutaDeToques.centroDeCarril(3, a), RutaDeToques.yCentroDeTecla(h), a, h, false) >= 0)
            assertEquals(-1, RutaDeToques.carrilDeNota(a * 0.01f, h * 0.1f, a, h, true))
            assertTrue(r.panelAbajo > h * RutaDeToques.BANDA_DE_NOTAS)
        }
    }

    @Test fun `con dos carriles la pista se parte en mitades`() {
        val ruta = ruta()
        val izquierda = RutaDeToques.centroDeCarril(0, ANCHO, 2)
        val derecha = RutaDeToques.centroDeCarril(1, ANCHO, 2)
        ruta.alTocar(0, izquierda, 100f, ANCHO, ALTO, true, 2)
        ruta.alTocar(1, derecha, 100f, ANCHO, ALTO, true, 2)
        assertEquals(0, ruta.carrilDe(0))
        assertEquals(1, ruta.carrilDe(1))
    }
}
