package com.dremarc.juegoderitmo

enum class Estado { OYENDO, NADA_SUENA, VOLUMEN_EN_CERO, NO_ME_DEJAN }

/**
 * Distingue «no suena nada» de «suena, pero no me dejan oírlo».
 * La música suave igual trae números distintos de cero; el silencio trae puros ceros.
 */
class DetectorDeSilencio(private val segundosDeEspera: Float = 2f) {

    private var anterior = IntArray(0)
    private var segundosSinSonido = 0f
    private var habiaMusica = false

    fun revisar(muestras: IntArray?, segundos: Float, hayMusica: Boolean, volumen: Int): Estado {
        if (hayMusica && !habiaMusica) segundosSinSonido = 0f
        habiaMusica = hayMusica
        if (muestras != null && traeSonidoNuevo(muestras)) {
            segundosSinSonido = 0f
        } else {
            segundosSinSonido += segundos
        }
        return when {
            segundosSinSonido < segundosDeEspera -> Estado.OYENDO
            !hayMusica -> Estado.NADA_SUENA
            volumen == 0 -> Estado.VOLUMEN_EN_CERO
            else -> Estado.NO_ME_DEJAN
        }
    }

    /** Al pausar, Android puede repetir el mismo pedazo: si es idéntico al anterior, no es nuevo. */
    private fun traeSonidoNuevo(muestras: IntArray): Boolean {
        val nuevo = muestras.any { it != 0 } && !muestras.contentEquals(anterior)
        if (anterior.size != muestras.size) anterior = IntArray(muestras.size)
        muestras.copyInto(anterior)
        return nuevo
    }
}
