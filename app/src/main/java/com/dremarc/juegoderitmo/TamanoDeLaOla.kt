package com.dremarc.juegoderitmo

import kotlin.math.exp

class TamanoDeLaOla {
    var grande = true
        private set
    var escala = RELACION_GRANDE
        private set

    val radio: Float
        get() = Ola.RADIO * escala

    fun reiniciar() {
        grande = true
        escala = RELACION_GRANDE
    }

    fun avanzar(segundos: Float, intensidad: Float) {
        if (segundos <= 0f) return
        if (grande && intensidad >= UMBRAL_PARA_ACHICAR) grande = false
        if (!grande && intensidad <= UMBRAL_PARA_AGRANDAR) grande = true
        val meta = if (grande) RELACION_GRANDE else 1f
        escala += (meta - escala) * (1f - exp(-segundos / SEGUNDOS_DE_CAMBIO))
    }

    companion object {
        const val RELACION_GRANDE = 1.5f
        const val UMBRAL_PARA_ACHICAR = 0.62f
        const val UMBRAL_PARA_AGRANDAR = 0.45f
        const val SEGUNDOS_DE_CAMBIO = 0.5f
    }
}
