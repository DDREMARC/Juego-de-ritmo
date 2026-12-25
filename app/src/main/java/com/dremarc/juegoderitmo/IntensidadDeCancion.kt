package com.dremarc.juegoderitmo

import kotlin.math.exp
import kotlin.math.expm1
import kotlin.math.max
import kotlin.math.min

class IntensidadDeCancion {
    var valor = 0f
        private set

    private val horas = DoubleArray(CAPACIDAD)
    private var primero = 0
    private var cantidad = 0

    fun reiniciar() {
        valor = 0f
        primero = 0
        cantidad = 0
    }

    fun avanzar(segundos: Float, tMs: Double, golpe: Boolean, espectro: FloatArray, bpm: Double) {
        if (segundos <= 0f) return
        if (golpe) agregar(tMs)
        while (cantidad > 0 && tMs - horas[primero] > VENTANA_MS) {
            primero = (primero + 1) % CAPACIDAD
            cantidad--
        }
        val golpesPorSegundo = cantidad / (VENTANA_MS / 1000.0)
        val parteDeGolpes = min(1.0, golpesPorSegundo / GOLPES_POR_SEGUNDO_TOPE).toFloat()

        var maximo = 0f
        var total = 0f
        for (v in espectro) {
            val lineal = expm1(v.toDouble()).toFloat() / 10f
            maximo = max(maximo, lineal)
            total += lineal
        }
        var densidad = 0f
        var pesoDeGraves = 0f
        if (maximo > 1e-4f && total > 1e-4f) {
            var arriba = 0
            for (v in espectro) if (expm1(v.toDouble()).toFloat() / 10f >= 0.45f * maximo) arriba++
            densidad = arriba.toFloat() / espectro.size
            val graves = min(3, espectro.size)
            var suma = 0f
            for (i in 0 until graves) suma += expm1(espectro[i].toDouble()).toFloat() / 10f
            pesoDeGraves = ((suma / total - 0.2f) / 0.4f).coerceIn(0f, 1f)
        }
        val tempo = if (bpm > 0) ((bpm - 70.0) / 110.0).coerceIn(0.0, 1.0).toFloat() else 0.3f

        val objetivo = 0.4f * parteDeGolpes + 0.25f * densidad + 0.2f * tempo + 0.15f * pesoDeGraves
        valor += (objetivo - valor) * (1f - exp(-segundos / SEGUNDOS_DE_SUAVIZADO))
        valor = valor.coerceIn(0f, 1f)
    }

    private fun agregar(tMs: Double) {
        if (cantidad == CAPACIDAD) {
            primero = (primero + 1) % CAPACIDAD
            cantidad--
        }
        horas[(primero + cantidad) % CAPACIDAD] = tMs
        cantidad++
    }

    private companion object {
        const val CAPACIDAD = 64
        const val VENTANA_MS = 4000.0
        const val GOLPES_POR_SEGUNDO_TOPE = 4.5
        const val SEGUNDOS_DE_SUAVIZADO = 6f
    }
}
