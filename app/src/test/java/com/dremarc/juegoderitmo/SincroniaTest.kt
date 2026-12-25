package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.sqrt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO = 1f / 60f
private val PLANO = FloatArray(DetectorDeGolpes.PUNTOS_DE_ESPECTRO) { 0.5f }

private fun errorDeLasOndas(bpm: Int, latenciaMs: Double, retrasoMs: Double): List<Double> {
    val mundo = MundoLateral()
    val partida = Partida(mundo).also { it.conPortal = false }
    partida.retrasoMs = retrasoMs
    val periodo = 60000.0 / bpm
    var proximoPulso = 0.0
    val bloqueadas = HashMap<Int, Double>()
    var cuadros = 0
    while (cuadros < 60 * 60) {
        var subida = 0f
        var golpe = false
        if (partida.tiempoMs >= proximoPulso) {
            subida = 1f
            golpe = true
            proximoPulso += periodo
        }
        mundo.avanzar(CUADRO, true, 40f, 1f, 0.5f, PLANO, golpe, 0.7f)
        partida.avanzar(CUADRO, true, subida, golpe, PLANO)
        for (i in 0 until partida.cantidadDeObstaculos) {
            if (partida.llegadaDelObstaculo(i) - partida.tiempoMs <= periodo * 0.9) {
                bloqueadas.putIfAbsent(partida.ondaDelObstaculo(i), partida.llegadaDelObstaculo(i))
            }
        }
        if (partida.fase == FaseDePartida.TERMINADA) partida.reiniciar()
        cuadros++
    }
    val errores = ArrayList<Double>()
    for (llegada in bloqueadas.values) {
        val oidoEn = llegada - latenciaMs
        val resto = ((oidoEn - 5.0) % periodo + periodo) % periodo
        errores.add(minOf(resto, periodo - resto))
    }
    return errores
}

private fun resumen(errores: List<Double>): String =
    "n=${errores.size} media=${"%.0f".format(errores.average())} ms max=${"%.0f".format(errores.maxOrNull() ?: 0.0)} ms"

class SincroniaTest {
    @Test fun `sin compensar, un obstaculo llega tarde por toda la latencia de salida`() {
        for (latencia in listOf(30.0, 120.0, 200.0)) {
            val errores = errorDeLasOndas(120, latencia, 0.0)
            assertTrue("sin datos", errores.size >= 5)
            val media = errores.average()
            println("SINCRO antes latencia=$latencia ${resumen(errores)}")
            assertTrue("latencia $latencia: antes ${resumen(errores)}", media >= latencia - 25.0 && media <= latencia + 25.0)
        }
    }

    @Test fun `compensando la latencia el obstaculo llega con el sonido que se oye`() {
        for (latencia in listOf(30.0, 120.0, 200.0)) {
            val errores = errorDeLasOndas(120, latencia, latencia)
            assertTrue("sin datos", errores.size >= 5)
            println("SINCRO despues latencia=$latencia ${resumen(errores)}")
            assertTrue("latencia $latencia: despues ${resumen(errores)}", errores.average() <= 30.0 && errores.maxOrNull()!! <= 45.0)
        }
    }

    @Test fun `la compensacion tambien sirve a otros tempos`() {
        for (bpm in listOf(90, 174)) {
            val antes = errorDeLasOndas(bpm, 150.0, 0.0)
            val despues = errorDeLasOndas(bpm, 150.0, 150.0)
            assertTrue("bpm=$bpm antes ${resumen(antes)} despues ${resumen(despues)}", despues.average() < antes.average() / 2 && despues.average() <= 35.0)
        }
    }

    @Test fun `una compensacion a medias deja la mitad del error`() {
        val errores = errorDeLasOndas(120, 200.0, 100.0)
        val media = errores.average()
        assertTrue(resumen(errores), media in 75.0..125.0)
    }

    private class Simulacion(semilla: Int) {
        private var estado = semilla
        fun azar(): Double {
            estado = estado xor (estado shl 13)
            estado = estado xor (estado ushr 17)
            estado = estado xor (estado shl 5)
            return (estado ushr 8) / 16777216.0
        }
    }

