package com.dremarc.juegoderitmo

class ControlDeCaptura(private val limiteDeSilencioMs: Long = LIMITE_DE_SILENCIO_MS) {
    enum class Orden { NADA, ABRIR, CERRAR, DETENER }

    var abierto = false
        private set
    private var silencioDesdeMs = -1L

    fun decidir(ahoraMs: Long, haySonando: Boolean, juegoActivo: Boolean): Orden {
        if (haySonando) {
            silencioDesdeMs = -1L
        } else if (silencioDesdeMs < 0L) {
            silencioDesdeMs = ahoraMs
        }
        if (silencioDesdeMs >= 0L && ahoraMs - silencioDesdeMs >= limiteDeSilencioMs) {
            abierto = false
            return Orden.DETENER
        }
        val quiere = haySonando && !juegoActivo
        if (quiere && !abierto) {
            abierto = true
            return Orden.ABRIR
        }
        if (!quiere && abierto) {
            abierto = false
            return Orden.CERRAR
        }
        return Orden.NADA
    }

    fun alFallarLaApertura() {
        abierto = false
    }

    companion object {
        const val LIMITE_DE_SILENCIO_MS = 20L * 60L * 1000L
        const val MS_ENTRE_REVISIONES = 1500L
    }
}

object TextosDeCaptura {
    const val PRIVACIDAD = "Solo el audio del teléfono, nunca el micrófono; no se guarda audio"
    const val SIN_ACCESO = "El modo capturador necesita «Ver la canción» para reconocer las canciones"
    const val SIN_NOTIFICACIONES = "Sin permiso de notificaciones no se puede aprender en segundo plano"
    const val SIN_OIDO = "No se pudo escuchar el audio del teléfono"
    const val POR_SILENCIO = "Modo capturador apagado: 20 minutos sin música"
    const val EN_NOTIFICACION = "Aprendiendo canciones"
    const val DETENER = "Detener"
    const val APAGADO = "Modo capturador:\nApagado"
    const val ENCENDIDO = "Modo capturador:\nEncendido"

    fun boton(encendido: Boolean): String = if (encendido) ENCENDIDO else APAGADO

    fun aviso(encendido: Boolean, hayAcceso: Boolean, avisoPuntual: String): String = when {
        avisoPuntual.isNotEmpty() -> avisoPuntual
        encendido && !hayAcceso -> SIN_ACCESO
        encendido -> PRIVACIDAD
        else -> ""
    }
}

object JuegoALaVista {
    @Volatile var activo = false

    fun calcular(oidoDisponible: Boolean, enPrimerPlano: Boolean): Boolean = oidoDisponible && enPrimerPlano
}
