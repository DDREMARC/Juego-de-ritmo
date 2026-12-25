package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO = 1f / 60f

class ModoDeVistaTest {
    @Test fun `empieza de lado y sin cambiar`() {
        val m = ModoDeVista()
        repeat(60 * 15) { m.avanzar(CUADRO, 0.5f) }
        assertFalse(m.enPrimeraPersona)
        assertEquals(0f, m.mezcla, 0f)
    }

    @Test fun `un cambio fuerte de energia no cambia antes del tiempo minimo`() {
        val m = ModoDeVista()
        repeat(60 * 8) { m.avanzar(CUADRO, 0.1f) }
        repeat(60 * 3) { m.avanzar(CUADRO, 1f) }
        assertFalse(m.transitando)
        assertFalse(m.enPrimeraPersona)
    }

    @Test fun `un cambio fuerte de energia despues del minimo pasa a primera persona`() {
        val m = ModoDeVista()
        repeat(60 * 25) { m.avanzar(CUADRO, 0.1f) }
        var cuadros = 0
        while (!m.transitando && cuadros < 60 * 5) {
            m.avanzar(CUADRO, 1f)
            cuadros++
        }
        assertTrue(m.transitando)
        assertTrue(m.enPrimeraPersona)
    }

    @Test fun `la transicion dura segundo y medio y la mezcla sube sin saltos`() {
        val m = ModoDeVista()
        m.forzarCambio()
        val valores = ArrayList<Float>()
        var cuadros = 0
        while (m.transitando) {
            m.avanzar(CUADRO, 0.5f)
            valores.add(m.mezcla)
            cuadros++
        }
        assertEquals(ModoDeVista.SEGUNDOS_DE_CAMBIO, cuadros * CUADRO, 0.05f)
        for (i in 1 until valores.size) {
            assertTrue(valores[i] >= valores[i - 1])
            assertTrue(valores[i] - valores[i - 1] < 0.1f)
        }
        assertEquals(1f, m.mezcla, 0f)
    }

    @Test fun `sin cambios de energia igual cambia al llegar al maximo y vuelve`() {
        val m = ModoDeVista()
        var cuadros = 0
        while (!m.enPrimeraPersona && cuadros < 60 * 90) {
            m.avanzar(CUADRO, 0.5f)
            cuadros++
        }
        assertTrue(m.enPrimeraPersona)
        assertTrue(cuadros / 60f in ModoDeVista.MAXIMO_EN_EL_MODO - 1f..ModoDeVista.MAXIMO_EN_EL_MODO + 3f)
        while (m.transitando) m.avanzar(CUADRO, 0.5f)
        cuadros = 0
        while (m.enPrimeraPersona && cuadros < 60 * 90) {
            m.avanzar(CUADRO, 0.5f)
            cuadros++
        }
        assertFalse(m.enPrimeraPersona)
    }

    @Test fun `forzarCambio durante una transicion no hace nada y reiniciar vuelve de lado`() {
        val m = ModoDeVista()
        m.forzarCambio()
        m.avanzar(0.5f, 0.5f)
        m.forzarCambio()
        assertTrue(m.enPrimeraPersona)
        m.reiniciar()
        assertFalse(m.enPrimeraPersona)
        assertFalse(m.transitando)
        assertEquals(0f, m.mezcla, 0f)
    }
}
