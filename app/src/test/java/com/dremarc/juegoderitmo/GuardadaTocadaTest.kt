package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardadaTocadaTest {
    private fun segundaVuelta(retraso: Double): Escena2 {
        val almacen = AlmacenEnMemoria()
        val primera = Escena2(almacen = almacen)
        primera.conMemoria = true
        primera.tocando = false
        primera.correr(70f)
        primera.memoria.alPausar()
        val segunda = Escena2(almacen = almacen, retraso = retraso)
        segunda.conMemoria = true
        segunda.hastaJugando()
        segunda.correr(15f)
        assertEquals(MemoriaDeLaCancion.USANDO, segunda.memoria.estado)
        return segunda
    }

    private fun correrTocando(e: Escena2, segundos: Int, adelantoMs: Double): IntArray {
        val vistas = HashSet<Long>()
        val tocadas = HashSet<Long>()
        var deOido = 0
        var toques = 0
        repeat(60 * segundos) {
            e.cuadro()
            val p = e.partida
            for (i in 0 until p.cantidadDeNotasCayendo) {
                val clave = p.teclaDeNotaCayendo(i) * 10_000_000L + (p.objetivoDeNotaCayendoMs(i) / 50).toLong()
                if (p.estadoDeNotaCayendo(i) == NotaPredicha.FALLIDA) continue
                if (p.objetivoDeNotaCayendoMs(i) - p.tiempoMs <= adelantoMs && p.estadoDeNotaCayendo(i) != Partida.TOCADA && tocadas.add(clave)) {
                    toques++
                    p.tocarNota(p.teclaDeNotaCayendo(i))
                }
            }
            val n = p.notas
            for (i in 0 until n.cantidad) {
                if (n.estado(i) != JuegoDeNotas.PENDIENTE || n.esCaida(i)) continue
                if (vistas.add(n.carril(i) * 10_000_000L + (n.tiempo(i) / 100).toLong())) deOido++
            }
        }
        return intArrayOf(toques, deOido)
    }

    @Test fun `barrido de desfases entre lo oido y lo guardado`() {
        var total = 0
        for (desfase in doubleArrayOf(-160.0, -100.0, -60.0, 0.0, 60.0, 100.0, 160.0)) {
            for (adelanto in doubleArrayOf(0.0, 40.0, -40.0)) {
                val e = segundaVuelta(0.0)
                e.segundaBanda = 2
                e.desfaseDeSegundaBanda = 200.0
                e.reanudarDesfasado(desfase)
                e.tocando = false
                val taps = ArrayList<DoubleArray>()
                val vistas = HashSet<Long>()
                var repetidas = 0
                var deOido = 0
                repeat(60 * 14) {
                    e.cuadro()
                    val p = e.partida
                    for (i in 0 until p.cantidadDeNotasCayendo) {
                        if (p.estadoDeNotaCayendo(i) == NotaPredicha.FALLIDA) continue
                        val o = p.objetivoDeNotaCayendoMs(i)
                        if (o - p.tiempoMs <= adelanto && taps.none { it[0].toInt() == p.teclaDeNotaCayendo(i) && Math.abs(it[1] - o) < 200.0 }) {
                            taps.add(doubleArrayOf(p.teclaDeNotaCayendo(i).toDouble(), o))
                            p.tocarNota(p.teclaDeNotaCayendo(i))
                        }
                    }
                    val n = p.notas
                    for (i in 0 until n.cantidad) {
                        if (n.estado(i) != JuegoDeNotas.PENDIENTE || n.esCaida(i)) continue
                        if (vistas.add(n.carril(i) * 10_000_000L + (n.tiempo(i) / 100).toLong())) {
                            deOido++
                            if (taps.any { it[0].toInt() == n.carril(i) && Math.abs(it[1] - n.tiempo(i)) < 450.0 }) repetidas++
                        }
                    }
                }
                println("SIM desfase $desfase adelanto $adelanto toques ${taps.size} deOido $deOido repetidas $repetidas")
                total += repetidas
            }
        }
        assertEquals(0, total)
    }

    @Test fun `una nota guardada ya tocada no se pide de nuevo de oido`() {
        for (retraso in doubleArrayOf(0.0, 80.0)) {
            for (adelanto in doubleArrayOf(0.0, 25.0, -25.0)) {
                for (oyendo in booleanArrayOf(true, false)) {
                    val e = segundaVuelta(retraso)
                    e.golpesActivos = oyendo
                    e.tocando = false
                    val r = correrTocando(e, 12, adelanto)
                    println("SIM retraso $retraso adelanto $adelanto oyendo $oyendo toques ${r[0]} deOido ${r[1]} fuente ${e.partida.fuenteDeLasCaidas}")
                    assertTrue(r[0] >= 8)
                    assertEquals("retraso $retraso adelanto $adelanto oyendo $oyendo", 0, r[1])
                }
            }
        }
    }
}
