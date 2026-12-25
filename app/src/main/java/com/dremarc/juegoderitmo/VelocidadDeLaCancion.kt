package com.dremarc.juegoderitmo

import kotlin.math.exp

class VelocidadDeLaCancion {
    var factor = 1f
        private set

    fun reiniciar() {
        factor = 1f
    }

    fun avanzar(segundos: Float, bpm: Double, intensidad: Float) {
        if (segundos <= 0f) return
        val tempo = if (bpm > 0) ((bpm - 70.0) / 110.0).coerceIn(0.0, 1.0).toFloat() else TEMPO_DESCONOCIDO
        val meta = (MINIMO + PESO_DEL_TEMPO * tempo + PESO_DE_LA_INTENSIDAD * intensidad.coerceIn(0f, 1f)).coerceIn(MINIMO, MAXIMO)
        factor += (meta - factor) * (1f - exp(-segundos / SEGUNDOS_DE_SUAVIZADO))
    }

    companion object {
        const val MINIMO = 0.8f
        const val MAXIMO = 1.4f
        private const val PESO_DEL_TEMPO = 0.35f
        private const val PESO_DE_LA_INTENSIDAD = 0.25f
        private const val TEMPO_DESCONOCIDO = 0.4f
        private const val SEGUNDOS_DE_SUAVIZADO = 5f
    }
}
