package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PistaRectaTest {
    @Test
    fun laProyeccionRectaParteDelPuntoDeFuga() {
        assertEquals(1200f, PistaRecta.xEnY(468f, 235f), 1e-3f)
        assertEquals(468f, PistaRecta.xEnY(468f, 880f), 1e-3f)
        assertEquals(1932f, PistaRecta.xEnY(1932f, 880f), 1e-3f)
        assertEquals(1200f, PistaRecta.xEnY(1200f, 500f), 1e-3f)
        assertEquals(235f, PistaRecta.FUGA_Y, 0f)
        assertEquals(1200f, PistaRecta.FUGA_X, 0f)
    }

    @Test
    fun xEnYSigueLaFormulaDelDiseno() {
        for (xb in floatArrayOf(372f, 468f, 924f, 1476f, 1932f, 2028f)) {
            for (y in floatArrayOf(322f, 400f, 650f, 880f)) {
                assertEquals(1200f + (xb - 1200f) * (y - 235f) / 645f, PistaRecta.xEnY(xb, y), 1e-3f)
            }
        }
    }

    @Test
    fun elInicioDeLosCarrilesEstaEnLaEscalaCorrecta() {
        assertEquals(87f / 645f, PistaRecta.escalaEnY(322f), 1e-6f)
        assertEquals(1f, PistaRecta.escalaEnY(880f), 1e-6f)
        assertEquals(0f, PistaRecta.escalaEnY(235f), 1e-6f)
        assertEquals(322f, PistaRecta.yDeProfundidad(1f), 1e-3f)
        assertEquals(880f, PistaRecta.yDeProfundidad(0f), 1e-3f)
    }

    @Test
    fun posicionesDeLasTeclas() {
        assertEquals(468f, PistaRecta.centroDeTecla(0, false), 0f)
        assertEquals(1200f, PistaRecta.centroDeTecla(1, false), 0f)
        assertEquals(1932f, PistaRecta.centroDeTecla(2, false), 0f)
        assertEquals(372f, PistaRecta.centroDeTecla(0, true), 0f)
        assertEquals(924f, PistaRecta.centroDeTecla(1, true), 0f)
        assertEquals(1476f, PistaRecta.centroDeTecla(2, true), 0f)
        assertEquals(2028f, PistaRecta.centroDeTecla(3, true), 0f)
        assertEquals(352f, PistaRecta.medioAnchoDeTecla(false), 0f)
        assertEquals(112f, PistaRecta.MEDIO_ALTO_TECLA, 0f)
        assertEquals(880f, PistaRecta.TECLAS_Y, 0f)
    }

    @Test
    fun lasTeclasSonSimetricasYCasiSeTocanSinSolaparse() {
        for (cuatro in booleanArrayOf(false, true)) {
            val n = if (cuatro) 4 else 3
            for (i in 0 until n) {
                assertEquals(2400f - PistaRecta.centroDeTecla(n - 1 - i, cuatro), PistaRecta.centroDeTecla(i, cuatro), 1e-3f)
            }
            for (i in 1 until n) {
                val hueco = PistaRecta.centroDeTecla(i, cuatro) - PistaRecta.centroDeTecla(i - 1, cuatro)
                assertEquals(PistaRecta.separacion(cuatro), hueco, 1e-3f)
                val tecla = 2f * PistaRecta.medioAnchoDeTecla(cuatro)
                assertTrue(hueco > tecla + PistaRecta.CARRIL_MAS_ANCHO)
                assertTrue(hueco - tecla < 40f)
            }
        }
    }

    @Test
    fun elCarrilNaceEnLaLineaBaseYTerminaEnLaTecla() {
        val c = FloatArray(10)
        PistaRecta.esquinasDelCarril(468f, 352f, c)
        val escala = 87f / 645f
        val centroArriba = PistaRecta.xEnY(468f, 322f)
        assertEquals(centroArriba - 358f * escala, c[0], 1e-3f)
        assertEquals(322f, c[1], 0f)
        assertEquals(centroArriba + 358f * escala, c[2], 1e-3f)
        assertEquals(322f, c[3], 0f)
        assertEquals(468f + 358f, c[4], 1e-3f)
        assertEquals(880f, c[5], 0f)
        assertEquals(468f - 118f * PistaRecta.inclinacion(468f), c[6], 1e-3f)
        assertEquals(880f + 118f, c[7], 1e-3f)
        assertEquals(468f - 358f, c[8], 1e-3f)
        assertEquals(880f, c[9], 0f)
    }

    @Test
    fun elCarrilEsMasGrandeQueLaTeclaEnLoQueDiceElDiseno() {
        val c = FloatArray(10)
        PistaRecta.esquinasDelCarril(1200f, 352f, c)
        assertEquals(2f * 352f + PistaRecta.CARRIL_MAS_ANCHO, c[4] - c[8], 1e-3f)
        assertEquals(2f * PistaRecta.MEDIO_ALTO_TECLA + PistaRecta.CARRIL_MAS_ALTO, (c[7] - 880f) * 2f, 1e-3f)
        assertTrue(c[2] - c[0] < 0.2f * (c[4] - c[8]))
    }

    @Test
    fun lasLineasDelSueloConvergenHaciaElPuntoDeFuga() {
        val c = FloatArray(10)
        PistaRecta.esquinasDelCarril(1932f, 352f, c)
        assertTrue(c[0] > 1200f)
        assertTrue(c[2] < 1932f)
        val c0 = FloatArray(10)
        PistaRecta.esquinasDelCarril(468f, 352f, c0)
        assertEquals(2400f - c[2], c0[0], 1e-3f)
    }

    @Test
    fun laNotaCercaDeLasTeclasMideElCincuentaYOchoPorCientoDeLaTecla() {
        assertEquals(0.58f * 352f, PistaRecta.MEDIO_ANCHO_NOTA * PistaRecta.escalaEnY(880f), 1e-3f)
        assertEquals(0.58f * 112f, PistaRecta.MEDIO_ALTO_NOTA * PistaRecta.escalaEnY(880f), 1e-3f)
        assertTrue(PistaRecta.MEDIO_ANCHO_NOTA * PistaRecta.escalaEnY(322f) < 40f)
    }

    @Test
    fun elSemicirculoQuedaSobreLaLineaBaseConLosRadiosDelDiseno() {
        assertEquals(322f, PistaRecta.CENTRO_DEL_SEMICIRCULO_Y, 0f)
        assertEquals(128f, PistaRecta.RADIO_DEL_ARO_GRIS, 0f)
        assertEquals(144f, PistaRecta.RADIO_DEL_ARO_GRIS_AL_GOLPE, 0f)
        assertEquals(26f, PistaRecta.RADIO_DEL_ARO_GRIS - PistaRecta.RADIO_DEL_ARO_VIVO, 0f)
        assertTrue(PistaRecta.CENTRO_DEL_SEMICIRCULO_Y - PistaRecta.RADIO_DEL_ARO_GRIS_AL_GOLPE > 0f)
    }

    @Test
    fun lasTeclasSiguenLaInclinacionDeSuCarril() {
        assertEquals(0f, PistaRecta.inclinacion(1200f), 0f)
        assertEquals(732f / 645f, PistaRecta.inclinacion(468f), 1e-5f)
        assertEquals(-PistaRecta.inclinacion(468f), PistaRecta.inclinacion(1932f), 1e-5f)
        assertEquals(0f, RutaDeToques.inclinacionDeTecla(1200f, 2400f, 1080f), 1e-6f)
        assertEquals(PistaRecta.inclinacion(468f), RutaDeToques.inclinacionDeTecla(468f, 2400f, 1080f), 1e-5f)
        assertEquals(PistaRecta.inclinacion(468f), RutaDeToques.inclinacionDeTecla(234f, 1200f, 540f), 1e-5f)
        val c = FloatArray(10)
        PistaRecta.esquinasDelCarril(468f, 352f, c)
        assertEquals(468f - 118f * PistaRecta.inclinacion(468f), c[6], 1e-3f)
    }

    @Test
    fun laCuartaTeclaEsMasEstrecha() {
        assertEquals(264f, PistaRecta.medioAnchoDeTecla(true), 0f)
        assertEquals(372f, PistaRecta.centroDeTecla(0, true), 0f)
        assertEquals(2028f, PistaRecta.centroDeTecla(3, true), 0f)
        assertEquals(153.12f, PistaRecta.MEDIO_ANCHO_TECLA_DE_CUATRO * PistaRecta.PROPORCION_DE_NOTA, 1e-3f)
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
        assertEquals(-1, RutaDeToques.carrilDeNota(ancho * (Disposicion.VIDA_X + Disposicion.VIDA_ANCHO * 0.5f), alto * (Disposicion.VIDA_ABAJO + 0.1f), ancho, alto, false, 3))
        assertEquals(-1, RutaDeToques.carrilDeNota(ancho * 0.03f, alto * 0.5f, ancho, alto, false, 4))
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
