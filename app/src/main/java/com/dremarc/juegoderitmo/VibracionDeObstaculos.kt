package com.dremarc.juegoderitmo

object VibracionDeObstaculos {
    const val BASE = 0.030f
    const val POR_PULSO = 0.010f
    const val POR_AGUDOS = 0.010f
    const val ESCALA_MINIMA = 0.88f
    const val ESCALA_DE_LATIDO = 0.07f
    const val MARGEN_DE_DIBUJO = 1.1f

    fun desplazamiento(onda: Float, pulso: Float, agudos: Float): Float {
        val amplitud = BASE + POR_PULSO * pulso.coerceIn(0f, 1f) + POR_AGUDOS * agudos.coerceIn(0f, 1f)
        return onda.coerceIn(-1f, 1f) * amplitud
    }

    fun maximoDeDesplazamiento(): Float = BASE + POR_PULSO + POR_AGUDOS

    fun escalaDeLatido(pulso: Float): Float = ESCALA_MINIMA + ESCALA_DE_LATIDO * pulso.coerceIn(0f, 1f)

    fun escalaDeDibujo(radioMaximo: Float, pulso: Float): Float =
        escalaDeLatido(pulso) / (radioMaximo.coerceAtLeast(0.01f) * MARGEN_DE_DIBUJO)

    fun extensionMaxima(): Float = (ESCALA_MINIMA + ESCALA_DE_LATIDO) * (1f + maximoDeDesplazamiento())

    fun indice(punto: Int, semilla: Int, puntos: Int): Int {
        val v = (punto * 3 + semilla * 7) % puntos
        return if (v < 0) v + puntos else v
    }

    fun radioDeCreacion(base: Float, azar: Float, agudos: Float): Float {
        val u = 0.6f * azar.coerceIn(0f, 1f) + 0.4f * agudos.coerceIn(0f, 1f)
        return base * (0.65f + 0.85f * u)
    }
}
