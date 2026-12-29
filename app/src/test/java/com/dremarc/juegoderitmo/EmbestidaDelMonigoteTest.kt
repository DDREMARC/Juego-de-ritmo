package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmbestidaDelMonigoteTest {
    private val cuadro = 1f / 60f

    @Test fun `empieza sin desplazamiento y lista`() {
        val e = EmbestidaDelMonigote()
        assertTrue(e.puede)
        assertEquals(0f, e.x, 0f)
    }

    @Test fun `la rafaga llega a la distancia en su tiempo`() {
        val e = EmbestidaDelMonigote()
        assertTrue(e.iniciar())
        var t = 0f
        while (t < EmbestidaDelMonigote.SEGUNDOS_DE_RAFAGA + 0.02f) {
            e.avanzar(cuadro)
            t += cuadro
        }
        assertEquals(EmbestidaDelMonigote.DISTANCIA, e.x, 0.02f)
        assertFalse(e.enRafaga)
    }

    @Test fun `no se puede repetir hasta que termina el enfriamiento`() {
        val e = EmbestidaDelMonigote()
        assertTrue(e.iniciar())
        assertFalse(e.iniciar())
        var t = 0f
        while (t < EmbestidaDelMonigote.ENFRIAMIENTO_S - 0.05f) {
            e.avanzar(cuadro)
            t += cuadro
        }
        assertFalse(e.puede)
        assertFalse(e.iniciar())
        repeat(10) { e.avanzar(cuadro) }
        assertTrue(e.puede)
        assertTrue(e.iniciar())
    }

    @Test fun `vuelve al sitio antes de que se pueda repetir`() {
        val e = EmbestidaDelMonigote()
        e.iniciar()
        var t = 0f
        while (!e.puede) {
            e.avanzar(cuadro)
            t += cuadro
            assertTrue(t < 10f)
        }
        assertEquals(0f, e.x, 1e-4f)
    }

    @Test fun `el retorno es mas lento que el mundo y nunca se vuelve a pisar un obstaculo ya pasado`() {
        val minimaDelMundo = MundoLateral.VELOCIDAD * 0.5f
        assertTrue(EmbestidaDelMonigote.VELOCIDAD_DE_RETORNO < minimaDelMundo)
        val e = EmbestidaDelMonigote()
        e.iniciar()
        var xObstaculo = 0.6f
        var xAntes = Float.NaN
        repeat(60 * 4) {
            e.avanzar(cuadro)
            xObstaculo -= minimaDelMundo * cuadro
            val relativo = xObstaculo - (MundoLateral.X_JUGADOR + e.x)
            if (!xAntes.isNaN()) assertTrue(relativo <= xAntes + 1e-6f)
            xAntes = relativo
        }
    }

    @Test fun `el desplazamiento en milisegundos sigue a la velocidad del mundo`() {
        val e = EmbestidaDelMonigote()
        e.iniciar()
        repeat(60) { e.avanzar(cuadro) }
        val x = e.x
        assertEquals(x / 0.22 * 1000.0, e.desplazamientoEnMs(0.22f), 1e-3)
        assertEquals(0.0, e.desplazamientoEnMs(0f), 0.0)
    }

    @Test fun `reiniciar lo deja listo`() {
        val e = EmbestidaDelMonigote()
        e.iniciar()
        repeat(10) { e.avanzar(cuadro) }
        e.reiniciar()
        assertTrue(e.puede)
        assertEquals(0f, e.x, 0f)
    }
}
