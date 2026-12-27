package com.dremarc.juegoderitmo

import java.util.Locale
import java.util.Random
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test

class NotasPredichasAzarTest {
    private class Resultado(val minutos: Double, val emitidas: Int, val confirmadas: Int, val falladas: Int, val cancionesConNotas: Int, val canciones: Int, val acierto: Int, val acertoDesplazado: Int, val peor: Int) {
        val porMinuto: Double get() = emitidas / minutos
        val precision: Double get() = if (confirmadas + falladas > 0) confirmadas.toDouble() / (confirmadas + falladas) else Double.NaN
    }

    private fun intervalo(tipo: Int, r: Random, tasa: Double): Double = when (tipo) {
        0 -> 120.0 - Math.log(1 - r.nextDouble()) * (1000.0 / tasa - 120.0).coerceAtLeast(50.0)
        1 -> 1000.0 / tasa * (1 + r.nextGaussian() * 0.3).coerceAtLeast(0.25)
        2 -> 1000.0 / tasa * (1 + r.nextGaussian() * 0.15).coerceAtLeast(0.25)
        3 -> 1000.0 / tasa * doubleArrayOf(0.5, 0.75, 1.0, 1.25, 1.5)[r.nextInt(5)]
        4 -> 125.0 * (1 + r.nextInt(4))
        5 -> doubleArrayOf(500.0, 250.0, 375.0, 750.0, 125.0)[r.nextInt(5)] * (1 + r.nextGaussian() * 0.05)
        else -> 500.0
    }

    private fun correr(tipo: Int, tasa: Double, cuadroMs: Double, semillas: Int, soloLider: Int = -1): Resultado {
        var emitidas = 0
        var confirmadas = 0
        var falladas = 0
        var con = 0
        var peor = 0
        var acierto = 0
        var desplazado = 0
        for (s in 0 until semillas) {
            val r = Random(s * 31L + 7 + tipo)
            val n = NotasPredichas()
            val proximo = DoubleArray(3) { r.nextDouble() * 500 }
            val golpes = BooleanArray(3)
            val niveles = floatArrayOf(0.5f, 0.5f, 0.5f)
            val horasDeGolpe = Array(3) { ArrayList<Double>() }
            val notas = ArrayList<Triple<Int, Double, Double>>()
            n.alResolver = { nota -> notas.add(Triple(nota.tecla, nota.predichoMs, if (nota.estado == NotaPredicha.CONFIRMADA) nota.realMs else nota.predichoMs)) }
            var t = 0.0
            while (t < DURACION_MS) {
                for (k in 0..2) {
                    golpes[k] = false
                    val tasaK = if (k == 0) tasa else tasa * 0.7
                    if (t >= proximo[k]) {
                        golpes[k] = true
                        horasDeGolpe[k].add(t)
                        proximo[k] = t + intervalo(tipo, r, tasaK)
                    }
                }
                n.avanzar(t, golpes, niveles, if (soloLider >= 0) soloLider else 0)
                t += cuadroMs
            }
            emitidas += n.emitidas
            confirmadas += n.confirmadas
            falladas += n.falladas
            if (n.emitidas > 0) con++
            peor = maxOf(peor, n.emitidas)
            for ((tecla, predicho, _) in notas) {
                if (cerca(horasDeGolpe[tecla], predicho)) acierto++
                if (cerca(horasDeGolpe[tecla], predicho + 370.0) || cerca(horasDeGolpe[tecla], predicho + 830.0)) desplazado++
            }
        }
        return Resultado(semillas * DURACION_MS / 60000.0, emitidas, confirmadas, falladas, con, semillas, acierto, desplazado, peor)
    }

    private fun cerca(horas: ArrayList<Double>, t: Double): Boolean {
        var lo = 0
        var hi = horas.size
        while (lo < hi) {
            val m = (lo + hi) ushr 1
            if (horas[m] < t) lo = m + 1 else hi = m
        }
        if (lo < horas.size && abs(horas[lo] - t) <= 100.0) return true
        if (lo > 0 && abs(horas[lo - 1] - t) <= 100.0) return true
        return false
    }

    private val DURACION_MS = 60000.0
    private val nombres = listOf("poisson", "jitter30%", "jitter15%", "rejilla aleatoria", "multiplos de 125", "mezcla de rejillas", "regular 500")

    @Test
    fun tablaDeAzar() {
        for (cuadro in doubleArrayOf(16.7, 33.3)) for (tipo in 0..6) for (tasa in doubleArrayOf(1.5, 2.5, 4.0, 8.0)) {
            val r = correr(tipo, tasa, cuadro, 40)
            println(String.format(Locale.US, "AZAR cad %.1f %-20s tasa %.1f: %.1f notas/min canciones con notas %d/%d precision %.0f%% acierta %.0f%% desplazado %.0f%% peor %d",
                cuadro, nombres[tipo], tasa, r.porMinuto, r.cancionesConNotas, r.canciones, r.precision * 100,
                100.0 * r.acierto / maxOf(1, r.emitidas), 100.0 * r.acertoDesplazado / maxOf(1, r.emitidas), r.peor))
        }
    }
}
