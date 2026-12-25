package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max

class OndaCircular(val puntos: Int = 64) {
    private val amplitudes = FloatArray(puntos)
    private var maximo = MAXIMO_MINIMO

    fun amplitud(i: Int) = amplitudes[i]

    fun reiniciar() {
        amplitudes.fill(0f)
        maximo = MAXIMO_MINIMO
    }

    fun avanzar(segundos: Float, muestras: IntArray?) {
        if (segundos <= 0f) return
        val suavizado = 1f - exp(-segundos / SEGUNDOS_DE_SUAVIZADO)
        if (muestras == null || muestras.isEmpty()) {
            for (i in 0 until puntos) amplitudes[i] += (0f - amplitudes[i]) * suavizado
            return
        }
        maximo = max(MAXIMO_MINIMO, maximo * exp(-segundos / SEGUNDOS_DE_MEMORIA))
        for (m in muestras) maximo = max(maximo, abs(m) / 128f)
        val mitad = puntos / 2
        val paso = max(1, muestras.size / mitad)
        for (i in 0 until puntos) {
            val j = if (i < mitad) i else puntos - 1 - i
            val v = muestras[min(muestras.size - 1, j * paso)] / 128f
            val meta = (v / maximo).coerceIn(-1f, 1f)
            amplitudes[i] += (meta - amplitudes[i]) * suavizado
        }
    }

    private fun min(a: Int, b: Int) = if (a < b) a else b

    private companion object {
        const val MAXIMO_MINIMO = 0.04f
        const val SEGUNDOS_DE_SUAVIZADO = 0.03f
        const val SEGUNDOS_DE_MEMORIA = 3f
    }
}
