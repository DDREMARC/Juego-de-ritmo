package com.dremarc.juegoderitmo

import kotlin.math.min

class DuracionDeAvisos {
    private val segundos = FloatArray(CLAVES)
    private var anterior = 0

    fun reiniciar() {
        for (i in 0 until CLAVES) segundos[i] = 0f
        anterior = 0
    }

    fun avanzar(clave: Int, delta: Float, contar: Boolean = true): Float {
        if (clave != anterior && (clave == PREGUNTA || clave == OFRECER)) segundos[clave] = 0f
        anterior = clave
        if (clave <= 0 || clave >= CLAVES) return 0f
        val limite = limiteDe(clave)
        val restante = limite - segundos[clave]
        if (restante <= 0f) return 0f
        if (contar) segundos[clave] += delta
        return min(1f, restante / SEGUNDOS_DE_DESVANECE)
    }

    fun agotado(clave: Int): Boolean = clave in 1 until CLAVES && segundos[clave] >= limiteDe(clave)

    companion object {
        const val SUBIENDO = 1
        const val PREGUNTA = 2
        const val OFRECER = 3
        const val NAVE = 4
        const val OLA = 5
        const val MONIGOTE = 6
        const val TECLA_NUEVA = 7
        const val PIANO = 8
        const val PIANO_BLOQUEADO = 9
        const val RECORD = 10
        const val CLAVES = 11
        const val SEGUNDOS_VISIBLES = 4f
        const val SEGUNDOS_DE_LA_PREGUNTA = 6f
        const val SEGUNDOS_DE_DESVANECE = 0.3f

        fun limiteDe(clave: Int): Float = if (clave == PREGUNTA) SEGUNDOS_DE_LA_PREGUNTA else SEGUNDOS_VISIBLES
    }
}
