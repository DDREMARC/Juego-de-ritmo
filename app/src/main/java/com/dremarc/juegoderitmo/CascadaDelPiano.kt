package com.dremarc.juegoderitmo

import kotlin.math.pow

object CascadaDelPiano {
    const val PISO = 0.15f
    const val CIMA = 1f
    const val PROFUNDIDAD_MAXIMA = 1.1f
    const val PENDIENTE_FINAL = 0.08f
    const val DESCENSO_ATRAS = 0.6f
    const val D_MINIMA = -0.25f
    const val ESCALA_CERCA = 0.85f
    const val ESCALA_LEJOS = 0.44f
    const val EXPONENTE_DE_LA_CURVA = 2.3f
    const val COLA_HASTA = 0.3f
    const val COLA_PENDIENTE = 0.55f
    const val ALTURA_DE_LA_COLA = COLA_HASTA * COLA_PENDIENTE

    fun altura(d: Float): Float {
        if (d >= 1f) return 1f
        if (d <= 0f) {
            val u = (d / PROFUNDIDAD_MAXIMA).coerceAtLeast(-0.16f)
            return (u * DESCENSO_ATRAS).coerceIn(-0.1f, 0f)
        }
        if (d <= COLA_HASTA) return COLA_PENDIENTE * d
        val largo = 1f - COLA_HASTA
        val s = (d - COLA_HASTA) / largo
        val s2 = s * s
        val s3 = s2 * s
        val h00 = 2f * s3 - 3f * s2 + 1f
        val h10 = s3 - 2f * s2 + s
        val h01 = -2f * s3 + 3f * s2
        val h11 = s3 - s2
        return h00 * ALTURA_DE_LA_COLA + h10 * COLA_PENDIENTE * largo + h01 + h11 * PENDIENTE_FINAL * largo
    }

    fun escalaDeAltura(altura: Float): Float {
        val resto = 1f - altura.coerceIn(-0.1f, 1f)
        val curva = if (resto >= 1f) 1f + (resto - 1f) * EXPONENTE_DE_LA_CURVA else resto.pow(EXPONENTE_DE_LA_CURVA)
        return ESCALA_LEJOS + (ESCALA_CERCA - ESCALA_LEJOS) * curva
    }

    fun escala(d: Float): Float = escalaDeAltura(altura(d.coerceAtLeast(D_MINIMA)))
}
