package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PistaRectaTest {
    @Test
    fun laProyeccionRectaParteDelPuntoDeFuga() {
        assertEquals(1200f, PistaRecta.xEnY(480f, 60f), 1e-3f)
        assertEquals(480f, PistaRecta.xEnY(480f, 890f), 1e-3f)
        assertEquals(1920f, PistaRecta.xEnY(1920f, 890f), 1e-3f)
        assertEquals(1200f, PistaRecta.xEnY(1200f, 500f), 1e-3f)
    }

    @Test
    fun xEnYSigueLaFormulaDelDiseno() {
        for (xb in floatArrayOf(345f, 480f, 915f, 1485f, 1920f, 2055f)) {
            for (y in floatArrayOf(235f, 400f, 650f, 890f)) {
                assertEquals(1200f + (xb - 1200f) * (y - 60f) / 830f, PistaRecta.xEnY(xb, y), 1e-3f)
            }
        }
    }

    @Test
    fun elHorizonteEstaEnLaEscalaCorrecta() {
        assertEquals(175f / 830f, PistaRecta.escalaEnY(235f), 1e-6f)
        assertEquals(1f, PistaRecta.escalaEnY(890f), 1e-6f)
        assertEquals(0f, PistaRecta.escalaEnY(60f), 1e-6f)
        assertEquals(235f, PistaRecta.yDeProfundidad(1f), 1e-3f)
        assertEquals(890f, PistaRecta.yDeProfundidad(0f), 1e-3f)
    }

    @Test
    fun posicionesDeLasTeclas() {
        assertEquals(480f, PistaRecta.centroDeTecla(0, false), 0f)
        assertEquals(1200f, PistaRecta.centroDeTecla(1, false), 0f)
        assertEquals(1920f, PistaRecta.centroDeTecla(2, false), 0f)
        assertEquals(345f, PistaRecta.centroDeTecla(0, true), 0f)
        assertEquals(915f, PistaRecta.centroDeTecla(1, true), 0f)
        assertEquals(1485f, PistaRecta.centroDeTecla(2, true), 0f)
        assertEquals(2055f, PistaRecta.centroDeTecla(3, true), 0f)
    }

    @Test
    fun lasTeclasSonSimetricasYNoSeSolapan() {
        for (cuatro in booleanArrayOf(false, true)) {
            val n = if (cuatro) 4 else 3
            for (i in 0 until n) {
                assertEquals(2400f - PistaRecta.centroDeTecla(n - 1 - i, cuatro), PistaRecta.centroDeTecla(i, cuatro), 1e-3f)
            }
            for (i in 1 until n) {
                val hueco = PistaRecta.centroDeTecla(i, cuatro) - PistaRecta.centroDeTecla(i - 1, cuatro)
                assertEquals(PistaRecta.separacion(cuatro), hueco, 1e-3f)
                assertTrue(hueco > 2f * (PistaRecta.MEDIO_ANCHO_TECLA + PistaRecta.CARRIL_MAS_ANCHO / 2f))
            }
        }
    }

    @Test
    fun elCarrilEsUnRomboCerradoEnUnPuntoPorAmbosExtremos() {
        val c = FloatArray(8)
        PistaRecta.esquinasDelCarril(480f, c)
        assertEquals(PistaRecta.xEnY(480f, 235f), c[0], 1e-3f)
        assertEquals(235f, c[1], 0f)
        assertEquals(480f - 232f, c[2], 1e-3f)
        assertEquals(890f, c[3], 0f)
        assertEquals(480f, c[4], 1e-3f)
        assertEquals(890f + 98f, c[5], 1e-3f)
        assertEquals(480f + 232f, c[6], 1e-3f)
        assertEquals(890f, c[7], 0f)
    }

    @Test
    fun elCarrilEsMasGrandeQueLaTeclaEnLoQueDiceElDiseno() {
        val c = FloatArray(8)
        PistaRecta.esquinasDelCarril(1200f, c)
        val anchoDelCarril = c[6] - c[2]
        assertEquals(2f * PistaRecta.MEDIO_ANCHO_TECLA + PistaRecta.CARRIL_MAS_ANCHO, anchoDelCarril, 1e-3f)
        val altoDelCarril = (c[5] - 890f) * 2f
        assertEquals(2f * PistaRecta.MEDIO_ALTO_TECLA + PistaRecta.CARRIL_MAS_ALTO, altoDelCarril, 1e-3f)
    }

    @Test
    fun lasLineasDelSueloConvergenEnV() {
        val c = FloatArray(8)
        PistaRecta.esquinasDelCarril(1920f, c)
        assertTrue(Math.abs(c[0] - 1200f) < Math.abs(1920f - 1200f))
        assertTrue(c[0] > 1200f)
        val c0 = FloatArray(8)
        PistaRecta.esquinasDelCarril(480f, c0)
        assertEquals(2400f - c[0], c0[0], 1e-3f)
    }

    @Test
    fun laNotaCercaDeLasTeclasMideLoDelDiseno() {
        assertEquals(150f, PistaRecta.MEDIO_ANCHO_NOTA * PistaRecta.escalaEnY(890f), 1e-3f)
        assertEquals(62f, PistaRecta.MEDIO_ALTO_NOTA * PistaRecta.escalaEnY(890f), 1e-3f)
        assertTrue(PistaRecta.MEDIO_ANCHO_NOTA * PistaRecta.escalaEnY(235f) < 40f)
    }

    @Test
    fun laBandaDeCadaTeclaCuadraConLaProyeccionDelCarril() {
        for (cuatro in booleanArrayOf(false, true)) {
            val n = if (cuatro) 4 else 3
            for (i in 0 until n) {
                val y = RutaDeToques.yDeCarril(i, n)
                val xb = 2400f * (0.5f + (y - 0.5f) * RutaDeToques.ANCHO_DE_PISTA)
                assertEquals(PistaRecta.centroDeTecla(i, cuatro), xb, 0.01f)
                val bajo = y - (y - RutaDeToques.yDeCarril(i, n))
                assertEquals(y, bajo, 1e-6f)
            }
        }
    }

    @Test
    fun elToqueCaeEnLaTeclaMasCercana() {
        val ancho = 2400f
        val alto = 1080f
        for (i in 0 until 3) {
            val x = PistaRecta.centroDeTecla(i, false)
            assertEquals(i, RutaDeToques.carrilDeNota(x, 100f, ancho, alto, false, 3))
        }
        for (i in 0 until 4) {
            val x = PistaRecta.centroDeTecla(i, true)
            assertEquals(i, RutaDeToques.carrilDeNota(x, 100f, ancho, alto, false, 4))
        }
        assertEquals(-1, RutaDeToques.carrilDeNota(20f, 100f, ancho, alto, false, 3))
    }

    @Test
    fun lasBandasDeLosCarrilesSeTocanSinSolaparse() {
        for (d in floatArrayOf(0f, 0.5f, 1f)) {
            val fin0 = RutaDeToques.finDeBandaDividida(0, d)
            val ini1 = RutaDeToques.inicioDeBandaDividida(1, d)
            assertTrue(ini1 >= fin0 - 1e-5f)
            assertTrue(RutaDeToques.inicioDeBandaDividida(0, d) >= -0.05f)
            assertTrue(RutaDeToques.finDeBandaDividida(2, d) <= 1.05f)
        }
    }
}
