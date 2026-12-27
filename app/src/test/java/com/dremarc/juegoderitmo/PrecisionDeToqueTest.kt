package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.util.Random

class PrecisionDeToqueTest {
    private val ventana = Partida.FRACCION_DE_PRECISION_DE_CAIDA * 1000.0

    @Test fun `una nota que cae solo es Great dentro del cinco por ciento de su caida`() {
        val n = JuegoDeNotas()
        n.agregarCaida(0, 1000.0, 1.0)
        assertEquals(Acierto.PERFECTO, n.tocar(0, 1000.0 + 0.8 * ventana, 0.8 * ventana))
        assertFalse(n.ultimoToqueNeutro)
        assertEquals(1, n.aciertos)
        assertEquals(1, n.racha)
    }

    @Test fun `fuera del cinco por ciento pero dentro de la ventana vieja es neutro y la nota desaparece`() {
        val n = JuegoDeNotas()
        n.agregarCaida(0, 1000.0, 1.0)
        val r = n.tocar(0, 1000.0 + 120.0, 50.0)
        assertEquals(Acierto.NADA, r)
        assertTrue(n.ultimoToqueNeutro)
        assertEquals(0, n.aciertos)
        assertEquals(0, n.racha)
        assertEquals(JuegoDeNotas.NEUTRA, n.estado(0))
        n.avanzar(1500.0)
        assertEquals(0, n.fallos)
        assertFalse(n.falloAhora)
        assertEquals(Acierto.NADA, n.tocar(0, 1000.0 + 120.0, 50.0))
        assertFalse(n.ultimoToqueNeutro)
    }

    @Test fun `mas alla de la ventana vieja la nota sigue pendiente`() {
        val n = JuegoDeNotas()
        n.agregarCaida(0, 1000.0, 1.0)
        assertEquals(Acierto.NADA, n.tocar(0, 1000.0 + 260.0, 50.0))
        assertFalse(n.ultimoToqueNeutro)
        assertEquals(JuegoDeNotas.PENDIENTE, n.estado(0))
    }

    @Test fun `una nota de oido conserva la ventana de antes`() {
        val n = JuegoDeNotas()
        n.agregar(0, 1000.0)
        assertEquals(Acierto.BIEN, n.tocar(0, 1000.0 + 180.0, 50.0))
        assertFalse(n.ultimoToqueNeutro)
        assertEquals(1, n.aciertos)
    }

    private class Cuenta(var completos: Int = 0, var neutros: Int = 0, var malos: Int = 0)

    private fun simular(caidaS: Double, retrasoMs: Double, jitterMs: Double, ventanaMs: Double): Cuenta {
        val azar = Random(42)
        val c = Cuenta()
        repeat(20000) {
            val n = JuegoDeNotas()
            n.agregarCaida(0, 5000.0, 1.0)
            val r = n.tocar(0, 5000.0 + retrasoMs + azar.nextGaussian() * jitterMs, ventanaMs)
            when {
                r != Acierto.NADA -> c.completos++
                n.ultimoToqueNeutro -> c.neutros++
                else -> c.malos++
            }
        }
        return c
    }

    @Test fun `tabla de toques completos segun el temblor y el retraso`() {
        for (caida in doubleArrayOf(0.8, 1.2)) {
            val w = Partida.FRACCION_DE_PRECISION_DE_CAIDA * caida * 1000.0
            for (j in doubleArrayOf(15.0, 25.0, 35.0)) {
                val nuevo = simular(caida, 0.0, j, w)
                val viejo = simular(caida, 0.0, j, JuegoDeNotas.VENTANA_BIEN_MS)
                println("SIM caida ${caida}s ventana +-${w.toInt()}ms temblor ${j.toInt()}ms: completos ${nuevo.completos / 200.0}% neutros ${nuevo.neutros / 200.0}% malos ${nuevo.malos / 200.0}% | ventana vieja completos ${viejo.completos / 200.0}%")
            }
            for (j in doubleArrayOf(0.0, 15.0, 25.0, 35.0)) {
                val nuevo = simular(caida, 180.0, j, w)
                val viejo = simular(caida, 180.0, j, JuegoDeNotas.VENTANA_BIEN_MS)
                println("SIM caida ${caida}s retraso 180ms temblor ${j.toInt()}ms: completos ${nuevo.completos / 200.0}% neutros ${nuevo.neutros / 200.0}% malos ${nuevo.malos / 200.0}% | ventana vieja completos ${viejo.completos / 200.0}% malos ${viejo.malos / 200.0}%")
            }
        }
        val sinRetraso = simular(1.0, 0.0, 15.0, 50.0)
        assertTrue(sinRetraso.completos > 19000)
        val tarde = simular(1.0, 180.0, 15.0, 50.0)
        assertTrue(tarde.completos < 20)
        assertTrue(tarde.neutros > 19000)
    }

    @Test fun `la ventana completa de una caida esta entre cuarenta y sesenta milisegundos`() {
        val p = Partida(MundoLateral())
        assertEquals(50.0, p.ventanaCompletaDeCaidaMs(), 0.001)
        assertTrue(Partida.FRACCION_DE_PRECISION_DE_CAIDA * NotasPredichas.DURACION_MINIMA_S * 1000.0 >= 40.0 - 1e-9)
        assertTrue(Partida.FRACCION_DE_PRECISION_DE_CAIDA * NotasPredichas.DURACION_MAXIMA_S * 1000.0 <= 60.0 + 1e-9)
    }

    @Test fun `un toque tarde sobre una nota que cae no cuesta ni da vida y la nota desaparece al instante`() {
        val e = Escena2()
        e.hastaJugando()
        e.correr(12f)
        e.tocando = false
        var neutros = 0
        var intentos = 0
        val tocadas = HashSet<Long>()
        val aciertosAntes = e.partida.notas.aciertos
        val fallosAntes = e.partida.notas.fallos
        repeat(60 * 6) {
            val p = e.partida
            for (i in 0 until p.cantidadDeNotasCayendo) {
                if (p.estadoDeNotaCayendo(i) == NotaPredicha.FALLIDA) continue
                val clave = (p.objetivoDeNotaCayendoMs(i) / 120).toLong()
                if (p.tiempoMs - p.objetivoDeNotaCayendoMs(i) >= 120.0 && tocadas.add(clave)) {
                    val antes = p.cantidadDeNotasCayendo
                    intentos++
                    p.tocarNota(p.teclaDeNotaCayendo(i))
                    assertEquals(antes - 1, p.cantidadDeNotasCayendo)
                    break
                }
            }
            e.cuadro()
            if (e.partida.neutroDeNotaAhora) neutros++
        }
        assertTrue("intentos $intentos", intentos >= 5)
        assertTrue("neutros $neutros", neutros >= intentos - 1)
        assertEquals(aciertosAntes, e.partida.notas.aciertos)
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
