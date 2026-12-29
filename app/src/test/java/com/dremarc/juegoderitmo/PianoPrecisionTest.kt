package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PianoPrecisionTest {
    @Test fun `un salto atras al principio de la cancion es un reinicio`() {
        assertTrue(DetectorDeReinicio.esReinicio(177_000L, 400L))
        assertTrue(DetectorDeReinicio.esReinicio(60_000L, 2_900L))
        assertFalse(DetectorDeReinicio.esReinicio(60_000L, 40_000L))
        assertFalse(DetectorDeReinicio.esReinicio(2_000L, 0L))
        assertFalse(DetectorDeReinicio.esReinicio(177_000L, 5_000L))
        assertFalse(DetectorDeReinicio.esReinicio(-1L, 100L))
        assertFalse(DetectorDeReinicio.esReinicio(10_000L, -1L))
    }

    @Test fun `el reloj avisa del salto y solo en ese cuadro`() {
        val r = RelojDeLaCancion()
        r.avanzar(10_000L, 0.0)
        assertFalse(r.salto)
        r.avanzar(10_016L, 16.0)
        assertFalse(r.salto)
        r.avanzar(500L, 32.0)
        assertTrue(r.salto)
        r.avanzar(516L, 48.0)
        assertFalse(r.salto)
    }

    @Test fun `la memoria detecta el reinicio con pocos segundos al final y vuelve a abrir la cancion`() {
        val almacen = AlmacenEnMemoria()
        val primera = Escena2(almacen = almacen, duracionMs = 70_000L)
        primera.conMemoria = true
        primera.tocando = false
        primera.correr(66f)
        val abiertasAntes = almacen.escrituras
        primera.posicion = 300.0
        primera.correr(1f)
        assertTrue(almacen.escrituras > abiertasAntes)
        assertTrue(primera.memoria.grabando)
        assertTrue(primera.memoria.cancionConocida)
    }

    @Test fun `una cancion conocida solo muestra notas con la caida completa desde arriba`() {
        val almacen = AlmacenEnMemoria()
        val primera = Escena2(almacen = almacen)
        primera.conMemoria = true
        primera.tocando = false
        primera.correr(70f)
        primera.memoria.alPausar()
        val segunda = Escena2(almacen = almacen, inicioDeCancionMs = 30_000.0)
        segunda.conMemoria = true
        segunda.tocando = false
        segunda.hastaJugando()
        val vistas = HashSet<Long>()
        var maximo = 0f
        var guardadas = 0
        repeat(60 * 20) {
            segunda.cuadro()
            val p = segunda.partida
            if (p.fuenteDeLasCaidas != Partida.FUENTE_GUARDADAS) return@repeat
            for (i in 0 until p.cantidadDeNotasCayendo) {
                val clave = p.teclaDeNotaCayendo(i) * 10_000_000L + (p.objetivoDeNotaCayendoMs(i) / 50).toLong()
                if (!vistas.add(clave)) continue
                guardadas++
                maximo = maxOf(maximo, p.progresoDeNotaCayendo(i))
            }
        }
        assertTrue(guardadas > 0)
        assertTrue("progreso inicial $maximo", maximo < 0.15f)
    }

    @Test fun `una nota guardada que vence sin tocar no cuesta vida ni rompe la racha`() {
        val j = JuegoDeNotas()
        assertTrue(j.agregarCaida(0, 1000.0, 1000.0, deMemoria = true))
        j.avanzar(1000.0 + JuegoDeNotas.VENTANA_BIEN_MS + 100.0)
        assertEquals(0, j.fallos)
        assertFalse(j.falloAhora)
    }

    @Test fun `una nota de oido que vence sin tocar si cuenta como fallo`() {
        val j = JuegoDeNotas()
        assertTrue(j.agregarCaida(0, 1000.0, 1000.0, deMemoria = false))
        j.avanzar(1000.0 + JuegoDeNotas.VENTANA_BIEN_MS + 100.0)
        assertEquals(1, j.fallos)
    }
}
