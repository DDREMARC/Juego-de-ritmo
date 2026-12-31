package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TriangulacionTest {
    @Test fun `un cuadrado se parte en dos triangulos`() {
        val t = Triangulacion.orejas(floatArrayOf(0f, 1f, 1f, 0f), floatArrayOf(0f, 0f, 1f, 1f))
        assertEquals(6, t.size)
    }

    @Test fun `una forma concava cubre exactamente su area`() {
        val xs = floatArrayOf(0f, 4f, 4f, 2f, 0f)
        val ys = floatArrayOf(0f, 0f, 4f, 1f, 4f)
        val t = Triangulacion.orejas(xs, ys)
        assertEquals(9, t.size)
        assertEquals(kotlin.math.abs(Triangulacion.area(xs, ys)), Triangulacion.areaDeTriangulos(xs, ys, t), 0.001f)
    }

    @Test fun `el sentido de los puntos no importa`() {
        val xs = floatArrayOf(0f, 4f, 4f, 2f, 0f)
        val ys = floatArrayOf(0f, 0f, 4f, 1f, 4f)
        val t = Triangulacion.orejas(xs.reversedArray(), ys.reversedArray())
        assertEquals(kotlin.math.abs(Triangulacion.area(xs, ys)), Triangulacion.areaDeTriangulos(xs.reversedArray(), ys.reversedArray(), t), 0.001f)
    }

    @Test fun `todas las piezas retocadas se rellenan sin pasarse de su area`() {
        for (d in Dibujos.todos.values) for (tr in d.trazos) {
            if (tr.triangulos.isEmpty()) continue
            val esperado = kotlin.math.abs(Triangulacion.area(tr.xs, tr.ys))
            assertEquals("${d.nombre}", esperado, Triangulacion.areaDeTriangulos(tr.xs, tr.ys, tr.triangulos), esperado * 0.02f + 0.01f)
        }
    }

    @Test fun `menos de tres puntos no da triangulos`() {
        assertTrue(Triangulacion.orejas(floatArrayOf(0f, 1f), floatArrayOf(0f, 1f)).isEmpty())
    }
}
