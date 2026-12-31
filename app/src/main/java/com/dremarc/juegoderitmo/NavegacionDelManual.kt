package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.max

class NavegacionDelManual(val total: Int) {
    var pagina = 0
        private set

    val hayAnterior: Boolean
        get() = pagina > 0

    val haySiguiente: Boolean
        get() = pagina < total - 1

    fun ir(destino: Int): Boolean {
        if (total <= 0) return false
        val nuevo = destino.coerceIn(0, total - 1)
        if (nuevo == pagina) return false
        pagina = nuevo
        return true
    }

    fun siguiente(): Boolean = ir(pagina + 1)

    fun anterior(): Boolean = ir(pagina - 1)

    fun reiniciar() {
        pagina = 0
    }

    fun deslizar(dx: Float, dy: Float, ancho: Float, densidad: Float): Boolean {
        val g = deslizamiento(dx, dy, ancho, densidad)
        return if (g > 0) siguiente() else if (g < 0) anterior() else false
    }

    companion object {
        const val FRACCION_DEL_ANCHO = 0.1f
        const val MINIMO_DP = 40f
        const val DOMINIO_HORIZONTAL = 1.5f

        fun umbral(ancho: Float, densidad: Float): Float = max(FRACCION_DEL_ANCHO * ancho, MINIMO_DP * densidad)

        fun deslizamiento(dx: Float, dy: Float, ancho: Float, densidad: Float): Int {
            if (abs(dx) < umbral(ancho, densidad)) return 0
            if (abs(dx) < DOMINIO_HORIZONTAL * abs(dy)) return 0
            return if (dx < 0f) 1 else -1
        }
    }
}
