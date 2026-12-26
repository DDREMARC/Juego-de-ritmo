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

    @Test fun `un cambio fuerte de energia despues del minimo queda pendiente hasta que se pueda`() {
        val m = ModoDeVista()
        repeat(60 * 25) { m.avanzar(CUADRO, 0.1f) }
        var cuadros = 0
        while (!m.pendiente && cuadros < 60 * 5) {
            m.avanzar(CUADRO, 1f)
            cuadros++
        }
        assertTrue(m.pendiente)
        assertFalse(m.transitando)
        assertFalse(m.enPrimeraPersona)
        repeat(60 * 3) { m.avanzar(CUADRO, 1f) }
        assertFalse(m.transitando)
        m.comenzarCambio()
        assertTrue(m.transitando)
        assertTrue(m.enPrimeraPersona)
        assertFalse(m.pendiente)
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

    @Test fun `sin cambios de energia nunca cambia solo por el paso del tiempo`() {
        val m = ModoDeVista()
        repeat(60 * 600) { m.avanzar(CUADRO, 0.5f) }
        assertFalse(m.enPrimeraPersona)
        assertFalse(m.transitando)
    }

    @Test fun `con cambios de energia recorre orbe, primera persona, ola, monigote y otra vez orbe`() {
        val m = ModoDeVista()
        val vistas = ArrayList<Escena>()
        repeat(4) {
            repeat(60 * 25) { m.avanzar(CUADRO, 0.1f) }
            var cuadros = 0
            while (!m.pendiente && cuadros < 60 * 10) {
                m.avanzar(CUADRO, 1f)
                cuadros++
            }
            assertTrue(m.pendiente)
            m.comenzarCambio()
            vistas.add(m.escena)
            while (m.transitando) m.avanzar(CUADRO, 0.1f)
            repeat(60 * 12) { m.avanzar(CUADRO, 1f) }
        }
        assertEquals(listOf(Escena.PRIMERA_PERSONA, Escena.OLA, Escena.MONIGOTE, Escena.ORBE), vistas)
    }

    @Test fun `de primera persona a lado la mezcla baja sin saltos`() {
        val m = ModoDeVista()
        m.forzarCambio()
        while (m.transitando) m.avanzar(CUADRO, 0.5f)
        m.volverDeLado()
        val valores = ArrayList<Float>()
        while (m.transitando) {
            m.animar(CUADRO)
            valores.add(m.mezcla)
        }
        for (i in 1 until valores.size) {
            assertTrue(valores[i] <= valores[i - 1])
            assertTrue(valores[i - 1] - valores[i] < 0.1f)
        }
        assertEquals(0f, m.mezcla, 0f)
        assertEquals(0f, m.mezclaOla, 0f)
    }

    @Test fun `de primera persona a ola una vista se apaga mientras la otra se enciende`() {
        val m = ModoDeVista()
        m.forzarCambio()
        while (m.transitando) m.animar(CUADRO)
        m.forzarCambio()
        assertEquals(Escena.OLA, m.escena)
        var anteriorFp = m.mezcla
        var anteriorOla = m.mezclaOla
        while (m.transitando) {
            m.animar(CUADRO)
            assertTrue(m.mezcla <= anteriorFp)
            assertTrue(m.mezclaOla >= anteriorOla)
            anteriorFp = m.mezcla
            anteriorOla = m.mezclaOla
        }
        assertEquals(0f, m.mezcla, 0f)
        assertEquals(1f, m.mezclaOla, 0f)
        assertTrue(m.enOla)
    }

    @Test fun `una subida pequena de energia no cambia la vista`() {
        val m = ModoDeVista()
        repeat(60 * 30) { m.avanzar(CUADRO, 0.5f) }
        repeat(60 * 30) { m.avanzar(CUADRO, 0.65f) }
        assertFalse(m.transitando)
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
        assertFalse(m.pendiente)
        assertEquals(0f, m.mezcla, 0f)
    }

    @Test fun `reiniciar a mitad del cambio deja todo en la vista de lado`() {
        val m = ModoDeVista()
        m.forzarCambio()
        repeat(40) { m.avanzar(CUADRO, 0.5f) }
        assertTrue(m.mezcla > 0f && m.mezcla < 1f)
        m.reiniciar()
        assertEquals(0f, m.mezcla, 0f)
        repeat(60 * 3) { m.avanzar(CUADRO, 0.5f) }
        assertFalse(m.transitando)
    }

    @Test fun `volverDeLado desde primera persona anima de regreso y deja la vista de lado`() {
        val m = ModoDeVista()
        m.forzarCambio()
        while (m.transitando) m.avanzar(CUADRO, 0.5f)
        assertEquals(1f, m.mezcla, 0f)
        m.volverDeLado()
        assertTrue(m.transitando)
        val valores = ArrayList<Float>()
        while (m.transitando) {
            m.animar(CUADRO)
            valores.add(m.mezcla)
        }
        for (i in 1 until valores.size) assertTrue(valores[i] <= valores[i - 1])
        assertEquals(0f, m.mezcla, 0f)
        assertFalse(m.enPrimeraPersona)
    }

    @Test fun `volverDeLado a mitad de ir a primera persona espera a llegar y regresa`() {
        val m = ModoDeVista()
        m.forzarCambio()
        repeat(30) { m.animar(CUADRO) }
        m.volverDeLado()
        var cuadros = 0
        while ((m.transitando || m.enPrimeraPersona) && cuadros < 60 * 10) {
            m.animar(CUADRO)
            cuadros++
        }
        assertFalse(m.enPrimeraPersona)
        assertEquals(0f, m.mezcla, 0f)
    }

    @Test fun `volverDeLado cancela un cambio pendiente y animar no dispara cambios por energia`() {
        val m = ModoDeVista()
        repeat(60 * 25) { m.avanzar(CUADRO, 0.1f) }
        while (!m.pendiente) m.avanzar(CUADRO, 1f)
        m.volverDeLado()
        assertFalse(m.pendiente)
        val n = ModoDeVista()
        repeat(60 * 100) { n.animar(CUADRO) }
        assertFalse(n.pendiente)
        assertFalse(n.transitando)
    }
}
