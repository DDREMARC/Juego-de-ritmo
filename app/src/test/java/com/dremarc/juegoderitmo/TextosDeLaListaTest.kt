package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextosDeLaListaTest {
    @Test fun `los puntos se separan de a tres`() {
        assertEquals("0", TextosDeLaLista.puntos(0))
        assertEquals("999", TextosDeLaLista.puntos(999))
        assertEquals("1 000", TextosDeLaLista.puntos(1000))
        assertEquals("12 345", TextosDeLaLista.puntos(12345))
        assertEquals("1 234 567", TextosDeLaLista.puntos(1234567))
    }

    @Test fun `los textos de la fila`() {
        assertEquals("—", TextosDeLaLista.porcentaje(-1))
        assertEquals("72 %", TextosDeLaLista.porcentaje(72))
        assertEquals("", TextosDeLaLista.veces(0))
        assertEquals("1 vez", TextosDeLaLista.veces(1))
        assertEquals("4 veces", TextosDeLaLista.veces(4))
        assertEquals("Ana · hoy", TextosDeLaLista.linea("Ana", "hoy"))
        assertEquals("hoy", TextosDeLaLista.linea("", "hoy"))
        assertEquals("Sonando ahora · Spotify · Ana", TextosDeLaLista.sonando("Spotify", "Ana"))
        assertEquals("Sonando ahora", TextosDeLaLista.sonando("", ""))
        assertEquals("3 canciones · Se guarda el nombre y el ritmo, nunca el audio", TextosDeLaLista.pie(3))
        assertEquals("1 canción · Se guarda el nombre y el ritmo, nunca el audio", TextosDeLaLista.pie(1))
        assertEquals("Borrar: nunca", TextosDeLaLista.borrarDe(0))
        assertEquals("Borrar: 1 año", TextosDeLaLista.borrarDe(4))
        assertEquals("Monigote · racha 52", TextosDeLaLista.recordEnFila(4, 52))
    }

    @Test fun `el mejor record entre modos`() {
        var guardado = ""
        val r = RecordsDeCanciones(object : AlmacenDeRecords {
            override fun leer() = guardado
            override fun escribir(texto: String) { guardado = texto }
        })
        val salida = IntArray(3)
        assertFalse(r.mejorDe(7L, 200000, salida))
        r.registrar(7L, 200000, 0, 100, 5)
        r.registrar(7L, 200000, 4, 900, 30)
        r.registrar(7L, 200000, 2, 400, 90)
        r.registrar(8L, 200000, 1, 5000, 1)
        assertTrue(r.mejorDe(7L, 200000, salida))
        assertEquals(4, salida[0])
        assertEquals(900, salida[1])
        assertEquals(30, salida[2])
    }

    @Test fun `la confirmacion pide borrado en dos pasos`() {
        val c = ConfirmacionDeBorrado()
        c.preguntar(1L, 1000, "a", "b")
        assertFalse(c.confirmando)
        c.pedirBorrado()
        assertTrue(c.borrando && c.confirmando)
        c.volver()
        assertFalse(c.confirmando)
        c.pedirRecaptura()
        assertTrue(c.recapturando)
        assertTrue(c.confirmar())
        assertFalse(c.abierta || c.recapturando || c.borrando)
    }
}

class TextosDePuntajesTest {
    @Test fun `los textos de la pantalla de puntajes`() {
        assertEquals("Puntajes", TextosDeLaLista.TITULO_DE_PUNTAJES)
        assertEquals("Puntajes", TextosDeLaLista.BOTON_DE_PUNTAJES)
        assertEquals("Tu mejor", TextosDeLaLista.TU_MEJOR)
        assertEquals("Canción borrada", TextosDeLaLista.CANCION_BORRADA)
        assertEquals("Todavía no tienes puntajes. ¡Juega una canción!", TextosDeLaLista.SIN_PUNTAJES)
    }
}
