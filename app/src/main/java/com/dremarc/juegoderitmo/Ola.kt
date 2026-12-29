package com.dremarc.juegoderitmo

import kotlin.math.exp

class Ola {
    var y = 0.5f
    var subiendo = false
        private set
    var inercia = false
    var invertida = false
    var velocidadVertical = 0f
        private set
    val tamano = TamanoDeLaOla()

    val radio: Float
        get() = tamano.radio

    fun reiniciar() {
        velocidadVertical = 0f
        invertida = false
        tamano.reiniciar()
    }

    fun avanzar(segundos: Float, sostenido: Boolean, velocidad: Float) {
        val sube = sostenido != invertida
        subiendo = sube
        val meta = if (sube) velocidad else -velocidad
        velocidadVertical = if (inercia) {
            velocidadVertical + (meta - velocidadVertical) * (1f - exp(-segundos / SEGUNDOS_DE_INERCIA))
        } else {
            meta
        }
        y += velocidadVertical * segundos
        if (y <= 0f || y >= 1f) velocidadVertical = 0f
        y = y.coerceIn(0f, 1f)
    }

    companion object {
        const val RADIO = 0.03f
        const val RADIO_GRANDE = RADIO * TamanoDeLaOla.RELACION_GRANDE
        const val SEGUNDOS_DE_INERCIA = 0.12f
    }
}
