package com.dremarc.juegoderitmo

import kotlin.math.max
import kotlin.math.min

object Disposicion {
    const val Y_TITULO = 0.93f
    const val Y_VERSION = 0.814f
    const val Y_BOTON_PRINCIPAL = 0.634f
    const val Y_BOTON_BUSCAR = 0.40f
    const val HUECO_VERTICAL_DP = 5f
    const val SEPARACION_DE_LA_FILA_DP = 8f
    const val MARGEN_DE_TECLA_DP = 6f
    const val Y_REFLEJO_DP = 64f
    const val Y_MEMORIA_DP = 88f
    const val Y_AVISO_DEL_PIANO_DP = 110f
    const val Y_CAL_TITULO = 0.74f
    const val Y_CAL_PUNTOS = 0.56f
    const val Y_CAL_AYUDA = 0.43f
    const val Y_CAL_BOTONES = 0.22f
    const val SEPARACION_DE_LA_LINEA_DP = 14f
    const val PASO_DE_PUNTOS_DP = 22f
    const val RADIO_DE_PUNTO_DP = 7f

    fun bordeSuperiorDeLaFilaInferior(d: Float, capHeight: Float): Float = 14f * d + capHeight / 2f

    fun inicioDeLaBarraDeProgreso(izquierdo: Float, d: Float, anchoDelTiempo: Float): Float =
        izquierdo + 24f * d + max(anchoDelTiempo, 60f * d) + 14f * d

    fun inicioDelAviso(izquierdo: Float, d: Float, derechaDeLaVida: Float): Float =
        max(izquierdo + 32f * d, derechaDeLaVida + 14f * d)

    fun anchoDelAvisoCentrado(centro: Float, izquierda: Float, derecha: Float, minimo: Float): Float {
        val ancho = 2f * min(centro - izquierda, derecha - centro)
        return if (ancho >= minimo) ancho else derecha - izquierda
    }

    fun inicioDelAvisoCentrado(centro: Float, izquierda: Float, derecha: Float, minimo: Float): Float {
        val ancho = 2f * min(centro - izquierda, derecha - centro)
        return if (ancho >= minimo) centro - ancho / 2f else izquierda
    }

    fun yDeLaFilaDeAjustes(ryDeLaFila: Float, d: Float): Float = ryDeLaFila + SEPARACION_DE_LA_FILA_DP * d

    fun yDelAviso(yDeLaFila: Float, ryDeLaFila: Float, d: Float, capPequena: Float): Float =
        yDeLaFila + ryDeLaFila + HUECO_VERTICAL_DP * d + capPequena

    fun yDelEstado(yDelAviso: Float, d: Float, capCuerpo: Float): Float =
        yDelAviso + HUECO_VERTICAL_DP * d + capCuerpo
}
