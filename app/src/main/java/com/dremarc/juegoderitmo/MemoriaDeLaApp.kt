package com.dremarc.juegoderitmo

import java.io.File

object MemoriaDeLaApp {
    const val NOMBRE_DEL_ARCHIVO = "memoria_de_canciones.bin"
    const val ARCHIVO_DE_REPARTO = "reparto_nuevo.bin"

    private var unica: MemoriaDeCanciones? = null

    @Synchronized
    fun obtener(carpeta: File, ahoraMs: () -> Long, caducidadDias: () -> Int): MemoriaDeCanciones {
        val actual = unica
        if (actual != null) return actual
        val nueva = MemoriaDeCanciones(AlmacenEnArchivo(File(carpeta, NOMBRE_DEL_ARCHIVO)), ahoraMs, caducidadDias, AlmacenEnArchivo(File(carpeta, ARCHIVO_DE_REPARTO)))
        unica = nueva
        return nueva
    }

    @Synchronized
    fun olvidarParaPruebas() {
        unica = null
    }
}
