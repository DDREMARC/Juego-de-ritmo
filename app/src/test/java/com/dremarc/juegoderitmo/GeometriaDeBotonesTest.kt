package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GeometriaDeBotonesTest {
    @Test fun `el toque de arriba de la pantalla cae arriba y el de abajo cae abajo`() {
        assertEquals(700f, GeometriaDeBotones.yDePantalla(20, 720f), 0f)
        assertEquals(20f, GeometriaDeBotones.yDePantalla(700, 720f), 0f)
    }

    @Test fun `un boton se toca por dentro y un poco mas alto que ancho pero no lejos`() {
        assertTrue(GeometriaDeBotones.contiene(800f, 360f, 800f, 360f, 120f, 40f))
        assertTrue(GeometriaDeBotones.contiene(919f, 360f, 800f, 360f, 120f, 40f))
        assertFalse(GeometriaDeBotones.contiene(930f, 360f, 800f, 360f, 120f, 40f))
        assertTrue(GeometriaDeBotones.contiene(800f, 360f + 43f, 800f, 360f, 120f, 40f))
        assertFalse(GeometriaDeBotones.contiene(800f, 360f + 50f, 800f, 360f, 120f, 40f))
    }

    @Test fun `las filas del menu no se pisan ni en una pantalla chica ni en una grande`() {
        for ((alto, d) in listOf(360f to 1f, 720f to 2f, 1080f to 3f)) {
            val ryGrande = 0.7f * 46f * d * 0.5f + 26f * d
            val ryChico = 0.7f * 24f * d * 0.5f + 18f * d
            assertFalse(
                "alto=$alto",
                GeometriaDeBotones.seTocan(0f, 100f, alto * 0.54f, ryGrande, 0f, 100f, alto * 0.31f, ryChico),
            )
        }
    }

    @Test fun `buscar y el boton extra quedan lado a lado sin pisarse en 640 de ancho`() {
        val rxBuscar = 126f
        val rxExtra = 82f
        val hueco = 24f
        val total = 2 * rxBuscar + hueco + 2 * rxExtra
        val xBuscar = 320f - total / 2 + rxBuscar
        val xExtra = xBuscar + rxBuscar + hueco + rxExtra
        assertFalse(GeometriaDeBotones.seTocan(xBuscar, rxBuscar, 100f, 20f, xExtra, rxExtra, 100f, 20f))
        assertTrue(xBuscar - rxBuscar >= 0f && xExtra + rxExtra <= 640f)
        assertFalse(GeometriaDeBotones.contiene(xBuscar, 100f, xExtra, 100f, rxExtra, 20f))
    }

    @Test fun `con buscar y descargar no cabe calibrar en 640 de ancho`() {
        val total = 2 * (126f + 82f + 117f) + 2 * 24f
        assertTrue(total > 640f)
        assertTrue(2 * (126f + 82f) + 24f <= 640f)
        assertTrue(2 * (126f + 117f) + 24f <= 640f)
    }

    @Test fun `dos botones lado a lado a la misma altura se detectan como encimados`() {
        assertTrue(GeometriaDeBotones.seTocan(100f, 80f, 100f, 20f, 170f, 80f, 100f, 20f))
        assertFalse(GeometriaDeBotones.seTocan(100f, 80f, 100f, 20f, 300f, 80f, 100f, 20f))
    }

    @Test fun `repartir en fila deja los botones centrados y separados`() {
        val rx = floatArrayOf(0f, 126f, 82f, 117f)
        val x = FloatArray(4)
        GeometriaDeBotones.repartirEnFila(400f, 24f, rx, x, 1, 3)
        val izquierda = x[1] - rx[1]
        val derecha = x[3] + rx[3]
        assertEquals(400f, (izquierda + derecha) / 2f, 0.001f)
        assertTrue(izquierda >= 0f && derecha <= 800f)
        assertEquals(24f, (x[2] - rx[2]) - (x[1] + rx[1]), 0.001f)
        assertEquals(24f, (x[3] - rx[3]) - (x[2] + rx[2]), 0.001f)
        assertFalse(GeometriaDeBotones.seTocan(x[1], rx[1], 100f, 20f, x[2], rx[2], 100f, 20f))
        assertFalse(GeometriaDeBotones.seTocan(x[2], rx[2], 100f, 20f, x[3], rx[3], 100f, 20f))
        assertEquals(0f, x[0], 0f)
    }

    @Test fun `un solo boton en fila queda en el centro`() {
        val rx = floatArrayOf(90f)
        val x = FloatArray(1)
        GeometriaDeBotones.repartirEnFila(400f, 24f, rx, x, 0, 1)
        assertEquals(400f, x[0], 0.001f)
        GeometriaDeBotones.repartirEnFila(400f, 24f, rx, x, 0, 0)
        assertEquals(400f, x[0], 0.001f)
    }
}
