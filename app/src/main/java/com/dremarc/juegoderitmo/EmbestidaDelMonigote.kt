package com.dremarc.juegoderitmo

import kotlin.math.min

class EmbestidaDelMonigote {
    var x = 0f
        private set
    var enfriamiento = 0f
        private set
    var segundosActiva = 0f
        private set
    var enRafaga = false
        private set

    val puede: Boolean
        get() = enfriamiento <= 0f

    val progresoDelEnfriamiento: Float
        get() = if (enfriamiento <= 0f) 1f else 1f - enfriamiento / ENFRIAMIENTO_S

    fun reiniciar() {
        x = 0f
        enfriamiento = 0f
        segundosActiva = 0f
        enRafaga = false
    }

    fun iniciar(): Boolean {
        if (!puede) return false
        enfriamiento = ENFRIAMIENTO_S
        segundosActiva = 0f
        enRafaga = true
        return true
    }

    fun avanzar(segundos: Float) {
        if (segundos <= 0f) return
        if (enfriamiento > 0f) enfriamiento = maxOf(0f, enfriamiento - segundos)
        if (enRafaga) {
            segundosActiva += segundos
            val u = min(1f, segundosActiva / SEGUNDOS_DE_RAFAGA)
            x = DISTANCIA * (1f - (1f - u) * (1f - u))
            if (u >= 1f) enRafaga = false
        } else if (x > 0f) {
            x = maxOf(0f, x - VELOCIDAD_DE_RETORNO * segundos)
        }
    }

    fun desplazamientoEnMs(velocidadDelMundo: Float): Double =
        if (velocidadDelMundo <= 0f) 0.0 else x / velocidadDelMundo * 1000.0

    companion object {
        const val DISTANCIA = 0.11f
        const val SEGUNDOS_DE_RAFAGA = 0.14f
        const val VELOCIDAD_DE_RETORNO = 0.085f
        const val ENFRIAMIENTO_S = 1.5f
    }
}
