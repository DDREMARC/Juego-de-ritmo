package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min

class ModoDeVista {
    var mezcla = 0f
        private set
    var enPrimeraPersona = false
        private set
    var transitando = false
        private set
    var pendiente = false
        private set
    var segundosEnElModo = 0f
        private set

    private var avance = 0f
    private var volverAlTerminar = false
    private var corto = 0f
    private var largo = 0f
    private var sostenido = 0f

    fun reiniciar() {
        mezcla = 0f
        enPrimeraPersona = false
        transitando = false
        pendiente = false
        volverAlTerminar = false
        segundosEnElModo = 0f
        avance = 0f
        corto = 0f
        largo = 0f
        sostenido = 0f
    }

    fun forzarCambio() {
        if (transitando) return
        comenzarCambio()
    }

    fun comenzarCambio() {
        if (transitando) return
        pendiente = false
        enPrimeraPersona = !enPrimeraPersona
        transitando = true
        segundosEnElModo = 0f
        sostenido = 0f
    }

    fun volverDeLado() {
        pendiente = false
        if (transitando) {
            volverAlTerminar = true
        } else if (enPrimeraPersona) {
            comenzarCambio()
        }
    }

    fun animar(segundos: Float) {
        if (segundos <= 0f || !transitando) return
        val paso = segundos / SEGUNDOS_DE_CAMBIO
        avance = min(1f, avance + paso)
        val base = if (enPrimeraPersona) avance else 1f - avance
        mezcla = base * base * (3f - 2f * base)
        if (avance >= 1f) {
            transitando = false
            avance = 0f
            mezcla = if (enPrimeraPersona) 1f else 0f
            if (volverAlTerminar) {
                volverAlTerminar = false
                if (enPrimeraPersona) comenzarCambio()
            }
        }
    }

    fun avanzar(segundos: Float, energia: Float) {
        if (segundos <= 0f) return
        if (transitando) {
            animar(segundos)
            return
        }
        if (pendiente) return
        segundosEnElModo += segundos
        corto += (energia - corto) * (1f - exp(-segundos / SEGUNDOS_CORTO))
        largo += (energia - largo) * (1f - exp(-segundos / SEGUNDOS_LARGO))
        sostenido = if (abs(corto - largo) >= DIFERENCIA_FUERTE) sostenido + segundos else 0f
        val porEnergia = segundosEnElModo >= MINIMO_EN_EL_MODO && sostenido >= SEGUNDOS_SOSTENIDOS
        if (porEnergia) pendiente = true
    }

    companion object {
        const val SEGUNDOS_DE_CAMBIO = 1.5f
        const val MINIMO_EN_EL_MODO = 20f
        private const val SEGUNDOS_CORTO = 1f
        private const val SEGUNDOS_LARGO = 10f
        private const val DIFERENCIA_FUERTE = 0.3f
        private const val SEGUNDOS_SOSTENIDOS = 0.4f
    }
}
