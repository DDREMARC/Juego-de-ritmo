package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

class ColaDeModosTest {
    private fun cola(semilla: Long = 7L): ColaDeModos {
        val r = Random(semilla)
        return ColaDeModos({ r.nextFloat() })
    }

    @Test fun `un modo recien jugado nunca sale hasta pasar tres distintos`() {
        val c = cola()
        c.registrar(ColaDeModos.ORBE)
        c.registrar(ColaDeModos.PIANO)
        c.registrar(ColaDeModos.OLA)
        repeat(2000) {
            val m = c.elegir()
            assertTrue(m == ColaDeModos.NAVE || m == ColaDeModos.MONIGOTE)
        }
    }

    @Test fun `tras tres modos distintos el viejo puede volver`() {
        val c = cola()
        c.registrar(ColaDeModos.ORBE)
        c.registrar(ColaDeModos.PIANO)
        c.registrar(ColaDeModos.OLA)
        c.registrar(ColaDeModos.NAVE)
        val vistos = BooleanArray(5)
        repeat(2000) { vistos[c.elegir()] = true }
        assertTrue(vistos[ColaDeModos.ORBE])
        assertTrue(vistos[ColaDeModos.MONIGOTE])
        assertFalse(vistos[ColaDeModos.PIANO])
        assertFalse(vistos[ColaDeModos.OLA])
        assertFalse(vistos[ColaDeModos.NAVE])
    }

    @Test fun `los modos disponibles salen con la misma probabilidad`() {
        val c = cola(11L)
        c.registrar(ColaDeModos.PIANO)
        c.registrar(ColaDeModos.NAVE)
        c.registrar(ColaDeModos.MONIGOTE)
        val cuenta = IntArray(5)
        val n = 20000
        repeat(n) { cuenta[c.elegir()]++ }
        assertEquals(0.5, cuenta[ColaDeModos.ORBE] / n.toDouble(), 0.02)
        assertEquals(0.5, cuenta[ColaDeModos.OLA] / n.toDouble(), 0.02)
        assertEquals(0, cuenta[ColaDeModos.PIANO] + cuenta[ColaDeModos.NAVE] + cuenta[ColaDeModos.MONIGOTE])
    }

    @Test fun `con la memoria vacia salen los cinco con la misma probabilidad`() {
        val c = cola(3L)
        val cuenta = IntArray(5)
        val n = 25000
        repeat(n) { cuenta[c.elegir()]++ }
        for (m in 0 until 5) assertEquals(0.2, cuenta[m] / n.toDouble(), 0.02)
    }

    @Test fun `elegir no toca la memoria y reintentar no la empuja`() {
        val c = cola()
        c.registrar(ColaDeModos.NAVE)
        val antes = c.guardar()
        repeat(50) { c.elegir() }
        assertEquals(antes, c.guardar())
        assertEquals(ColaDeModos.NAVE, c.actual)
    }

    @Test fun `la memoria guarda solo los tres ultimos`() {
        val c = cola()
        c.registrar(0)
        c.registrar(1)
        c.registrar(2)
        c.registrar(3)
        assertEquals("321", c.guardar())
        assertEquals(2, c.disponibles())
    }

    @Test fun `ida y vuelta de la memoria guardada`() {
        val c = cola()
        c.registrar(4)
        c.registrar(0)
        c.registrar(2)
        val d = cola(99L)
        d.cargar(c.guardar())
        assertEquals(c.guardar(), d.guardar())
        for (m in 0 until 5) assertEquals(c.disponible(m), d.disponible(m))
    }

    @Test fun `memoria guardada rota deja la cola vacia`() {
        val c = cola()
        for (malo in listOf("", "xx", "9", "1234", "1x2", "-9-", "7--", "   ")) {
            c.registrar(1)
            c.cargar(malo)
            assertEquals("---", c.guardar())
        }
        c.cargar(null)
        assertEquals("---", c.guardar())
        assertEquals(5, c.disponibles())
    }

    @Test fun `memoria parcial se acepta`() {
        val c = cola()
        c.cargar("2--")
        assertEquals(2, c.actual)
        assertEquals(4, c.disponibles())
    }

    @Test fun `con memoria llena de repetidos sigue habiendo salida`() {
        val c = cola()
        c.registrar(1)
        c.registrar(1)
        c.registrar(1)
        repeat(500) { assertTrue(c.elegir() != 1) }
    }

    @Test fun `azar en el limite no se sale de rango`() {
        val c = ColaDeModos({ 1f })
        repeat(5) { c.registrar(it) }
        val m = c.elegir()
        assertTrue(c.disponible(m))
        val d = ColaDeModos({ 0f })
        assertEquals(0, d.elegir())
    }
}
