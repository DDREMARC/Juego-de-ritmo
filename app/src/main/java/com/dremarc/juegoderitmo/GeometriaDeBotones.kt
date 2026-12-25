package com.dremarc.juegoderitmo

import kotlin.math.abs

object GeometriaDeBotones {
    const val MARGEN_VERTICAL = 1.1f

    fun contiene(x: Float, y: Float, centroX: Float, centroY: Float, rx: Float, ry: Float): Boolean =
        abs(x - centroX) <= rx && abs(y - centroY) <= ry * MARGEN_VERTICAL

    fun yDePantalla(yDelToque: Int, alto: Float): Float = alto - yDelToque

    fun seTocan(x1: Float, rx1: Float, y1: Float, ry1: Float, x2: Float, rx2: Float, y2: Float, ry2: Float): Boolean =
        abs(x1 - x2) < rx1 + rx2 && abs(y1 - y2) < (ry1 + ry2) * MARGEN_VERTICAL
}
