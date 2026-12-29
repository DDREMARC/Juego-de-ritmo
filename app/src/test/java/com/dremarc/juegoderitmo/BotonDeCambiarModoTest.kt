package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BotonDeCambiarModoTest {
    @Test fun `sale tras 45 segundos en el modo`() {
        val b = BotonDeCambiarModo()
        b.avanzar(44.9f, true, false, false)
        assertFalse(b.visible)
        b.avanzar(45.1f, true, false, false)
        assertTrue(b.visible)
    }

    @Test fun `no sale fuera del juego ni mientras cambia de modo`() {
        val b = BotonDeCambiarModo()
        b.avanzar(60f, false, false, false)
        assertFalse(b.visible)
        b.avanzar(60f, true, true, false)
        assertFalse(b.visible)
    }

    @Test fun `con el modo fijo sigue visible aunque el modo sea nuevo`() {
        val b = BotonDeCambiarModo()
        b.avanzar(1f, true, false, true)
        assertTrue(b.visible)
    }

    @Test fun `hay que mantener medio segundo y soltar reinicia`() {
        val b = BotonDeCambiarModo()
        b.avanzar(50f, true, false, false)
        assertFalse(b.mantener(0.3f))
        b.soltar()
        assertEquals(0f, b.progreso, 0f)
        assertFalse(b.mantener(0.3f))
        assertTrue(b.mantener(0.3f))
    }

    @Test fun `el toque se consume solo si es visible y esta dentro`() {
        val b = BotonDeCambiarModo()
        assertFalse(b.consumeElToque(100f, 100f, 100f, 100f, 50f, 20f))
        b.avanzar(50f, true, false, false)
        assertTrue(b.consumeElToque(100f, 100f, 100f, 100f, 50f, 20f))
        assertFalse(b.consumeElToque(300f, 100f, 100f, 100f, 50f, 20f))
    }

    @Test fun `la division alterna los golpes en vivo entre el carril 1 y el 3 y reinicia en 1`() {
        val d = DivisionDeMedios()
        assertEquals(1, d.siguienteEnVivo())
        assertEquals(3, d.siguienteEnVivo())
        assertEquals(1, d.siguienteEnVivo())
        d.reiniciar()
        assertEquals(1, d.siguienteEnVivo())
    }
}
