package com.dremarc.juegoderitmo

import kotlin.math.exp

class RitmoDeLaOla {
    var factor = 1f
        private set

    fun reiniciar() {
        factor = 1f
    }

    fun avanzar(segundos: Float, reconocida: Boolean, bpm: Double, intensidad: Float) {
        if (segundos <= 0f) return
        val meta = if (reconocida) metaReconocida(bpm, intensidad) else 1f
        factor += (meta - factor) * (1f - exp(-segundos / SEGUNDOS_DE_SUAVIZADO))
    }

    companion object {
        const val MINIMO = 1f
        const val MAXIMO = 1.5f
        const val BASE_AL_RECONOCER = 0.1f
        const val PESO_DEL_RITMO = 0.4f
        const val SEGUNDOS_DE_SUAVIZADO = 3f

        fun metaReconocida(bpm: Double, intensidad: Float): Float {
            val tempo = if (bpm > 0) ((bpm - 70.0) / 110.0).coerceIn(0.0, 1.0).toFloat() else 0.4f
            val ritmo = 0.5f * tempo + 0.5f * intensidad.coerceIn(0f, 1f)
            return (MINIMO + BASE_AL_RECONOCER + PESO_DEL_RITMO * ritmo).coerceIn(MINIMO, MAXIMO)
        }
    }
}
