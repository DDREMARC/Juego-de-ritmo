package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VidaDelPianoTest {
    private class Resultado(val muerteS: Double, val toques: Int, val salud: Float, val vertices: Int)

    private fun jugar(probabilidad: Double, semilla: Int, irregular: Boolean, maximoS: Int): Resultado {
        val e = Escena2(irregular = irregular)
        e.tocando = false
        e.hastaJugando()
        var azar = semilla * 7919 + 13
        val decididas = HashMap<Long, Double>()
        var toques = 0
        var inicio = e.partida.tiempoMs
        var cuadros = 0
        while (cuadros < maximoS * 60 && e.partida.fase == FaseDePartida.JUGANDO) {
            e.cuadro()
            cuadros++
            val p = e.partida
            if (cuadros % 600 == 0) p.modo.quedarseAqui()
            if (!irregular) {
                for (i in 0 until p.cantidadDeNotasCayendo) {
                    val clave = p.teclaDeNotaCayendo(i) * 10_000_000L + (p.objetivoDeNotaCayendoMs(i) / 120).toLong()
                    if (p.estadoDeNotaCayendo(i) == NotaPredicha.FALLIDA || decididas.containsKey(clave)) continue
                    if (p.objetivoDeNotaCayendoMs(i) - p.tiempoMs > 8.0) continue
                    azar = azar * 1103515245 + 12345
                    val tira = ((azar ushr 8) and 0xFFFF) / 65536.0
                    decididas[clave] = tira
                    if (tira < probabilidad) {
                        toques++
                        p.tocarNota(p.teclaDeNotaCayendo(i))
                    }
                }
            } else {
                val n = p.notas
                for (i in 0 until n.cantidad) {
                    if (n.estado(i) != JuegoDeNotas.PENDIENTE || n.esCaida(i)) continue
                    val clave = n.carril(i) * 10_000_000L + (n.tiempo(i) / 100).toLong()
                    if (decididas.containsKey(clave)) continue
                    if (n.tiempo(i) - p.tiempoMs > 8.0) continue
                    azar = azar * 1103515245 + 12345
                    val tira = ((azar ushr 8) and 0xFFFF) / 65536.0
                    decididas[clave] = tira
                    if (tira < probabilidad) {
                        toques++
                        p.tocarNota(n.carril(i))
                    }
                }
            }
        }
        val muerte = if (e.partida.fase == FaseDePartida.TERMINADA) (e.partida.tiempoMs - inicio) / 1000.0 else -1.0
        return Resultado(muerte, toques, e.partida.salud, e.partida.vertices)
    }

    @Test fun `quien falla cuatro de diez pierde y quien acierta nueve de diez no`() {
        for (semilla in 1..3) {
            val flojo = jugar(0.6, semilla, false, 300)
            println("SIM cayendo 60 % semilla $semilla muerte ${flojo.muerteS}")
            assertTrue("semilla $semilla", flojo.muerteS in 1.0..300.0)
            val bueno = jugar(0.9, semilla, false, 300)
            assertEquals(-1.0, bueno.muerteS, 0.0)
            assertTrue(bueno.salud > 0.8f)
        }
    }

    @Test fun `de oido tambien pierde quien acierta la mitad y no quien acierta nueve de diez`() {
        for (semilla in 1..3) {
            val flojo = jugar(0.5, semilla, true, 300)
            assertTrue("semilla $semilla", flojo.muerteS in 1.0..300.0)
            val bueno = jugar(0.9, semilla, true, 300)
            assertEquals(-1.0, bueno.muerteS, 0.0)
        }
    }

    @Test fun `quien acierta ocho de diez sobrevive cayendo y de oido`() {
        for (semilla in 1..3) {
            for (irregular in listOf(false, true)) {
                val r = jugar(0.8, semilla, irregular, 300)
                assertEquals("semilla $semilla irregular $irregular", -1.0, r.muerteS, 0.0)
            }
        }
    }

    @Test fun `la curacion de oido es el doble y la racha suma una grieta cada diez`() {
        assertEquals(2f * Partida.CURACION_POR_ACIERTO, Partida.CURACION_DE_OIDO, 1e-6f)
        assertEquals(1f, Partida.CURACION_DE_RACHA, 0f)
        assertEquals(10, Partida.RACHA_DE_BONO_DE_VIDA)
    }

    @Test fun `acertar sube la barra sin pasar del maximo`() {
        val e = Escena2()
        e.tocando = false
        e.hastaJugando()
        var guardia = 0
        while (e.partida.salud > 0.7f && guardia < 60 * 40) {
            e.cuadro()
            guardia++
        }
        val antes = e.partida.salud
        assertEquals(FaseDePartida.JUGANDO, e.partida.fase)
        assertTrue("antes $antes", antes <= 0.7f)
        e.tocando = true
        var maximo = antes
        repeat(60 * 12) {
            e.cuadro()
            if (e.partida.salud > maximo) maximo = e.partida.salud
            assertTrue(e.partida.salud <= 1f)
            assertTrue(e.partida.vertices <= Partida.MAXIMO_DE_VERTICES)
        }
        assertTrue("antes $antes maximo $maximo", maximo > antes + 0.1f)
    }

    @Test fun `un acierto de oido se marca distinto de uno que cae`() {
        val oido = Escena2(irregular = true)
        oido.tocando = false
        oido.hastaJugando()
        var oidos = 0
        var cayendo = 0
        val vistas = HashMap<Long, Double>()
        repeat(60 * 25) {
            oido.cuadro()
            val n = oido.partida.notas
            for (i in 0 until n.cantidad) {
                if (n.estado(i) != JuegoDeNotas.PENDIENTE) continue
                val clave = n.carril(i) * 10_000_000L + (n.tiempo(i) * 10).toLong()
                val vista = vistas.getOrPut(clave) { oido.partida.tiempoMs }
                if (oido.partida.tiempoMs - vista >= 130.0 && oido.partida.tocarNota(n.carril(i)) != Acierto.NADA) {
                    oido.cuadro()
                    if (oido.partida.aciertoDeOidoAhora) oidos++
                    break
                }
            }
        }
        assertTrue("oidos $oidos", oidos >= 3)
        val caen = Escena2()
        caen.hastaJugando()
        repeat(60 * 15) {
            caen.cuadro()
            if (caen.partida.aciertoDeNotaAhora != Acierto.NADA) {
                assertFalse(caen.partida.aciertoDeOidoAhora)
                cayendo++
            }
        }
        assertTrue("cayendo $cayendo", cayendo >= 5)
    }
}
