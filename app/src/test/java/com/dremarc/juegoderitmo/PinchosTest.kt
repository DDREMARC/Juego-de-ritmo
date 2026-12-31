package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinchosTest {
    @Test fun `un par guarda su centro y su extension y no es un pincho`() {
        val p = Pinchos()
        p.agregar(100.0, true)
        p.agregarPar(200.0, 0.5f, 0.2f)
        assertFalse(p.esPar(0))
        assertTrue(p.esPar(1))
        assertEquals(0.5f, p.centro(1), 0f)
        assertEquals(0.2f, p.extension(1), 0f)
        assertEquals(200.0, p.ultimaLlegada(), 0.0)
    }

    @Test fun `limpiar conserva los datos de los pares`() {
        val p = Pinchos()
        p.agregar(100.0, false)
        p.agregarPar(300.0, 0.45f, 0.18f)
        p.marcarResuelto(0)
        p.limpiar(10000.0)
        assertEquals(1, p.cantidad)
        assertTrue(p.esPar(0))
        assertEquals(0.45f, p.centro(0), 0f)
        assertEquals(0.18f, p.extension(0), 0f)
    }

    @Test fun `romper marca roto y resuelto y se limpia con el tiempo`() {
        val p = Pinchos()
        p.agregar(100.0, false)
        p.romper(0)
        assertTrue(p.roto(0))
        assertTrue(p.resuelto(0))
        assertTrue(p.sinPendientes())
        p.limpiar(100.0 + Pinchos.msVisibleDespues(MundoLateral.VELOCIDAD) + 1.0)
        assertEquals(0, p.cantidad)
    }

    @Test fun `reutilizar un hueco borra el estado de roto y de par`() {
        val p = Pinchos()
        p.agregarPar(100.0, 0.5f, 0.2f)
        p.romper(0)
        p.reiniciar()
        p.agregar(200.0, false)
        assertFalse(p.esPar(0))
        assertFalse(p.roto(0))
        assertFalse(p.resuelto(0))
    }

    @Test fun `no pasa de la capacidad`() {
        val p = Pinchos()
        repeat(Pinchos.CAPACIDAD) { assertTrue(p.agregarPar(it * 100.0, 0.5f, 0.2f)) }
        assertFalse(p.agregarPar(9999.0, 0.5f, 0.2f))
        assertFalse(p.agregar(9999.0, true))
    }

    @Test fun `un pincho resuelto no se limpia antes de salir por la izquierda`() {
        val p = Pinchos()
        p.agregar(100.0, false)
        p.marcarResuelto(0)
        p.limpiar(100.0 + 600.0, MundoLateral.VELOCIDAD)
        assertEquals(1, p.cantidad)
        p.limpiar(100.0 + Pinchos.msVisibleDespues(MundoLateral.VELOCIDAD) + 1.0, MundoLateral.VELOCIDAD)
        assertEquals(0, p.cantidad)
    }
}
