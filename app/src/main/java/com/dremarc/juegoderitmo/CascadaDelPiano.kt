package com.dremarc.juegoderitmo

object CascadaDelPiano {
    const val PISO = 1f - PistaRecta.TECLAS_Y / PistaRecta.ALTO
    const val CIMA = 1f - PistaRecta.HORIZONTE_Y / PistaRecta.ALTO
    const val PROFUNDIDAD_MAXIMA = 1.1f
    const val D_MINIMA = -0.25f
    const val ESCALA_CERCA = 1f
    const val ESCALA_LEJOS = (PistaRecta.HORIZONTE_Y - PistaRecta.FUGA_Y) / (PistaRecta.TECLAS_Y - PistaRecta.FUGA_Y)

    fun altura(d: Float): Float = d.coerceIn(D_MINIMA, 1f)

    fun escalaDeAltura(altura: Float): Float = PistaRecta.escalaEnY(PistaRecta.yDeProfundidad(altura.coerceIn(D_MINIMA, 1f)))

    fun escala(d: Float): Float = escalaDeAltura(altura(d))
}
