package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min

enum class Escena { ORBE, PRIMERA_PERSONA, OLA, MONIGOTE }

class ModoDeVista {
    var escena = Escena.ORBE
        private set
    var mezcla = 0f
        private set
    var mezclaOla = 0f
        private set
    var mezclaMonigote = 0f
        private set
    var transitando = false
        private set
    var pendiente = false
        private set
    var segundosEnElModo = 0f
        private set
    var porEnergia = true

    val enPrimeraPersona: Boolean
        get() = escena == Escena.PRIMERA_PERSONA

    val enOla: Boolean
        get() = escena == Escena.OLA

    val enMonigote: Boolean
        get() = escena == Escena.MONIGOTE

    private var desde = Escena.ORBE
    private var avance = 0f
    private var corto = 0f
    private var largo = 0f
    private var sostenido = 0f
    private var volverAlTerminar = false
    private var destinoPedido: Escena? = null

    fun reiniciar() {
        escena = Escena.ORBE
        desde = Escena.ORBE
        mezcla = 0f
        mezclaOla = 0f
        mezclaMonigote = 0f
        transitando = false
        pendiente = false
        destinoPedido = null
        volverAlTerminar = false
        segundosEnElModo = 0f
        avance = 0f
        corto = 0f
        largo = 0f
        sostenido = 0f
    }

    fun empezarEn(destino: Escena) {
        reiniciar()
        escena = destino
        desde = destino
        mezcla = fp(destino)
        mezclaOla = ola(destino)
        mezclaMonigote = mon(destino)
    }

    fun quedarseAqui() {
        pendiente = false
        destinoPedido = null
        volverAlTerminar = false
        if (transitando) animar(SEGUNDOS_DE_CAMBIO)
        segundosEnElModo = 0f
        sostenido = 0f
    }

    fun forzarCambio() {
        if (transitando) return
        comenzarCambio()
    }

    fun comenzarCambio() {
        if (transitando) return
        val pedido = destinoPedido
        irA(
            if (pedido != null && pedido != escena) {
                pedido
            } else {
                when (escena) {
                    Escena.ORBE -> Escena.PRIMERA_PERSONA
                    Escena.PRIMERA_PERSONA -> Escena.OLA
                    Escena.OLA -> Escena.MONIGOTE
                    Escena.MONIGOTE -> Escena.ORBE
                }
            },
        )
    }

    fun pedirCambio(destino: Escena? = null) {
        if (transitando) return
        pendiente = true
        destinoPedido = destino
    }

    fun volverDeLado() {
        pendiente = false
        destinoPedido = null
        if (transitando) {
            volverAlTerminar = true
        } else if (escena != Escena.ORBE) {
            irA(Escena.ORBE)
        }
    }

    private fun irA(destino: Escena) {
        pendiente = false
        destinoPedido = null
        desde = escena
        escena = destino
        transitando = true
        avance = 0f
        segundosEnElModo = 0f
        sostenido = 0f
    }

    fun animar(segundos: Float) {
        if (segundos <= 0f || !transitando) return
        avance = min(1f, avance + segundos / SEGUNDOS_DE_CAMBIO)
        val e = avance * avance * (3f - 2f * avance)
        mezcla = fp(desde) + (fp(escena) - fp(desde)) * e
        mezclaOla = ola(desde) + (ola(escena) - ola(desde)) * e
        mezclaMonigote = mon(desde) + (mon(escena) - mon(desde)) * e
        if (avance >= 1f) {
            transitando = false
            avance = 0f
            mezcla = fp(escena)
            mezclaOla = ola(escena)
            mezclaMonigote = mon(escena)
            if (volverAlTerminar) {
                volverAlTerminar = false
                if (escena != Escena.ORBE) irA(Escena.ORBE)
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
        val cambiaAhora = porEnergia && segundosEnElModo >= MINIMO_EN_EL_MODO && sostenido >= SEGUNDOS_SOSTENIDOS
        if (cambiaAhora) pendiente = true
    }

    private fun fp(e: Escena) = if (e == Escena.PRIMERA_PERSONA) 1f else 0f

    private fun ola(e: Escena) = if (e == Escena.OLA) 1f else 0f

    private fun mon(e: Escena) = if (e == Escena.MONIGOTE) 1f else 0f

    companion object {
        const val SEGUNDOS_DE_CAMBIO = 1.5f
        const val MINIMO_EN_EL_MODO = 20f
        private const val SEGUNDOS_CORTO = 1f
        private const val SEGUNDOS_LARGO = 10f
        private const val DIFERENCIA_FUERTE = 0.3f
        private const val SEGUNDOS_SOSTENIDOS = 0.4f
    }
}
