package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BotonDeVolverTest {
    @Test fun `no sale mientras suena musica`() {
        val b = BotonDeVolver()
        repeat(600) { b.avanzar(0.1f, true, false) }
        assertFalse(b.visible)
    }

    @Test fun `sale tras dos segundos de silencio`() {
        val b = BotonDeVolver()
        b.avanzar(1.9f, true, true)
        assertFalse(b.visible)
        b.avanzar(0.2f, true, true)
        assertTrue(b.visible)
    }

    @Test fun `un hueco corto no lo muestra`() {
        val b = BotonDeVolver()
        b.avanzar(1.5f, true, true)
        b.avanzar(0.1f, true, false)
        b.avanzar(1.5f, true, true)
        assertFalse(b.visible)
    }

    @Test fun `se esconde al volver la musica`() {
        val b = BotonDeVolver()
        b.avanzar(3f, true, true)
        assertTrue(b.visible)
        b.avanzar(0.016f, true, false)
        assertFalse(b.visible)
    }

    @Test fun `no sale fuera de la partida`() {
        val b = BotonDeVolver()
        b.avanzar(10f, false, true)
        assertFalse(b.visible)
    }

    @Test fun `no vuelve solo y el silencio previo no cuenta`() {
        val b = BotonDeVolver()
        b.avanzar(10f, false, true)
        b.avanzar(1f, true, true)
        assertFalse(b.visible)
    }

    @Test fun `el toque se consume solo si esta visible y dentro`() {
        val b = BotonDeVolver()
        assertFalse(b.consumeElToque(100f, 100f, 100f, 100f, 50f, 20f))
        b.avanzar(3f, true, true)
        assertTrue(b.consumeElToque(100f, 100f, 100f, 100f, 50f, 20f))
        assertTrue(b.consumeElToque(140f, 110f, 100f, 100f, 50f, 20f))
        assertFalse(b.consumeElToque(200f, 100f, 100f, 100f, 50f, 20f))
        assertFalse(b.consumeElToque(100f, 160f, 100f, 100f, 50f, 20f))
    }

    @Test fun `salir del juego lleva al menu solo desde el juego`() {
        val m = EstadoDeMenu()
        assertFalse(m.salirDelJuego())
        m.jugar()
        assertFalse(m.salirDelJuego())
        m.avanzar(1f, FaseDePartida.CALMA)
        assertEquals(Pantalla.JUEGO, m.pantalla)
        assertTrue(m.salirDelJuego())
        assertEquals(Pantalla.MENU, m.pantalla)
        assertFalse(m.jugando)
        assertFalse(m.aceptaToques)
        m.avanzar(1f, FaseDePartida.CALMA)
        assertTrue(m.aceptaToques)
    }

    @Test fun `un toque corto no sale`() {
        val b = BotonDeVolver()
        b.avanzar(3f, true, true)
        assertFalse(b.mantener(0.2f))
        b.soltar()
        assertFalse(b.mantener(0.2f))
        assertEquals(0.4f, b.progreso, 0.001f)
    }

    @Test fun `mantener medio segundo sale y el progreso sube`() {
        val b = BotonDeVolver()
        b.avanzar(3f, true, true)
        assertFalse(b.mantener(0.25f))
        assertEquals(0.5f, b.progreso, 0.001f)
        assertTrue(b.mantener(0.3f))
        assertEquals(1f, b.progreso, 0.001f)
    }

    @Test fun `soltar reinicia el progreso`() {
        val b = BotonDeVolver()
        b.avanzar(3f, true, true)
        b.mantener(0.4f)
        b.soltar()
        assertEquals(0f, b.progreso, 0f)
    }

    @Test fun `si el boton se esconde la retencion se pierde`() {
        val b = BotonDeVolver()
        b.avanzar(3f, true, true)
        b.mantener(0.4f)
        b.avanzar(0.1f, true, false)
        assertFalse(b.mantener(0.4f))
        assertEquals(0f, b.progreso, 0f)
    }
}
