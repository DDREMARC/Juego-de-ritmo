package com.dremarc.juegoderitmo

object ParesDeCirculos {
    const val RADIO = 0.035f
    const val LARGO_DEL_CUERPO = 0.11f
    const val MARGEN = 0.07f
    const val EXTENSION_MINIMA = 0.15f
    const val EXTENSION_MAXIMA = 0.24f
    const val SUELO_LIBRE = Monigote.SUELO_Y + LARGO_DEL_CUERPO + MARGEN
    const val TECHO_LIBRE = Monigote.TECHO_Y - LARGO_DEL_CUERPO - MARGEN

    fun extension(u: Float): Float = EXTENSION_MINIMA + u.coerceIn(0f, 1f) * (EXTENSION_MAXIMA - EXTENSION_MINIMA)

    fun centro(u: Float, extension: Float): Float =
        SUELO_LIBRE + extension / 2f + u.coerceIn(0f, 1f) * (TECHO_LIBRE - SUELO_LIBRE - extension)

    fun yInferior(centro: Float, extension: Float): Float = centro - extension / 2f

    fun ySuperior(centro: Float, extension: Float): Float = centro + extension / 2f

    fun yDelCirculoInferior(centro: Float, extension: Float): Float = yInferior(centro, extension) + RADIO

    fun yDelCirculoSuperior(centro: Float, extension: Float): Float = ySuperior(centro, extension) - RADIO

    fun toca(centro: Float, extension: Float, yDelMonigote: Float, invertido: Boolean): Boolean {
        val a = if (invertido) yDelMonigote - LARGO_DEL_CUERPO else yDelMonigote
        val b = if (invertido) yDelMonigote else yDelMonigote + LARGO_DEL_CUERPO
        return b > yInferior(centro, extension) && a < ySuperior(centro, extension)
    }

    fun tocaUnaNota(centro: Float, extension: Float, yDeLaNota: Float): Boolean =
        yDeLaNota >= yInferior(centro, extension) - NotasDelMonigote.RADIO && yDeLaNota <= ySuperior(centro, extension) + NotasDelMonigote.RADIO
}
