package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JuegoDeNotasTest {
    @Test fun `un toque justo es perfecto y uno cerca es bien`() {
        val j = JuegoDeNotas()
        j.agregar(1, 1000.0)
        j.agregar(2, 2000.0)
        assertEquals(Acierto.PERFECTO, j.tocar(1, 1030.0))
        assertEquals(Acierto.BIEN, j.tocar(2, 2160.0))
        assertEquals(2, j.aciertos)
        assertEquals(2, j.racha)
    }

    @Test fun `un toque lejos o en otro carril no cuenta`() {
        val j = JuegoDeNotas()
        j.agregar(1, 1000.0)
        assertEquals(Acierto.NADA, j.tocar(1, 1300.0))
        assertEquals(Acierto.NADA, j.tocar(0, 1000.0))
        assertEquals(0, j.aciertos)
    }

    @Test fun `un toque sin nota no rompe la racha`() {
        val j = JuegoDeNotas()
        j.agregar(0, 1000.0)
        j.agregar(0, 2000.0)
        assertEquals(Acierto.PERFECTO, j.tocar(0, 1000.0))
        assertEquals(1, j.racha)
        assertEquals(Acierto.NADA, j.tocar(3, 1500.0))
        assertEquals(1, j.racha)
        assertEquals(1, j.mejorRacha)
    }

    @Test fun `romper la racha la deja en cero`() {
        val j = JuegoDeNotas()
        j.acertarSinNota()
        j.acertarSinNota()
        j.romperRacha()
        assertEquals(0, j.racha)
        assertEquals(2, j.mejorRacha)
    }

    @Test fun `una nota se acierta una sola vez`() {
        val j = JuegoDeNotas()
        j.agregar(0, 1000.0)
        assertEquals(Acierto.PERFECTO, j.tocar(0, 1000.0))
        assertEquals(Acierto.NADA, j.tocar(0, 1005.0))
        assertEquals(1, j.aciertos)
    }

    @Test fun `una nota que se deja pasar rompe la racha sin otro costo`() {
        val j = JuegoDeNotas()
        j.agregar(0, 1000.0)
        j.agregar(1, 2000.0)
        j.tocar(0, 1000.0)
        assertEquals(1, j.racha)
        j.avanzar(2300.0)
        assertTrue(j.falloAhora)
        assertEquals(1, j.fallos)
        assertEquals(0, j.racha)
        assertEquals(1, j.mejorRacha)
    }

    @Test fun `el fallo se avisa un solo cuadro`() {
        val j = JuegoDeNotas()
        j.agregar(0, 1000.0)
        j.avanzar(1300.0)
        assertTrue(j.falloAhora)
        j.avanzar(1316.0)
        assertFalse(j.falloAhora)
    }

    @Test fun `no se repiten notas del mismo carril casi al mismo tiempo ni se pasa de la capacidad`() {
        val j = JuegoDeNotas()
        assertTrue(j.agregar(0, 1000.0))
        assertFalse(j.agregar(0, 1050.0))
        for (i in 0 until 120) j.agregar(i % 4, 2000.0 + i * 200.0)
        assertTrue(j.cantidad <= 48)
    }

    @Test fun `quitar una nota pendiente la saca de la lista`() {
        val j = JuegoDeNotas()
        j.agregar(2, 1000.0)
        j.agregar(0, 1500.0)
        assertTrue(j.quitarPendiente(2, 900.0))
        assertFalse(j.quitarPendiente(2, 900.0))
        assertEquals(1, j.cantidad)
        assertEquals(0, j.carril(0))
    }

    @Test fun `las notas viejas salen de la lista`() {
        val j = JuegoDeNotas()
        j.agregar(0, 1000.0)
        j.tocar(0, 1000.0)
        j.avanzar(1100.0)
        assertEquals(1, j.cantidad)
        j.avanzar(2000.0)
        assertEquals(0, j.cantidad)
    }

    @Test fun `con dos notas cercanas elige la mas cercana al toque`() {
        val j = JuegoDeNotas()
        j.agregar(0, 1000.0)
        j.agregar(0, 1300.0)
        assertEquals(Acierto.BIEN, j.tocar(0, 1190.0))
        j.avanzar(1190.0)
        var pendientes = 0
        for (i in 0 until j.cantidad) if (j.estado(i) == JuegoDeNotas.PENDIENTE) pendientes++
        assertEquals(1, pendientes)
        assertEquals(1000.0, (0 until j.cantidad).first { j.estado(it) == JuegoDeNotas.PENDIENTE }.let { j.tiempo(it) }, 0.1)
    }

    @Test fun `una nota de la tecla anterior que pasa sin tocar no quita vida ni rompe la racha`() {
        val j = JuegoDeNotas()
        j.carrilLiderAhora = 0
        j.agregar(0, 1000.0)
        j.agregar(0, 500.0)
        assertEquals(Acierto.PERFECTO, j.tocar(0, 500.0))
        assertEquals(1, j.racha)
        j.carrilLiderAhora = 2
        j.avanzar(1400.0)
        assertFalse(j.falloAhora)
        assertEquals(0, j.fallos)
        assertEquals(1, j.racha)
        assertEquals(JuegoDeNotas.NEUTRA, (0 until j.cantidad).map { j.estado(it) }.first { it == JuegoDeNotas.NEUTRA })
    }

    @Test fun `una nota de la tecla anterior que se toca todavia cuenta como acierto`() {
        val j = JuegoDeNotas()
        j.carrilLiderAhora = 0
        j.agregar(0, 1000.0)
        j.carrilLiderAhora = 2
        assertEquals(Acierto.PERFECTO, j.tocar(0, 1010.0))
        j.avanzar(1400.0)
        assertEquals(1, j.aciertos)
        assertEquals(0, j.fallos)
    }

    @Test fun `una nota que no se toca en la tecla actual sigue quitando vida`() {
        val j = JuegoDeNotas()
        j.carrilLiderAhora = 2
        j.agregar(2, 1000.0)
        j.avanzar(1400.0)
        assertTrue(j.falloAhora)
        assertEquals(1, j.fallos)
        assertEquals(2, j.carrilDelFallo)
    }

    @Test fun `sin lider conocido una nota perdida sigue quitando vida`() {
        val j = JuegoDeNotas()
        j.agregar(1, 1000.0)
        j.carrilLiderAhora = 2
        j.avanzar(1400.0)
        assertEquals(1, j.fallos)
    }

    @Test fun `una nota creada en una tecla que no mandaba sigue quitando vida`() {
        val j = JuegoDeNotas()
        j.carrilLiderAhora = 2
        j.agregar(0, 1000.0)
        j.avanzar(1400.0)
        assertEquals(1, j.fallos)
    }

    @Test fun `quitar una caida del medio conserva las marcas del lider de las demas`() {
        val j = JuegoDeNotas()
        j.carrilLiderAhora = 0
        j.agregarCaida(0, 1000.0, 1.0)
        j.agregarCaida(1, 1010.0, 2.0)
        j.agregarCaida(0, 1200.0, 3.0)
        assertTrue(j.quitarCaida(0, 1.0))
        assertEquals(2, j.cantidad)
        j.carrilLiderAhora = 2
        j.avanzar(1480.0)
        assertEquals(1, j.carril(0))
        assertEquals(JuegoDeNotas.FALLADA, j.estado(0))
        assertEquals(0, j.carril(1))
        assertEquals(JuegoDeNotas.NEUTRA, j.estado(1))
        assertEquals(1, j.fallos)
    }

    @Test fun `dos notas simultaneas en teclas distintas se juzgan cada una por su carril`() {
        val j = JuegoDeNotas()
        j.agregar(0, 1000.0)
        j.agregar(2, 1000.0)
        assertEquals(Acierto.PERFECTO, j.tocar(2, 1000.0))
        assertEquals(2, j.carrilDelAcierto)
        assertEquals(Acierto.PERFECTO, j.tocar(0, 1010.0))
        assertEquals(0, j.carrilDelAcierto)
        assertEquals(2, j.aciertos)
        assertEquals(2, j.racha)
    }

    @Test fun `una nota guardada de una tecla que dejo de estar activa no cuesta y las demas siguen contando`() {
        val j = JuegoDeNotas()
        j.agregarCaida(1, 1000.0, 1000.0, 100.0, true)
        j.agregarCaida(2, 1000.0, 1000.0, 100.0, true)
        assertEquals(Acierto.PERFECTO, j.tocar(2, 1000.0, 100.0))
        j.avanzar(1400.0)
        assertEquals(0, j.fallos)
        assertEquals(0, j.racha)
        assertEquals(1, j.mejorRacha)
        assertFalse(j.falloDelCarrilAhora[1])
    }

    @Test fun `una nota guardada que caduca sin tocar no quita vida pero rompe la racha`() {
        val j = JuegoDeNotas()
        j.agregarCaida(0, 500.0, 1.0, 100.0, true)
        j.agregarCaida(0, 1000.0, 2.0, 100.0, true)
        assertEquals(Acierto.PERFECTO, j.tocar(0, 500.0, 100.0))
        assertEquals(1, j.racha)
        j.avanzar(1400.0)
        assertFalse(j.falloAhora)
        assertEquals(0, j.fallos)
        assertEquals(0, j.racha)
    }

    @Test fun `un fallo normal se marca solo en su carril`() {
        val j = JuegoDeNotas()
        j.agregar(0, 1000.0)
        j.agregar(2, 1000.0)
        j.tocar(0, 1000.0)
        j.avanzar(1400.0)
        assertTrue(j.falloDelCarrilAhora[2])
        assertFalse(j.falloDelCarrilAhora[0])
        assertEquals(1, j.fallos)
    }
}
