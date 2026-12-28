package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Random

class PrecisionDeToqueTest {
    private val ventana = Partida.FRACCION_DE_PRECISION_DE_CAIDA * 1000.0

    @Test fun `una nota que cae es Perfecto dentro del cinco por ciento de su caida`() {
        val n = JuegoDeNotas()
        n.agregarCaida(0, 1000.0, 1.0)
        assertEquals(Acierto.PERFECTO, n.tocar(0, 1000.0 + 0.8 * ventana, 0.8 * ventana))
        assertEquals(1, n.aciertos)
        assertEquals(1, n.racha)
    }

    @Test fun `fuera del cinco por ciento pero dentro de 230 ms es Great y cuenta como acierto`() {
        val n = JuegoDeNotas()
        n.agregarCaida(0, 1000.0, 1.0)
        assertEquals(Acierto.BIEN, n.tocar(0, 1000.0 + 120.0, 50.0))
        assertEquals(1, n.aciertos)
        assertEquals(1, n.racha)
        assertEquals(JuegoDeNotas.ACERTADA, n.estado(0))
        n.avanzar(1500.0)
        assertEquals(0, n.fallos)
        assertFalse(n.falloAhora)
    }

    @Test fun `justo en el borde de 230 ms sigue siendo Great y por fuera no hay nota`() {
        val a = JuegoDeNotas()
        a.agregarCaida(0, 1000.0, 1.0)
        assertEquals(Acierto.BIEN, a.tocar(0, 1000.0 - 230.0, 50.0))
        val b = JuegoDeNotas()
        b.agregarCaida(0, 1000.0, 1.0)
        assertEquals(Acierto.NADA, b.tocar(0, 1000.0 + 231.0, 50.0))
        assertEquals(JuegoDeNotas.PENDIENTE, b.estado(0))
    }

    @Test fun `una nota de oido conserva la ventana de antes`() {
        val n = JuegoDeNotas()
        n.agregar(0, 1000.0)
        assertEquals(Acierto.BIEN, n.tocar(0, 1000.0 + 180.0, 50.0))
        assertEquals(1, n.aciertos)
    }

    @Test fun `una caida de memoria que cambia de lider igual se puede fallar`() {
        val n = JuegoDeNotas()
        n.carrilLiderAhora = 0
        n.agregarCaida(0, 1000.0, 1.0, deMemoria = true)
        n.carrilLiderAhora = 2
        n.avanzar(1300.0)
        assertEquals(1, n.fallos)
    }

    private class Cuenta(var perfectos: Int = 0, var greats: Int = 0, var malos: Int = 0)

    private fun simular(retrasoMs: Double, jitterMs: Double, ventanaMs: Double): Cuenta {
        val azar = Random(42)
        val c = Cuenta()
        repeat(20000) {
            val n = JuegoDeNotas()
            n.agregarCaida(0, 5000.0, 1.0)
            val r = n.tocar(0, 5000.0 + retrasoMs + azar.nextGaussian() * jitterMs, ventanaMs)
            when (r) {
                Acierto.PERFECTO -> c.perfectos++
                Acierto.BIEN -> c.greats++
                else -> c.malos++
            }
        }
        return c
    }

    @Test fun `tabla de toques segun el temblor y el retraso`() {
        for (caida in doubleArrayOf(0.8, 1.2)) {
            val w = Partida.FRACCION_DE_PRECISION_DE_CAIDA * caida * 1000.0
            for (j in doubleArrayOf(15.0, 25.0, 35.0)) {
                val c = simular(0.0, j, w)
                println("SIM caida ${caida}s ventana +-${w.toInt()}ms temblor ${j.toInt()}ms: perfectos ${c.perfectos / 200.0}% great ${c.greats / 200.0}% malos ${c.malos / 200.0}%")
            }
        }
        val sinRetraso = simular(0.0, 15.0, 50.0)
        assertTrue(sinRetraso.perfectos > 19000)
        val tarde = simular(180.0, 15.0, 50.0)
        assertTrue(tarde.perfectos < 20)
        assertTrue(tarde.greats > 19000)
        assertTrue(tarde.malos < 60)
    }

    @Test fun `la ventana completa de una caida esta entre cuarenta y sesenta milisegundos`() {
        val p = Partida(MundoLateral())
        assertEquals(50.0, p.ventanaCompletaDeCaidaMs(), 0.001)
        assertTrue(Partida.FRACCION_DE_PRECISION_DE_CAIDA * NotasPredichas.DURACION_MINIMA_S * 1000.0 >= 40.0 - 1e-9)
        assertTrue(Partida.FRACCION_DE_PRECISION_DE_CAIDA * NotasPredichas.DURACION_MAXIMA_S * 1000.0 <= 60.0 + 1e-9)
    }

    @Test fun `un toque tarde sobre una nota que cae es Great, no cuesta vida y la nota desaparece`() {
        val e = Escena2()
        e.hastaJugando()
        e.correr(12f)
        e.tocando = false
        var greats = 0
        var intentos = 0
        val tocadas = HashSet<Long>()
        val fallosAntes = e.partida.notas.fallos
        repeat(60 * 6) {
            val p = e.partida
            for (i in 0 until p.cantidadDeNotasCayendo) {
                if (p.estadoDeNotaCayendo(i) == NotaPredicha.FALLIDA) continue
                val clave = (p.objetivoDeNotaCayendoMs(i) / 120).toLong()
                if (p.tiempoMs - p.objetivoDeNotaCayendoMs(i) >= 120.0 && tocadas.add(clave)) {
                    intentos++
                    if (p.tocarNota(p.teclaDeNotaCayendo(i)) == Acierto.BIEN) greats++
                    break
                }
            }
            e.cuadro()
        }
        assertTrue("intentos $intentos", intentos >= 3)
        assertTrue("greats $greats", greats >= intentos - 1)
        assertEquals(fallosAntes, e.partida.notas.fallos)
    }

    @Test fun `una nota que cae tocada a tiempo desaparece en el mismo cuadro y no vuelve`() {
        val e = Escena2()
        e.hastaJugando()
        e.correr(12f)
        e.tocando = false
        val tocadas = HashSet<Long>()
        var aciertos = 0
        repeat(60 * 15) {
            val p = e.partida
            for (i in 0 until p.cantidadDeNotasCayendo) {
                if (p.estadoDeNotaCayendo(i) == NotaPredicha.FALLIDA) continue
                val clave = p.teclaDeNotaCayendo(i) * 1_000_000L + (p.objetivoDeNotaCayendoMs(i) / 150).toLong()
                if (clave in tocadas) fail("reaparece $clave")
                if (p.tiempoMs >= p.objetivoDeNotaCayendoMs(i) - 10.0) {
                    val antes = p.cantidadDeNotasCayendo
                    tocadas.add(clave)
                    if (p.tocarNota(p.teclaDeNotaCayendo(i)) != Acierto.NADA) aciertos++
                    assertEquals(antes - 1, p.cantidadDeNotasCayendo)
                    break
                }
            }
            e.cuadro()
        }
        assertTrue("aciertos $aciertos", aciertos >= 10)
    }
}
