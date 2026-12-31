package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CajaSorpresaTest {
    @Test fun `las probabilidades suman cien y salen en la proporcion de los pesos`() {
        assertEquals(100, CajaSorpresa.PESOS.sum())
        val c = CajaSorpresa(7)
        val cuentas = IntArray(CajaSorpresa.TOTAL)
        val n = 60000
        repeat(n) { cuentas[c.sortear(false, false)]++ }
        for (r in 0 until CajaSorpresa.TOTAL) {
            val esperado = CajaSorpresa.PESOS[r] / 100.0
            assertEquals("resultado $r", esperado, cuentas[r].toDouble() / n, 0.01)
        }
    }

    @Test fun `con la misma semilla sale la misma secuencia`() {
        val a = CajaSorpresa(99)
        val b = CajaSorpresa(99)
        repeat(200) { assertEquals(a.sortear(false, false), b.sortear(false, false)) }
    }

    @Test fun `con la vida llena nunca sale vida y con grande activo nunca sale grande`() {
        val c = CajaSorpresa(3)
        repeat(5000) {
            assertTrue(c.sortear(true, false) != CajaSorpresa.VIDA)
            assertTrue(c.sortear(false, true) != CajaSorpresa.GRANDE)
        }
        assertEquals(0, c.peso(CajaSorpresa.VIDA, true, false))
        assertEquals(0, c.peso(CajaSorpresa.GRANDE, false, true))
    }

    @Test fun `elegir recorre todos los resultados segun el numero`() {
        val c = CajaSorpresa()
        assertEquals(CajaSorpresa.CAMBIO_DE_MODO, c.elegir(0f, false, false))
        assertEquals(CajaSorpresa.INVERTIR, c.elegir(0.9999f, false, false))
        val vistos = HashSet<Int>()
        for (k in 0 until 100) vistos.add(c.elegir(k / 100f, false, false))
        assertEquals(CajaSorpresa.TOTAL, vistos.size)
    }

    @Test fun `invertir los controles dura el tiempo y luego vuelve a la normalidad`() {
        val c = CajaSorpresa()
        assertTrue(c.controles(true))
        assertFalse(c.controles(false))
        c.invertir()
        assertTrue(c.invertida)
        assertFalse(c.controles(true))
        assertTrue(c.controles(false))
        repeat((CajaSorpresa.SEGUNDOS_INVERTIDA * 60).toInt() - 5) { c.avanzar(1f / 60f) }
        assertTrue(c.invertida)
        repeat(10) { c.avanzar(1f / 60f) }
        assertFalse(c.invertida)
        assertTrue(c.controles(true))
        c.invertir()
        c.reiniciar()
        assertFalse(c.invertida)
    }

    @Test fun `con la inversion activa no vuelve a salir invertir`() {
        val c = CajaSorpresa(5)
        c.invertir()
        repeat(3000) { assertTrue(c.sortear(false, false) != CajaSorpresa.INVERTIR) }
    }

    @Test fun `la vida sube una y nunca pasa del maximo`() {
        assertEquals(6, CajaSorpresa.vidaTras(5, 8))
        assertEquals(8, CajaSorpresa.vidaTras(7, 8))
        assertEquals(8, CajaSorpresa.vidaTras(8, 8))
    }

    @Test fun `cada resultado tiene un texto para mostrar`() {
        for (r in 0 until CajaSorpresa.TOTAL) assertTrue(CajaSorpresa.texto(r).isNotEmpty())
        assertEquals("", CajaSorpresa.texto(-1))
    }

    @Test fun `las notas lanzadas salen una a una, avanzan y desaparecen al salir de la pantalla`() {
        val n = NotasLanzadas()
        n.lanzar()
        assertEquals(NotasLanzadas.CANTIDAD, n.pendientes)
        var salidas = 0
        var maxVivas = 0
        repeat(60 * 6) {
            n.avanzar(1f / 60f, 0.2f, 0.4f)
            var vivas = 0
            for (i in 0 until NotasLanzadas.CAPACIDAD) if (n.viva(i)) {
                vivas++
                assertEquals(0.4f, n.y(i), 1e-6f)
                assertTrue(n.x(i) <= NotasLanzadas.X_FINAL + 0.05f)
            }
            maxVivas = maxOf(maxVivas, vivas)
            salidas = n.lanzadasEnTotal
        }
        assertEquals(5, salidas)
        assertTrue(maxVivas in 2..NotasLanzadas.CANTIDAD)
        assertFalse(n.hayAlguna)
    }

    @Test fun `una nota consumida deja de existir`() {
        val n = NotasLanzadas()
        n.lanzar(1)
        n.avanzar(0.01f, 0.2f, 0.5f)
        assertTrue(n.viva(0))
        n.consumir(0)
        assertFalse(n.viva(0))
    }

    @Test fun `las notas expansivas crecen, avisan de limpiar el mapa y terminan`() {
        val e = NotasExpansivas()
        e.avanzar(0.1f)
        assertFalse(e.activa)
        e.iniciar(0.2f, 0.5f)
        var limpio = false
        var previo = 0f
        var cuadros = 0
        while (e.activa && cuadros < 60 * 10) {
            e.avanzar(1f / 60f)
            assertTrue(e.radio(0) >= previo)
            previo = e.radio(0)
            if (e.limpiarAhora) limpio = true
            cuadros++
        }
        assertTrue(limpio)
        assertFalse(e.activa)
        assertTrue(cuadros / 60f <= NotasExpansivas.DURACION + 0.1f)
        assertTrue(e.radio(NotasExpansivas.CANTIDAD - 1) < e.radio(0))
    }
}
