package com.dremarc.juegoderitmo

import kotlin.math.max

object Disposicion {
    const val Y_TITULO = 0.93f
    const val Y_VERSION = 0.814f
    const val Y_BOTON_PRINCIPAL = 0.634f
    const val Y_BOTON_BUSCAR = 0.40f
    const val HUECO_VERTICAL_DP = 5f
    const val SEPARACION_DE_LA_FILA_DP = 8f
    const val MARGEN_DE_TECLA_DP = 6f

    fun bordeSuperiorDeLaFilaInferior(d: Float, capHeight: Float): Float = 14f * d + capHeight / 2f

    fun inicioDeLaBarraDeProgreso(izquierdo: Float, d: Float, anchoDelTiempo: Float): Float =
        izquierdo + 24f * d + max(anchoDelTiempo, 60f * d) + 14f * d

    fun inicioDelAviso(izquierdo: Float, d: Float, derechaDeLaVida: Float): Float =
        max(izquierdo + 32f * d, derechaDeLaVida + 14f * d)

    fun yDeLaFilaDeAjustes(ryDeLaFila: Float, d: Float): Float = ryDeLaFila + SEPARACION_DE_LA_FILA_DP * d

    fun yDelAviso(yDeLaFila: Float, ryDeLaFila: Float, d: Float, capPequena: Float): Float =
        yDeLaFila + ryDeLaFila + HUECO_VERTICAL_DP * d + capPequena

    fun yDelEstado(yDelAviso: Float, d: Float, capCuerpo: Float): Float =
        yDelAviso + HUECO_VERTICAL_DP * d + capCuerpo
}
