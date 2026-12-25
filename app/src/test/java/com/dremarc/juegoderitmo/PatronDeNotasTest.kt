package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.ln
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO_MS = 1000.0 / 60.0
private const val CUADRO = 1f / 60f

private val PATRON = listOf(0 to 0, 0 to 3, 0 to 4, 1 to 2, 1 to 6, 2 to 5, 3 to 7)

private fun enLog(lineal: Float) = ln(1.0 + 10.0 * lineal).toFloat()

private class BancoDePatron(val bpm: Int, val eventos: (Int, Double, Double) -> List<Pair<Int, Double>>) {
    val predictor = PredictorDeRitmo()
    val patron = PatronDeNotas()
    val generadas = ArrayList<Pair<Int, Double>>()
    val periodo = 60000.0 / bpm
    val compas = periodo * 4
    private val espectro = FloatArray(8)
    private var proximoPulso = 0.0

    fun correr(hastaMs: Double, anticipo: Double = 1800.0) {
        var t = 0.0
        while (t < hastaMs) {
            var flujo = 0f
            if (t >= proximoPulso) {
                flujo = 1f
                proximoPulso += periodo
            }
            predictor.agregar(flujo, t)
            val activos = eventos(bpm, t, t + CUADRO_MS)
            for (b in 0 until 8) espectro[b] = enLog(0.02f)
            for ((carril, _) in activos) {
                espectro[2 * carril] = enLog(0.6f)
                espectro[2 * carril + 1] = enLog(0.6f)
            }
            patron.avanzar(CUADRO, t, espectro)
            patron.generar(predictor, t, anticipo, 0.3f)
            for (i in 0 until patron.cantidadPrevista) {
                val par = patron.notasPrevistas[i] to patron.tiemposPrevistos[i]
                if (generadas.none { it.first == par.first && abs(it.second - par.second) < 30.0 }) generadas.add(par)
            }
            t += CUADRO_MS
        }
    }
}

private fun eventosDelPatron(bpm: Int, desde: Double, hasta: Double): List<Pair<Int, Double>> {
    val periodo = 60000.0 / bpm
    val ranura = periodo / 2
    val compas = periodo * 4
    val lista = ArrayList<Pair<Int, Double>>()
    var compasN = Math.floor(desde / compas).toInt() - 1
    while (compasN * compas < hasta) {
        for ((carril, ranuraN) in PATRON) {
            val t = compasN * compas + ranuraN * ranura
            if (t >= desde && t < hasta) lista.add(carril to t)
        }
        compasN++
    }
    return lista
}

private fun verdaderos(bpm: Int, desdeMs: Double, hastaMs: Double): List<Pair<Int, Double>> = eventosDelPatron(bpm, desdeMs, hastaMs)

class PatronDeNotasTest {

    private fun evaluar(bpm: Int) {
        val banco = BancoDePatron(bpm, ::eventosDelPatron)
        banco.correr(34000.0)
        val desde = 20000.0
        val hasta = 32000.0
        val verdad = verdaderos(bpm, desde, hasta)
        val previstas = banco.generadas.filter { it.second in desde..hasta }
        var recuperadas = 0
        for (v in verdad) if (previstas.any { it.first == v.first && abs(it.second - v.second) <= 60.0 }) recuperadas++
        var acertadas = 0
        for (p in previstas) if (verdad.any { it.first == p.first && abs(it.second - p.second) <= 60.0 }) acertadas++
        val recall = recuperadas.toDouble() / verdad.size
        val precision = if (previstas.isEmpty()) 0.0 else acertadas.toDouble() / previstas.size
        assertTrue("bpm=$bpm recall $recall (${recuperadas}/${verdad.size})", recall >= 0.8)
        assertTrue("bpm=$bpm precision $precision (${acertadas}/${previstas.size})", precision >= 0.8)
    }

    @Test fun `proyecta un patron que se repite a 90 BPM`() = evaluar(90)
    @Test fun `proyecta un patron que se repite a 120 BPM`() = evaluar(120)
    @Test fun `proyecta un patron que se repite a 174 BPM con mas compases de atraso`() = evaluar(174)

    @Test fun `cada nota queda en la cuadricula de medios tiempos del ritmo`() {
        val banco = BancoDePatron(120, ::eventosDelPatron)
        banco.correr(30000.0)
        val ranura = banco.periodo / 4
        for ((_, t) in banco.generadas.filter { it.second > 20000.0 }) {
            val resto = ((t - banco.predictor.faseMs) % ranura + ranura) % ranura
            val d = minOf(resto, ranura - resto)
            assertTrue("nota en $t a $d ms de la rejilla", d < 60.0)
        }
    }

    @Test fun `no hay dos notas del mismo carril a menos de 150 ms`() {
        val banco = BancoDePatron(174, ::eventosDelPatron)
        banco.correr(30000.0)
        for (c in 0 until 4) {
            val tiempos = banco.generadas.filter { it.first == c }.map { it.second }.sorted()
            for (i in 1 until tiempos.size) assertTrue(tiempos[i] - tiempos[i - 1] >= 149.0)
        }
    }

    @Test fun `sin un patron claro pone pocas notas sobre los tiempos`() {
        var semilla = 11
        fun azar(): Float {
            semilla = semilla xor (semilla shl 13)
            semilla = semilla xor (semilla ushr 17)
            semilla = semilla xor (semilla shl 5)
            return (semilla ushr 8) / 16777216f
        }
        val banco = BancoDePatron(120) { _, desde, hasta ->
            if (azar() < 0.05f) listOf((azar() * 4).toInt().coerceIn(0, 3) to desde) else emptyList()
        }
        banco.correr(40000.0)
        val periodo = banco.periodo
        val tarde = banco.generadas.filter { it.second > 20000.0 }
        assertTrue("notas ${tarde.size}", tarde.size in 1..(20000.0 / periodo).toInt() + 2)
        for ((_, t) in tarde) {
            val resto = ((t - banco.predictor.faseMs) % periodo + periodo) % periodo
            val d = minOf(resto, periodo - resto)
            assertTrue("nota en $t a $d ms del tiempo", d < 45.0)
        }
    }

    @Test fun `si el ritmo no es claro no se genera ninguna nota`() {
        val patron = PatronDeNotas()
        val predictor = PredictorDeRitmo()
        repeat(600) { predictor.agregar(0f, it * CUADRO_MS) }
        repeat(100) { patron.generar(predictor, it * CUADRO_MS, 1800.0, 0.3f) }
        assertEquals(0, patron.cantidadPrevista)
        assertFalse(patron.hayPatron)
    }

    @Test fun `los carriles escuchan cada uno su parte del sonido`() {
        val patron = PatronDeNotas()
        val espectro = FloatArray(8)
        var t = 0.0
        for (carril in 0 until 4) {
            repeat(120) {
                for (b in 0 until 8) espectro[b] = enLog(0.02f)
                if (it % 20 == 10) {
                    espectro[2 * carril] = enLog(0.6f)
                    espectro[2 * carril + 1] = enLog(0.6f)
                }
                patron.avanzar(CUADRO, t, espectro)
                t += CUADRO_MS
            }
        }
        for (c in 0 until 4) {
            var vistos = 0
            for (k in 0 until 6) {
                val centro = c * 120 * CUADRO_MS + (k * 20 + 10) * CUADRO_MS
                if (patron.hubo(c, centro, 40.0)) vistos++
            }
            assertTrue("carril $c vistos $vistos", vistos >= 4)
        }
        assertFalse(patron.hubo(0, 3 * 120 * CUADRO_MS + 10 * CUADRO_MS, 40.0))
    }
}
