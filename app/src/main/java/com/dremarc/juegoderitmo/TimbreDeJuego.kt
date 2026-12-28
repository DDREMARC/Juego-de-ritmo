package com.dremarc.juegoderitmo

object TimbreDeJuego {
    const val SILENCIO = 0
    const val VIBRAR = 1
    const val NORMAL = 2
    const val SIN_MODO = -1

    enum class Accion { NADA, PONER, RESTAURAR, SOLTAR }

    fun decidir(interruptor: Boolean, alFrente: Boolean, previo: Int, puesto: Int, actual: Int): Accion {
        val quiereSilencio = interruptor && alFrente
        val pendiente = previo != SIN_MODO && puesto != SIN_MODO
        if (pendiente) {
            val intacto = actual == puesto
            return when {
                quiereSilencio -> if (intacto) Accion.NADA else Accion.SOLTAR
                intacto -> Accion.RESTAURAR
                else -> Accion.SOLTAR
            }
        }
        return if (quiereSilencio && actual == NORMAL) Accion.PONER else Accion.NADA
    }
}

object TextosDeSilencio {
    const val APAGADO = "Notificaciones sin sonido jugando:\nApagado"
    const val ENCENDIDO = "Notificaciones sin sonido jugando:\nEncendido"
    const val NOTA = "Las notificaciones vibran y se ven, sin sonido. Las llamadas probablemente solo vibran. Las alarmas siguen sonando."
    const val AVISO = "Mientras juegas, las notificaciones solo vibrarán (y las llamadas, si tu teléfono lo hace igual). Al salir se restaura el sonido como estaba."
    const val NO_SE_PUDO = "No se pudo silenciar las notificaciones: el teléfono no lo permite ahora (¿No molestar?)"
    const val CLAVE = "silencio_jugando"
    const val CLAVE_PREVIO = "modo_previo"
    const val CLAVE_PUESTO = "modo_puesto"

    fun boton(encendido: Boolean): String = if (encendido) ENCENDIDO else APAGADO
}
