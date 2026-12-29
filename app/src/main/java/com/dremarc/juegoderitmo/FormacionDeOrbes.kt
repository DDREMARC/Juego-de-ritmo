package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class FormacionDeOrbes {
    private var reloj = 0.0
    val segundos: Float get() = reloj.toFloat()
    var centroX = CENTRO_X
        private set
    var centroY = CENTRO_Y
        private set
    var giro = 0f
        private set

    fun avanzar(dt: Float) {
        if (dt <= 0f) return
        reloj += dt
        calcular()
    }

    fun reiniciar() {
        reloj = 0.0
        calcular()
    }

    private fun calcular() {
        val t = reloj
        centroY = CENTRO_Y + AMPLITUD_Y * sin(2.0 * PI * t / PERIODO_Y).toFloat()
        centroX = CENTRO_X + AMPLITUD_X * sin(2.0 * PI * t / PERIODO_X + FASE_X).toFloat()
        giro = (VELOCIDAD_DE_GIRO * t % (2.0 * PI)).toFloat()
    }

    fun xDelOrbe(desfase: Float, aspecto: Float): Float = centroX + cos(giro + desfase) * RADIO / aspecto

    fun yDelOrbe(desfase: Float): Float = centroY + sin(giro + desfase) * RADIO

    init {
        calcular()
    }

    companion object {
        const val CENTRO_X = 0.82f
        const val CENTRO_Y = 0.425f
        const val AMPLITUD_X = 0.04f
        const val AMPLITUD_Y = 0.18f
        const val PERIODO_X = 9f
        const val PERIODO_Y = 14f
        const val FASE_X = 1.3
        const val RADIO = 0.09f
        const val VELOCIDAD_DE_GIRO = 0.35f
        const val VELOCIDAD_DE_REACOMODO = 1.2f

        const val BANDA_X_MIN = 0.70f
        const val BANDA_X_MAX = 0.95f
        const val BANDA_Y_MIN = 0.15f
        const val BANDA_Y_MAX = 0.70f

        fun xMinimaDelOrbe(aspecto: Float): Float = CENTRO_X - AMPLITUD_X - RADIO / aspecto

        fun desfaseDelPuesto(puesto: Int, total: Int): Float = (2.0 * PI * puesto / total).toFloat()
    }
}
