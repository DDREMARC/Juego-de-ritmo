package com.dremarc.juegoderitmo

import kotlin.math.exp
import kotlin.math.max

class TamanoDeLaOla {
    var segundosGrande = 0f
        private set
    var escala = 1f
        private set

    val grande: Boolean
        get() = segundosGrande > 0f

    val radio: Float
        get() = Ola.RADIO * escala

    fun reiniciar() {
        segundosGrande = 0f
        escala = 1f
    }

    fun agrandar(segundos: Float) {
        segundosGrande = max(segundosGrande, segundos)
    }

    fun avanzar(segundos: Float) {
        if (segundos <= 0f) return
        segundosGrande = max(0f, segundosGrande - segundos)
        val meta = if (grande) RELACION_GRANDE else 1f
        escala += (meta - escala) * (1f - exp(-segundos / SEGUNDOS_DE_CAMBIO))
    }

    companion object {
        const val RELACION_GRANDE = 1.5f
        const val SEGUNDOS_DE_CAMBIO = 0.5f
    }
}
