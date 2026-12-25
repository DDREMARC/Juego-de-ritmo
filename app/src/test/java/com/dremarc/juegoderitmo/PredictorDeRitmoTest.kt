package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO_MS = 1000.0 / 60.0

private class Cancion(val tramos: List<Pair<Double, Int>>) {
    fun golpes(hastaMs: Double): List<Double> {
        val lista = ArrayList<Double>()
        var t = 0.0
        for ((duracion, bpm) in tramos) {
            val periodo = 60000.0 / bpm
            var b = t
            while (b < t + duracion && b < hastaMs) {
                lista.add(b)
                b += periodo
            }
            t += duracion
        }
        return lista
    }
}

private fun alimentar(predictor: PredictorDeRitmo, cancion: Cancion, hastaMs: Double, ruido: Boolean = false): List<Double> {
    val golpes = cancion.golpes(hastaMs)
    var semilla = 77
    var t = 0.0
    var siguiente = 0
    while (t < hastaMs) {
        var v = 0f
        while (siguiente < golpes.size && golpes[siguiente] <= t) {
            if (t - golpes[siguiente] < CUADRO_MS) v = 1f
            siguiente++
        }
        if (ruido) {
            semilla = semilla * 1103515245 + 12345
            v += ((semilla shr 16 and 0x7FFF) / 32768f) * 0.15f
        }
        predictor.agregar(v, t)
        t += CUADRO_MS
    }
    return golpes
}

private fun distanciaAlGolpe(golpes: List<Double>, t: Double, periodo: Double, desde: Double): Double {
    val ultimo = golpes.last()
    var mejor = Double.MAX_VALUE
    var g = desde
    for (cand in golpes) mejor = minOf(mejor, abs(cand - t))
    var extra = ultimo
    while (extra < t + periodo) {
        mejor = minOf(mejor, abs(extra - t))
        extra += periodo
    }
    return mejor
}

class PredictorDeRitmoTest {

    private fun probar(bpm: Int, ruido: Boolean = false) {
        val predictor = PredictorDeRitmo()
        val cancion = Cancion(listOf(20000.0 to bpm))
        val golpes = alimentar(predictor, cancion, 12000.0, ruido)
        val periodo = 60000.0 / bpm
        val relacion = predictor.periodoMs / periodo
        assertTrue("bpm=$bpm estimo ${predictor.bpm}", abs(relacion - 1.0) < 0.03)
        assertTrue("confianza ${predictor.confianza}", predictor.confianza > 0.5f)
        val proximo = predictor.proximoGolpe(12000.0)
        var cerca = Double.MAX_VALUE
        for (k in -2..200) cerca = minOf(cerca, abs(proximo - (k * periodo + golpes[0])))
        assertTrue("bpm=$bpm el golpe previsto cae a $cerca ms de uno real", cerca < 40.0)
    }

    @Test fun `sigue 90 BPM`() = probar(90)
    @Test fun `sigue 120 BPM`() = probar(120)
    @Test fun `sigue 174 BPM`() = probar(174)
    @Test fun `sigue 90 BPM con ruido de fondo`() = probar(90, ruido = true)
    @Test fun `sigue 174 BPM con ruido de fondo`() = probar(174, ruido = true)

    @Test fun `prefiere la octava cercana a 120`() {
        val predictor = PredictorDeRitmo()
        alimentar(predictor, Cancion(listOf(20000.0 to 150)), 12000.0)
        assertTrue("estimo ${predictor.bpm}", abs(predictor.bpm - 150) < 5 || abs(predictor.bpm - 75) < 3)
    }

    @Test fun `un cambio de tempo se alcanza despues de unos segundos`() {
        val predictor = PredictorDeRitmo()
        alimentar(predictor, Cancion(listOf(10000.0 to 120, 20000.0 to 150)), 24000.0)
        assertTrue("estimo ${predictor.bpm}", abs(predictor.bpm - 150) < 6)
        val periodo = 60000.0 / 150
        val proximo = predictor.proximoGolpe(24000.0)
        var cerca = Double.MAX_VALUE
        for (k in 0..100) cerca = minOf(cerca, abs(proximo - (10000.0 + k * periodo)))
        assertTrue("fase a $cerca ms", cerca < 45.0)
    }

    @Test fun `sin ritmo la confianza es baja`() {
        val silencio = PredictorDeRitmo()
        for (i in 0 until 600) silencio.agregar(0f, i * CUADRO_MS)
        assertEquals(0f, silencio.confianza, 0f)

        val ruido = PredictorDeRitmo()
        var semilla = 5
        for (i in 0 until 900) {
            semilla = semilla * 1103515245 + 12345
            ruido.agregar(((semilla shr 16 and 0x7FFF) / 32768f), i * CUADRO_MS)
        }
        assertTrue("confianza ${ruido.confianza}", ruido.confianza < 0.35f)
    }

    @Test fun `un golpe fuera de tiempo no mueve la estimacion`() {
        val predictor = PredictorDeRitmo()
        val cancion = Cancion(listOf(30000.0 to 120))
        alimentar(predictor, cancion, 10000.0)
        val antes = predictor.periodoMs
        val faseAntes = predictor.faseMs
        val golpes = cancion.golpes(16000.0)
        var t = 10000.0
        var i = golpes.indexOfFirst { it >= 10000.0 }
        while (t < 16000.0) {
            var v = 0f
            if (i < golpes.size && golpes[i] <= t) {
                v = 1f
                i++
            }
            if (abs(t - 13250.0) < CUADRO_MS) v = 1f
            predictor.agregar(v, t)
            t += CUADRO_MS
        }
        assertEquals(antes, predictor.periodoMs, antes * 0.03)
        val periodo = antes
        var d = (predictor.faseMs - faseAntes) % periodo
        if (d > periodo / 2) d -= periodo
        if (d < -periodo / 2) d += periodo
        assertTrue("la fase se movio $d", abs(d) < 40.0)
    }

    @Test fun `reiniciar borra todo`() {
        val predictor = PredictorDeRitmo()
        alimentar(predictor, Cancion(listOf(20000.0 to 120)), 10000.0)
        predictor.reiniciar()
        assertEquals(0.0, predictor.periodoMs, 0.0)
        assertEquals(0f, predictor.confianza, 0f)
        assertTrue(predictor.proximoGolpe(1000.0).isNaN())
    }

    @Test fun `el golpe mas cercano cae en la rejilla`() {
        val predictor = PredictorDeRitmo()
        alimentar(predictor, Cancion(listOf(20000.0 to 120)), 10000.0)
        val g = predictor.golpeMasCercano(15030.0)
        assertEquals(0.0, ((g - predictor.faseMs) / predictor.periodoMs).let { it - it.roundToInt() }, 1e-6)
        assertTrue(abs(g - 15030.0) <= predictor.periodoMs / 2 + 1e-6)
    }

    @Test fun `una hora negativa no rompe nada`() {
        val predictor = PredictorDeRitmo()
        predictor.agregar(1f, -12.0)
        predictor.agregar(1f, -0.5)
        predictor.agregar(1f, 0.0)
        assertEquals(0f, predictor.confianza, 0f)
    }
}
