package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DibujosTest {
    @Test fun `carga todas las piezas con su tamano`() {
        val esperadas = listOf(
            "wave", "ship", "stickman", "homing_fish", "homing_dart", "homing_triangle",
            "obstacle_1", "obstacle_2", "obstacle_3", "obstacle_4", "obstacle_5", "obstacle_6", "orb_spiral", "box",
        )
        for (n in esperadas) assertTrue("falta $n", Dibujos.todos.containsKey(n))
        assertEquals(99f, Dibujos.de("wave").ancho, 0f)
        assertEquals(93f, Dibujos.de("wave").alto, 0f)
        assertEquals(176f, Dibujos.de("homing_triangle").ancho, 0f)
        assertEquals(148f, Dibujos.de("box").alto, 0f)
    }

    @Test fun `los trazos de cada pieza caen dentro de su tamano y tienen puntos`() {
        for (d in Dibujos.todos.values) {
            assertTrue(d.trazos.isNotEmpty())
            for (t in d.trazos) {
                assertTrue(t.grosor > 0f)
                assertEquals(t.xs.size, t.ys.size)
                assertTrue(t.xs.isNotEmpty())
                for (i in t.xs.indices) {
                    assertTrue("${d.nombre} x ${t.xs[i]}", t.xs[i] >= -1f && t.xs[i] <= d.ancho + 1f)
                    assertTrue("${d.nombre} y ${t.ys[i]}", t.ys[i] >= -1f && t.ys[i] <= d.alto + 1f)
                }
            }
        }
    }

    @Test fun `las piezas retocadas traen trazos cerrados con relleno suave`() {
        val esperados = mapOf("wave" to 2, "ship" to 5, "homing_fish" to 2, "homing_dart" to 3, "homing_triangle" to 3)
        for ((nombre, cuantos) in esperados) {
            val cerrados = Dibujos.de(nombre).trazos.filter { it.cerrado }
            assertEquals(nombre, cuantos, cerrados.size)
            for (t in cerrados) {
                assertTrue(t.relleno > 0f && t.relleno <= 0.3f)
                assertTrue(t.triangulos.isNotEmpty())
                assertEquals((t.xs.size - 2) * 3, t.triangulos.size)
            }
        }
    }

    @Test fun `la ola conserva el dibujo de la ficha de la especificacion`() {
        val ola = Dibujos.de("wave").trazos
        assertEquals(6, ola[0].xs.size)
        assertEquals(99f, ola[0].xs[1], 0f)
        assertEquals(47f, ola[0].ys[1], 0f)
        assertEquals(4, ola[1].xs.size)
    }

    @Test fun `el portal es un circulo cerrado con una sola espiral pareja`() {
        val portal = Dibujos.de("orb_spiral")
        assertEquals(2, portal.trazos.size)
        assertTrue(portal.trazos[0].cerrado)
        val e = portal.trazos[1]
        assertTrue(!e.cerrado)
        var anterior = -1f
        val cx = portal.ancho / 2f
        val cy = portal.alto / 2f
        for (i in e.xs.indices) {
            val r = kotlin.math.hypot(e.xs[i] - cx, e.ys[i] - cy)
            assertTrue(r > anterior - 0.5f)
            anterior = r
        }
    }

    @Test fun `los garabatos de los obstaculos se suavizan conservando los extremos`() {
        val t = Trazo(1f, floatArrayOf(0f, 10f, 10f), floatArrayOf(0f, 0f, 10f))
        val s = Dibujos.suavizar(t)
        assertEquals(0f, s.xs.first(), 0f)
        assertEquals(10f, s.xs.last(), 0f)
        assertEquals(10f, s.ys.last(), 0f)
        assertEquals(2 * (3 - 1) + 2, s.xs.size)
    }

    @Test fun `simplificar reduce los puntos y conserva los extremos`() {
        val n = 100
        val xs = FloatArray(n) { it.toFloat() }
        val ys = FloatArray(n) { if (it % 2 == 0) 0f else 0.1f }
        val t = Dibujos.simplificar(1f, xs, ys, 1f)
        assertEquals(2, t.xs.size)
        assertEquals(0f, t.xs.first(), 0f)
        assertEquals(99f, t.xs.last(), 0f)
    }

    @Test fun `la simplificacion deja las piezas mas ligeras que el dibujo original`() {
        var total = 0
        for (d in Dibujos.todos.values) for (t in d.trazos) total += t.xs.size
        assertTrue("puntos $total", total < 1200)
    }

    @Test fun `el radio maximo de los obstaculos es el de su esquina mas lejana`() {
        for (i in 1..6) {
            val d = Dibujos.de("obstacle_$i")
            assertTrue(d.radioMaximo > 0.05f)
            assertTrue(d.radioMaximo <= 0.7072f)
        }
    }
}
