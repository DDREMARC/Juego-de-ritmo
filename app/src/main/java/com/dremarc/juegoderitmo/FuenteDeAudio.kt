package com.dremarc.juegoderitmo

interface FuenteDeAudio {
    fun abrir(): Boolean

    fun leer(): IntArray?

    val tasaDeMuestreoHz: Int

    val capturas: Long
        get() = 0L

    fun edadDelAudioMs(): Float = 0f

    fun cerrar()
}
