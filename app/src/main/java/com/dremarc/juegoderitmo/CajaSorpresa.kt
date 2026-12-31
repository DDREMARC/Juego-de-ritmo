package com.dremarc.juegoderitmo

import kotlin.math.max
import kotlin.math.min

class CajaSorpresa(semilla: Int = 0x2B7E1593) {
    private var estado = if (semilla == 0) 1 else semilla

    var segundosInvertida = 0f
        private set

    val invertida: Boolean
        get() = segundosInvertida > 0f

    fun reiniciar() {
        segundosInvertida = 0f
    }

    fun avanzar(segundos: Float) {
        if (segundosInvertida > 0f) segundosInvertida = max(0f, segundosInvertida - segundos)
    }

    fun invertir() {
        segundosInvertida = SEGUNDOS_INVERTIDA
    }

    fun controles(sostenido: Boolean): Boolean = sostenido != invertida

    fun peso(resultado: Int, vidaLlena: Boolean, grandeActivo: Boolean): Int = when (resultado) {
        VIDA -> if (vidaLlena) 0 else PESOS[VIDA]
        GRANDE -> if (grandeActivo) 0 else PESOS[GRANDE]
        INVERTIR -> if (invertida) 0 else PESOS[INVERTIR]
        in 0 until TOTAL -> PESOS[resultado]
        else -> 0
    }

    fun pesoTotal(vidaLlena: Boolean, grandeActivo: Boolean): Int {
        var t = 0
        for (r in 0 until TOTAL) t += peso(r, vidaLlena, grandeActivo)
        return t
    }

    fun sortear(vidaLlena: Boolean, grandeActivo: Boolean): Int = elegir(azar(), vidaLlena, grandeActivo)

    fun elegir(u: Float, vidaLlena: Boolean, grandeActivo: Boolean): Int {
        val total = pesoTotal(vidaLlena, grandeActivo)
        if (total <= 0) return CAMBIO_DE_MODO
        val meta = (u.coerceIn(0f, 0.999999f) * total).toInt()
        var acumulado = 0
        for (r in 0 until TOTAL) {
            acumulado += peso(r, vidaLlena, grandeActivo)
            if (meta < acumulado) return r
        }
        return CAMBIO_DE_MODO
    }

    private fun azar(): Float {
        estado = estado xor (estado shl 13)
        estado = estado xor (estado ushr 17)
        estado = estado xor (estado shl 5)
        return (estado ushr 8) / 16777216f
    }

    companion object {
        const val CAMBIO_DE_MODO = 0
        const val NOTAS_LANZADAS = 1
        const val NOTAS_EXPANSIVAS = 2
        const val GRANDE = 3
        const val VIDA = 4
        const val INVERTIR = 5
        const val TOTAL = 6
        val PESOS = intArrayOf(30, 20, 12, 14, 10, 14)
        const val SEGUNDOS_GRANDE = 10f
        const val SEGUNDOS_INVERTIDA = 6f
        const val VIDAS_QUE_DA = 1
        const val SEGUNDOS_DEL_TEXTO = 2.4f

        fun vidaTras(vertices: Int, maximo: Int): Int = min(vertices + VIDAS_QUE_DA, maximo)

        fun texto(resultado: Int): String = when (resultado) {
            CAMBIO_DE_MODO -> "¡Cambio de modo!"
            NOTAS_LANZADAS -> "¡Notas al ataque!"
            NOTAS_EXPANSIVAS -> "¡Notas que limpian todo!"
            GRANDE -> "¡Ahora eres grande!"
            VIDA -> "¡Una vida más!"
            INVERTIR -> "¡Controles al revés!"
            else -> ""
        }
    }
}
