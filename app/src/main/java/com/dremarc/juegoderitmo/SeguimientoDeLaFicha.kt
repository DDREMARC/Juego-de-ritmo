package com.dremarc.juegoderitmo

class SeguimientoDeLaFicha(
    private val hayAcceso: () -> Boolean,
    private val leerFicha: () -> FichaDeMusica?,
) {
    var ficha: FichaDeMusica? = null
        private set
    var accesoALaMusica = false
        private set
    private var posicionAncla = 0L
    private var horaAncla = 0.0
    private var retrocesoVisto = false
    private var segundosSinLeer = SEGUNDOS_ENTRE_PREGUNTAS

    fun posicion(horaMs: Double): Long {
        val f = ficha ?: return -1L
        if (!f.reproduciendo) return posicionAncla
        val pos = posicionAncla + (horaMs - horaAncla).toLong()
        return if (f.duracionMs > 0L) pos.coerceAtMost(f.duracionMs) else pos
    }

    fun avanzar(segundos: Float, horaMs: Double) {
        segundosSinLeer += segundos
        if (segundosSinLeer < SEGUNDOS_ENTRE_PREGUNTAS) return
        segundosSinLeer = 0f
        accesoALaMusica = hayAcceso()
        val f = if (accesoALaMusica) leerFicha() else null
        val previa = ficha
        ficha = f
        if (f == null) {
            retrocesoVisto = false
            return
        }
        val misma = previa != null && previa.reproduciendo && f.reproduciendo &&
            previa.titulo == f.titulo && previa.artista == f.artista && previa.duracionMs == f.duracionMs
        if (misma && f.posicionMs < posicionAncla + (horaMs - horaAncla).toLong() - MS_DE_RETROCESO_DUDOSO && !retrocesoVisto) {
            retrocesoVisto = true
            return
        }
        retrocesoVisto = false
        posicionAncla = f.posicionMs
        horaAncla = horaMs
    }

    private companion object {
        const val SEGUNDOS_ENTRE_PREGUNTAS = 0.25f
        const val MS_DE_RETROCESO_DUDOSO = 500L
    }
}
