package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RachaYCapturaTest {
    private fun segundaVuelta(): Escena2 {
        val almacen = AlmacenEnMemoria()
        val primera = Escena2(almacen = almacen)
        primera.conMemoria = true
        primera.tocando = false
        primera.correr(70f)
        primera.memoria.alPausar()
        val segunda = Escena2(almacen = almacen)
        segunda.conMemoria = true
        segunda.hastaJugando()
        segunda.correr(15f)
        return segunda
    }

    @Test fun `todo Bad mostrado rompe la racha en cancion guardada`() {
        val e = segundaVuelta()
        e.tocando = false
        val tocadas = HashSet<Long>()
        var bads = 0
        var mejor = 0
        var cuadros = 0
        repeat(60 * 40) {
            e.cuadro()
            cuadros++
            val p = e.partida
            if (p.falloDeNotaAhora) {
                bads++
                assertEquals("racha tras Bad en cuadro $cuadros", 0, p.notas.racha)
            }
            if (p.notas.racha > mejor) mejor = p.notas.racha
            for (i in 0 until p.cantidadDeNotasCayendo) {
                val clave = p.teclaDeNotaCayendo(i) * 10_000_000L + (p.objetivoDeNotaCayendoMs(i) / 50).toLong()
                if (p.estadoDeNotaCayendo(i) == NotaPredicha.FALLIDA) continue
                if (p.progresoDeNotaCayendo(i) >= 0.995f && p.estadoDeNotaCayendo(i) != Partida.TOCADA && tocadas.add(clave)) p.tocarNota(p.teclaDeNotaCayendo(i))
            }
            if (cuadros % 97 == 0 || cuadros % 97 == 9 || cuadros % 97 == 18) p.tocarNota(2)
        }
        assertTrue("bads $bads", bads >= 3)
        assertTrue("mejor $mejor", mejor >= 2)
    }

    @Test fun `la mejor racha final incluye la racha de notas`() {
        val e = Escena2()
        e.hastaJugando()
        e.correr(40f)
        val p = e.partida
        assertTrue(p.notas.mejorRacha > 0)
        assertTrue(p.mejorRachaFinal >= p.notas.mejorRacha)
        assertEquals(maxOf(p.mejorRacha, p.notas.mejorRacha), p.mejorRachaFinal)
    }

    @Test fun `la mejor racha de notas sobrevive a un Bad y al final`() {
        val j = JuegoDeNotas()
        for (i in 0 until 4) {
            j.agregar(0, i * 500.0)
            j.tocar(0, i * 500.0)
        }
        j.romperRacha()
        assertEquals(0, j.racha)
        assertEquals(4, j.mejorRacha)
    }

    @Test fun `el final de la cancion cierra la cola y llega a 100`() {
        val r = RegistroDeNotas()
        r.iniciar(213_400L)
        var t = 0L
        while (t <= 209_000L) {
            r.alPosicion(t)
            t += 500L
        }
        assertTrue(r.porcentaje() < 100)
        while (t <= 211_000L) {
            r.alPosicion(t)
            t += 500L
        }
        assertEquals(100, r.porcentaje())
    }

    @Test fun `una cancion cortada lejos del final no se completa`() {
        val r = RegistroDeNotas()
        r.iniciar(213_400L)
        var t = 0L
        while (t <= 150_000L) {
            r.alPosicion(t)
            t += 500L
        }
        r.cortar()
        r.cerrarCola()
        assertTrue(r.porcentaje() in 1..99)
    }

    @Test fun `la pista que termina a 3 s del final cierra la cola al cerrar`() {
        val r = RegistroDeNotas()
        r.iniciar(213_400L)
        var t = 0L
        while (t <= 210_500L) {
            r.alPosicion(t)
            t += 500L
        }
        r.cortar()
        r.cerrarCola()
        assertEquals(100, r.porcentaje())
    }

    @Test fun `un salto al final sin pasar por la cancion no la completa`() {
        val r = RegistroDeNotas()
        r.iniciar(213_400L)
        r.alPosicion(1_000L)
        r.alPosicion(211_000L)
        assertTrue(r.porcentaje() < 5)
    }

    @Test fun `un agudo sostenido bajo cuenta como largo`() {
        val u = UmbralDeSostenido()
        val r = RegistroDeNotas()
        r.iniciar(60_000L)
        r.onHit(1000L, 2)
        u.nuevoGolpe(2)
        var t = 1000L
        while (t <= 2200L) {
            r.alNivel(t, 2, u.alto(2, if (t < 1100L) 0.4f else 0.3f))
            t += 20L
        }
        r.alNivel(2400L, 2, u.alto(2, 0.05f))
        r.alNivel(2500L, 2, u.alto(2, 0.05f))
        val n = r.aNotas()
        assertTrue("dur ${n.duracionMs(0)}", n.duracionMs(0) >= NotasGuardadas.MIN_SOSTENIDA_MS)
    }

    @Test fun `un medio que cae rapido tras el golpe no es largo`() {
        val u = UmbralDeSostenido()
        u.nuevoGolpe(1)
        assertTrue(u.alto(1, 1f))
        assertFalse(u.alto(1, 0.4f))
        assertFalse(u.alto(1, 0.2f))
    }

    @Test fun `el ruido bajo no cuenta como sostenido y los graves conservan el umbral`() {
        val u = UmbralDeSostenido()
        u.nuevoGolpe(2)
        assertFalse(u.alto(2, 0.1f))
        assertFalse(u.alto(2, 0.2f))
        u.nuevoGolpe(0)
        assertTrue(u.alto(0, 0.9f))
        assertTrue(u.alto(0, 0.55f))
        assertFalse(u.alto(0, 0.45f))
    }

    @Test fun `un sostenido con nivel parejo en medios y agudos se captura con el umbral por golpe`() {
        for (tecla in intArrayOf(1, 2)) {
            val u = UmbralDeSostenido()
            val r = RegistroDeNotas()
            r.iniciar(60_000L)
            r.onHit(1000L, tecla)
            u.nuevoGolpe(tecla)
            var t = 1000L
            while (t <= 2000L) {
                r.alNivel(t, tecla, u.alto(tecla, 0.42f))
                t += 20L
            }
            r.alNivel(2300L, tecla, u.alto(tecla, 0.02f))
            assertTrue(r.aNotas().duracionMs(0) >= NotasGuardadas.MIN_SOSTENIDA_MS)
        }
    }

    @Test fun `saltar a los ultimos segundos y terminar no completa la cancion`() {
        val r = RegistroDeNotas()
        r.iniciar(213_400L)
        var t = 0L
        while (t <= 100_000L) {
            r.alPosicion(t)
            t += 500L
        }
        r.alPosicion(211_000L)
        r.cerrarColaSiContinua()
        assertTrue(r.porcentaje() < 100)
    }

    @Test fun `escuchar seguido hasta el final y terminar si completa la cancion`() {
        val r = RegistroDeNotas()
        r.iniciar(213_400L)
        var t = 0L
        while (t <= 210_500L) {
            r.alPosicion(t)
            t += 500L
        }
        r.cerrarColaSiContinua()
        assertEquals(100, r.porcentaje())
    }

    @Test fun `el piso del umbral de sostenido es 0 coma 30`() {
        assertEquals(0.30f, UmbralDeSostenido.umbral(0.1f), 0f)
        val u = UmbralDeSostenido()
        u.nuevoGolpe(2)
        assertFalse(u.alto(2, 0.29f))
        assertTrue(u.alto(2, 0.31f))
    }

    @Test fun `la duracion de una larga no pasa del siguiente golpe de la misma tecla`() {
        val r = RegistroDeNotas()
        r.iniciar(60_000L)
        r.onHit(1000L, 1)
        r.alNivel(1000L, 1, true)
        r.alNivel(3000L, 1, true)
        r.onHit(1500L, 1)
        val n = r.aNotas()
        assertEquals(500, n.duracionMs(0))
    }

    @Test fun `hayAbierta indica si la tecla tiene nota abierta`() {
        val r = RegistroDeNotas()
        r.iniciar(60_000L)
        assertFalse(r.hayAbierta(0))
        r.onHit(1000L, 0)
        assertTrue(r.hayAbierta(0))
        assertFalse(r.hayAbierta(1))
        r.aNotas()
        assertFalse(r.hayAbierta(0))
    }

    @Test fun `las notas sin confirmar se descartan con soloConfirmadas aunque no haya confirmadas cerca`() {
        val n = NotasGuardadas(intArrayOf(1000, 20000), byteArrayOf(2, 2), 2, byteArrayOf(1, 1), 2)
        val t = IntArray(8)
        val k = ByteArray(8)
        assertEquals(2, n.entre(0L, 60000L, 0, t, k))
        assertEquals(0, n.entre(0L, 60000L, 0, t, k, null, true))
    }
}
