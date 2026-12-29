package com.dremarc.juegoderitmo

import kotlin.math.abs

class RelojDeLaCancion {
    var valor = Double.NaN
    var salto = false
        private set

    fun avanzar(posicionMs: Long, tiempoMs: Double): Double {
        salto = false
        if (posicionMs < 0L) {
            valor = Double.NaN
        } else {
            val q = posicionMs - tiempoMs
            salto = !valor.isNaN() && abs(q - valor) > MS_DE_SALTO
            valor = if (valor.isNaN() || salto) q else valor + (q - valor) * FACTOR
        }
        return valor
    }

    private companion object {
        const val MS_DE_SALTO = 250.0
        const val FACTOR = 0.03
    }
}

object DetectorDeReinicio {
    const val MS_DE_RETROCESO = 3000L
    const val MS_DE_INICIO = 3000L

    fun esReinicio(anteriorMs: Long, ahoraMs: Long): Boolean =
        anteriorMs >= 0L && ahoraMs >= 0L && ahoraMs <= MS_DE_INICIO && ahoraMs < anteriorMs - MS_DE_RETROCESO
}