    private fun errorDeFechado(conHoraDeCaptura: Boolean, conCaidas: Boolean): List<Double> {
        val sim = Simulacion(17)
        val intervaloDeCaptura = 21.3
        val fase = sim.azar() * intervaloDeCaptura
        val cuadros = ArrayList<Double>()
        var t = 0.0
        while (t < 130000.0) {
            cuadros.add(t)
            var paso = 16.67 + (sim.azar() - 0.5) * 6.0
            if (conCaidas && sim.azar() < 0.15) paso += 20.0 + sim.azar() * 30.0
            t += paso
        }
        val errores = ArrayList<Double>()
        var evento = 100.0
        while (evento < 120000.0) {
            val captura = Math.ceil((evento - fase) / intervaloDeCaptura) * intervaloDeCaptura + fase
            val sello = if (conHoraDeCaptura) {
                captura
            } else {
                var i = java.util.Collections.binarySearch(cuadros, captura)
                if (i < 0) i = -i - 1
                cuadros[i]
            }
            errores.add(sello - evento)
            evento += 500.0 + sim.azar() * 7.0
        }
        return errores
    }

    private fun desviacion(valores: List<Double>): Double {
        val media = valores.average()
        return sqrt(valores.sumOf { (it - media) * (it - media) } / valores.size)
    }

    private fun percentil95(valores: List<Double>): Double = valores.sorted()[(valores.size * 0.95).toInt()]

    @Test fun `fechar con la hora de la captura y no la del cuadro baja el error y el temblor`() {
        val antes = errorDeFechado(conHoraDeCaptura = false, conCaidas = false)
        val despues = errorDeFechado(conHoraDeCaptura = true, conCaidas = false)
        val mensaje = "antes media=${"%.1f".format(antes.average())} p95=${"%.1f".format(percentil95(antes))} d=${"%.1f".format(desviacion(antes))} | " +
            "despues media=${"%.1f".format(despues.average())} p95=${"%.1f".format(percentil95(despues))} d=${"%.1f".format(desviacion(despues))}"
        println("SINCRO captura sin caidas: $mensaje")
        assertTrue(mensaje, despues.average() < antes.average() - 5.0)
        assertTrue(mensaje, percentil95(despues) < percentil95(antes))
    }

    @Test fun `con cuadros que se caen fechar con la captura evita el peor error`() {
        val antes = errorDeFechado(conHoraDeCaptura = false, conCaidas = true)
        val despues = errorDeFechado(conHoraDeCaptura = true, conCaidas = true)
        val mensaje = "antes media=${"%.1f".format(antes.average())} p95=${"%.1f".format(percentil95(antes))} | despues media=${"%.1f".format(despues.average())} p95=${"%.1f".format(percentil95(despues))}"
        println("SINCRO captura con caidas: $mensaje")
        assertTrue(mensaje, percentil95(despues) <= 21.5)
        assertTrue(mensaje, percentil95(antes) > percentil95(despues) + 10.0)
    }

    @Test fun `la edad del audio adelanta la hora del ritmo sin romper el orden`() {
        val predictor = PredictorDeRitmo()
        var t = 0.0
        var proximo = 0.0
        val periodo = 500.0
        val reales = ArrayList<Double>()
        repeat(60 * 12) {
            var flujo = 0f
            if (t >= proximo) {
                flujo = 1f
                proximo += periodo
                reales.add(t)
            }
            predictor.agregar(flujo, t - 12.0)
            t += 1000.0 / 60
        }
        val previsto = predictor.proximoGolpe(t - 12.0) + 12.0
        var mejor = Double.MAX_VALUE
        for (r in reales) mejor = minOf(mejor, abs(previsto - r))
        for (k in 0..3) mejor = minOf(mejor, abs(previsto - (reales.last() + k * periodo)))
        assertTrue("distancia $mejor", mejor < 25.0)
    }

    @Test fun `el tempo de 174 BPM ya se oye como 174 y no como 87`() {
        val predictor = PredictorDeRitmo()
        val periodo = 60000.0 / 174
        var t = 0.0
        var proximo = 0.0
        repeat(60 * 14) {
            var flujo = 0f
            if (t >= proximo) {
                flujo = 1f
                proximo += periodo
            }
            predictor.agregar(flujo, t)
            t += 1000.0 / 60
        }
        assertEquals(174.0, predictor.bpm, 5.0)
    }
}
