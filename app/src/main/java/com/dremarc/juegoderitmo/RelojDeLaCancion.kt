package com.dremarc.juegoderitmo

import kotlin.math.abs

class RelojDeLaCancion {
    var valor = Double.NaN

    fun avanzar(posicionMs: Long, tiempoMs: Double): Double {
        if (posicionMs < 0L) {
            valor = Double.NaN
        } else {
            val q = posicionMs - tiempoMs
            valor = if (valor.isNaN() || abs(q - valor) > MS_DE_SALTO) q else valor + (q - valor) * FACTOR
        }
        return valor
    }

    private companion object {
        const val MS_DE_SALTO = 250.0
        const val FACTOR = 0.03
    }
}
