package com.dremarc.juegoderitmo

import kotlin.math.pow

object CascadaDelPiano {
    const val PROFUNDIDAD_MAXIMA = 1.1f
    const val ANTES_DE_SUBIR = 0.06f
    const val DESPUES_DE_SUBIR = 0.9f
    const val PENDIENTE_FINAL = 0.08f
    const val DESCENSO_ATRAS = 0.6f
    const val D_MINIMA = -0.25f
    const val ESCALA_CERCA = 0.85f
    const val ESCALA_LEJOS = 0.44f
    const val EXPONENTE_DE_LA_CURVA = 2.3f

    fun altura(d: Float): Float {
        val u = (d / PROFUNDIDAD_MAXIMA).coerceIn(-0.16f, 1f)
        val t = ((u - ANTES_DE_SUBIR) / (DESPUES_DE_SUBIR - ANTES_DE_SUBIR)).coerceIn(0f, 1f)
        val suave = t * t * t * (t * (t * 6f - 15f) + 10f)
        val atras = if (u < 0f) u * DESCENSO_ATRAS else 0f
        return (suave * (1f - PENDIENTE_FINAL) + PENDIENTE_FINAL * u.coerceAtLeast(0f) + atras).coerceIn(-0.1f, 1f)
    }

    fun escalaDeAltura(altura: Float): Float {
        val resto = 1f - altura.coerceIn(-0.1f, 1f)
        val curva = if (resto >= 1f) 1f + (resto - 1f) * EXPONENTE_DE_LA_CURVA else resto.pow(EXPONENTE_DE_LA_CURVA)
        return ESCALA_LEJOS + (ESCALA_CERCA - ESCALA_LEJOS) * curva
    }

    fun escala(d: Float): Float = escalaDeAltura(altura(d.coerceAtLeast(D_MINIMA)))
}
