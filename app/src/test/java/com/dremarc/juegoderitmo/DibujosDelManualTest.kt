package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DibujosDelManualTest {
    private class Grabador : LapizDelManual {
        var minX = Float.MAX_VALUE
        var maxX = -Float.MAX_VALUE
        var minY = Float.MAX_VALUE
        var maxY = -Float.MAX_VALUE
        var trazos = 0
        val colores = HashSet<Int>()
        val semillas = HashSet<Int>()
        var duplicadas = 0

        private fun punto(x: Float, y: Float) {
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
        }

        override fun color(c: Int) {
            colores.add(c)
        }

        override fun linea(xa: Float, ya: Float, xb: Float, yb: Float, semilla: Int) {
            punto(xa, ya)
            punto(xb, yb)
            trazos++
            if (!semillas.add(semilla)) duplicadas++
        }

        override fun elipse(cx: Float, cy: Float, rx: Float, ry: Float, semilla: Int, progreso: Float) {
            punto(cx - rx, cy - ry)
            punto(cx + rx, cy + ry)
            trazos++
            if (!semillas.add(semilla)) duplicadas++
        }

        override fun disco(cx: Float, cy: Float, r: Float) {
            punto(cx - r, cy - r)
            punto(cx + r, cy + r)
            trazos++
        }
    }

    @Test
    fun cadaDibujoQuedaDentroDeSuCajaConMargenParaElTemblor() {
        val d = DibujosDelManual()
        for (relacion in floatArrayOf(1.0f, 1.3f, 1.6f)) for (alto in floatArrayOf(100f, 220f, 400f)) {
            val ancho = alto * relacion
            for (p in Pictograma.values()) {
                val g = Grabador()
                d.dibujar(g, p, 1000f, 500f, 1000f + ancho, 500f + alto)
                val e = "$p r$relacion h$alto"
                assertTrue("$e vacio", g.trazos >= 3)
                assertTrue("$e izquierda ${(g.minX - 1000f) / ancho}", g.minX >= 1000f + 0.04f * ancho)
                assertTrue("$e derecha ${(g.maxX - 1000f) / ancho}", g.maxX <= 1000f + 0.96f * ancho)
                assertTrue("$e abajo ${(g.minY - 500f) / alto}", g.minY >= 500f + 0.04f * alto)
                assertTrue("$e arriba ${(g.maxY - 500f) / alto}", g.maxY <= 500f + 0.96f * alto)
                assertTrue("$e ocupa poco ${(g.maxX - g.minX) / ancho}", (g.maxX - g.minX) >= 0.4f * ancho && (g.maxY - g.minY) >= 0.3f * alto)
                assertEquals("$e semillas repetidas", 0, g.duplicadas)
                assertTrue("$e colores", g.colores.all { it in 0 until DibujosDelManual.COLORES })
            }
        }
    }

    @Test
    fun unaCajaVaciaNoDibujaNada() {
        val g = Grabador()
        DibujosDelManual().dibujar(g, Pictograma.COPA, 10f, 10f, 10f, 50f)
        assertEquals(0, g.trazos)
    }

    @Test
    fun alRepetirElDibujoSaleExactamenteIgual() {
        val d = DibujosDelManual()
        val a = Grabador()
        val b = Grabador()
        d.dibujar(a, Pictograma.MONIGOTE_SALTA, 0f, 0f, 300f, 230f)
        d.dibujar(b, Pictograma.MONIGOTE_SALTA, 0f, 0f, 300f, 230f)
        assertEquals(a.trazos, b.trazos)
        assertEquals(a.minX, b.minX, 0f)
        assertEquals(a.maxY, b.maxY, 0f)
    }
}
