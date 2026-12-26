package com.dremarc.juegoderitmo

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

class ZoomAlRitmo {
    private val puntaje = FloatArray(3)
    private val tasa = FloatArray(3)
    private val suave = FloatArray(3)
    private var lider = 0
    private var rival = -1
    private var segundosDeRival = 0f
    private var ataque = 0f
    private var envolvente = 0f
    private var salida = 0f

    val banda: Int get() = lider

    fun reiniciar() {
        puntaje.fill(0f)
        tasa.fill(0f)
        suave.fill(0f)
        lider = 0
        rival = -1
        segundosDeRival = 0f
        ataque = 0f
        envolvente = 0f
        salida = 0f
    }

    fun avanzar(segundos: Float, golpesPorBanda: BooleanArray, nivelesPorBanda: FloatArray): Float {
        if (segundos <= 0f) return 1f + MAXIMO * salida
        val olvido = exp(-segundos / SEGUNDOS_DE_VENTANA)
        val alisado = 1f - exp(-segundos / SEGUNDOS_DE_NIVEL)
        for (b in 0 until 3) {
            val nivel = nivelesPorBanda[b].coerceIn(0f, 1f)
            puntaje[b] = puntaje[b] * olvido + (if (golpesPorBanda[b]) nivel else 0f) + nivel * segundos * PESO_DEL_NIVEL
            tasa[b] = tasa[b] * olvido + (if (golpesPorBanda[b]) 1f else 0f)
            suave[b] += (nivel - suave[b]) * alisado
        }
        var mejor = 0
        for (b in 1 until 3) if (puntaje[b] > puntaje[mejor]) mejor = b
        if (mejor != lider && puntaje[mejor] > puntaje[lider] * VENTAJA) {
            if (rival != mejor) {
                rival = mejor
                segundosDeRival = 0f
            }
            segundosDeRival += segundos
            if (segundosDeRival >= SEGUNDOS_PARA_CAMBIAR) {
                lider = mejor
                rival = -1
                segundosDeRival = 0f
            }
        } else {
            rival = -1
            segundosDeRival = 0f
        }
        if (golpesPorBanda[lider]) ataque = SEGUNDOS_DE_ATAQUE
        if (ataque > 0f) {
            envolvente = min(1f, envolvente + segundos / SEGUNDOS_DE_ATAQUE)
            ataque -= segundos
        } else {
            envolvente = max(0f, envolvente - segundos / SEGUNDOS_DE_SALIDA)
        }
        val golpesPorSegundo = tasa[lider] / SEGUNDOS_DE_VENTANA
        val percusivo = (golpesPorSegundo / GOLPES_PARA_PERCUSIVO).coerceIn(0f, 1f)
        val nivel = suave[lider]
        val objetivo = percusivo * envolvente * (0.5f + 0.5f * nivel) + (1f - percusivo) * SUAVE * nivel
        salida += (objetivo.coerceIn(0f, 1f) - salida) * (1f - exp(-segundos / SEGUNDOS_DE_SALIDA_SUAVE))
        return 1f + MAXIMO * salida.coerceIn(0f, 1f)
    }

    companion object {
        const val MAXIMO = 0.03f
        const val SEGUNDOS_DE_VENTANA = 4f
        const val SEGUNDOS_DE_NIVEL = 0.4f
        const val SEGUNDOS_DE_ATAQUE = 0.04f
        const val SEGUNDOS_DE_SALIDA = 0.25f
        const val SEGUNDOS_DE_SALIDA_SUAVE = 0.08f
        const val SEGUNDOS_PARA_CAMBIAR = 1.5f
        const val VENTAJA = 1.25f
        const val PESO_DEL_NIVEL = 0.3f
        const val GOLPES_PARA_PERCUSIVO = 1.5f
        const val SUAVE = 0.6f
    }
}
