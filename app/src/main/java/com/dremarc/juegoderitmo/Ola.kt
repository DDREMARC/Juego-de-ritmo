package com.dremarc.juegoderitmo

class Ola {
    var y = 0.5f
    var subiendo = false
        private set

    fun avanzar(segundos: Float, sostenido: Boolean, velocidad: Float) {
        subiendo = sostenido
        y += (if (sostenido) velocidad else -velocidad) * segundos
        y = y.coerceIn(0f, 1f)
    }

    companion object {
        const val RADIO = 0.03f
    }
}
