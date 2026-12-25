package com.dremarc.juegoderitmo

/**
 * Cualquier «oído» del juego. Hoy hay uno (OidoSimple).
 * Si no sirve en tu teléfono, se hace otro con estas mismas funciones y el resto no cambia.
 */
interface FuenteDeAudio {
    /** Empieza a escuchar. Devuelve false si el teléfono no lo permite. */
    fun abrir(): Boolean

    /** El último pedacito de sonido, con valores de -128 a 127 (0 es silencio). Null si no hay. */
    fun leer(): IntArray?

    /** Deja de escuchar. */
    fun cerrar()
}
