package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

class BarrasDeEcualizador(val cantidad: Int = 15) {
    private val alturas = FloatArray(cantidad)
    private val envolvente = FloatArray(cantidad) { i ->
        val u = if (cantidad > 1) i.toFloat() / (cantidad - 1) else 0.5f
        MINIMO_DE_ENVOLVENTE + (1f - MINIMO_DE_ENVOLVENTE) * (0.5f + 0.5f * cos((u - 0.5f) * 2f * PI.toFloat()))
    }

    fun altura(i: Int): Float = alturas[i]

    fun envolvente(i: Int): Float = envolvente[i]

    fun esPunto(i: Int): Boolean = alturas[i] < UMBRAL_DE_PUNTO

    fun reiniciar() {
        alturas.fill(0f)
    }

    fun avanzar(segundos: Float, niveles: FloatArray, espectro: FloatArray?, cantidadDeEspectro: Int) {
        if (segundos <= 0f) return
        val subida = 1f - exp(-segundos / SEGUNDOS_DE_SUBIDA)
        val bajada = 1f - exp(-segundos / SEGUNDOS_DE_BAJADA)
        for (i in 0 until cantidad) {
            val u = if (cantidad > 1) i.toFloat() / (cantidad - 1) else 0.5f
            var lectura = deLasBandas(u, niveles)
            if (espectro != null && cantidadDeEspectro > 1) {
                lectura = 0.5f * lectura + 0.5f * delEspectro(u, espectro, cantidadDeEspectro)
            }
            val limpia = max(0f, lectura - PISO_DE_RUIDO) / (1f - PISO_DE_RUIDO)
            val meta = min(1f, limpia) * envolvente[i]
            alturas[i] += (meta - alturas[i]) * (if (meta > alturas[i]) subida else bajada)
        }
    }

    private fun deLasBandas(u: Float, niveles: FloatArray): Float {
        val p = u * 2f
        val a = min(1, p.toInt())
        val f = p - a
        return niveles[a].coerceIn(0f, 1f) * (1f - f) + niveles[a + 1].coerceIn(0f, 1f) * f
    }

    private fun delEspectro(u: Float, espectro: FloatArray, n: Int): Float {
        val p = u * (n - 1)
        val a = min(n - 2, p.toInt())
        val f = p - a
        return espectro[a].coerceIn(0f, 1f) * (1f - f) + espectro[a + 1].coerceIn(0f, 1f) * f
    }

    companion object {
        const val SEGUNDOS_DE_SUBIDA = 0.025f
        const val SEGUNDOS_DE_BAJADA = 0.35f
        const val MINIMO_DE_ENVOLVENTE = 0.25f
        const val PISO_DE_RUIDO = 0.08f
        const val UMBRAL_DE_PUNTO = 0.04f

        fun mitadDeBarra(altura: Float, mitadMaxima: Float): Float =
            if (altura < UMBRAL_DE_PUNTO) 0f else mitadMaxima * min(1f, altura)
    }
}
