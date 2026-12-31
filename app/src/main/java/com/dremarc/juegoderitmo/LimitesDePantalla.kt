package com.dremarc.juegoderitmo

import kotlin.math.hypot
import kotlin.math.max

object LimitesDePantalla {
    const val HOLGURA_DE_VIDA = 1.5f
    const val MARGEN_X = 0.15f

    fun saliPorLaIzquierda(x: Float, mitadDelAncho: Float, margen: Float): Boolean = x + mitadDelAncho + margen < 0f

    fun segundosParaCruzar(recorrido: Float, rapidez: Float): Float = if (rapidez <= 0f) Float.POSITIVE_INFINITY else recorrido / rapidez

    fun vidaSegura(recorrido: Float, rapidezMinima: Float): Float = segundosParaCruzar(recorrido, rapidezMinima) * HOLGURA_DE_VIDA

    fun recorridoMaximo(aspecto: Float, margen: Float): Float = hypot(aspecto + 2f * margen, 1f + 2f * margen)

    fun segundosParaSalirPorLaIzquierda(xInicial: Float, mitadDelAncho: Float, margen: Float, velocidad: Float): Float =
        segundosParaCruzar(max(0f, xInicial + mitadDelAncho + margen), velocidad)

    fun radioDeRetiroDelAnillo(origenX: Float, origenY: Float, aspecto: Float, mitadDeLaBanda: Float, margen: Float): Float =
        hypot(max(origenX, 1f - origenX) * aspecto, max(origenY, 1f - origenY)) + mitadDeLaBanda + margen
}
