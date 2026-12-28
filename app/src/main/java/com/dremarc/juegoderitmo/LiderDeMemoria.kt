package com.dremarc.juegoderitmo

import kotlin.math.max

class LiderDeMemoria(
    private val segmentoMs: Int = SEGMENTO_MS,
    private val permanenciaMinima: Int = PERMANENCIA_MINIMA,
) {
    private val teclas = IntArray(MAXIMO_DE_SEGMENTOS)
    private val cansancio = FloatArray(3)
    private val cuentas = IntArray(3)
    private val puntajes = FloatArray(3)
    private val tiempos = IntArray(CAPACIDAD_DEL_BUFFER)
    private val claves = ByteArray(CAPACIDAD_DEL_BUFFER)
    private var calculados = 0
    private var racha = 0

    fun reiniciar() {
        calculados = 0
        racha = 0
        cansancio.fill(0f)
    }

    fun segmentoDe(cancionMs: Long, desfaseMs: Int): Int = max(0L, Math.floorDiv(cancionMs - desfaseMs, segmentoMs.toLong())).toInt()

    fun teclaEn(fuente: FuenteDeNotasGuardadas, cancionMs: Long): Int {
        val s = segmentoDe(cancionMs, fuente.desfaseMs)
        if (s >= MAXIMO_DE_SEGMENTOS) return -1
        while (calculados <= s) {
            teclas[calculados] = decidir(fuente, calculados)
            calculados++
        }
        return teclas[s]
    }

    private fun decidir(fuente: FuenteDeNotasGuardadas, s: Int): Int {
        contar(fuente, s)
        val previa = if (s > 0) teclas[s - 1] else -1
        var mejor = -1
        var total = 0
        for (k in 0 until 3) {
            total += cuentas[k]
            val factor = max(FACTOR_MINIMO, 1f - FATIGA_POR_SEGMENTO * cansancio[k])
            puntajes[k] = cuentas[k] * factor
            if (cuentas[k] > 0 && (mejor < 0 || puntajes[k] > puntajes[mejor] || (puntajes[k] == puntajes[mejor] && k == previa))) mejor = k
        }
        val elegido = when {
            total == 0 || mejor < 0 -> previa
            previa < 0 || cuentas[previa] == 0 -> mejor
            mejor == previa -> previa
            racha < permanenciaMinima -> previa
            puntajes[mejor] <= puntajes[previa] * RELACION_PARA_CAMBIAR -> previa
            else -> mejor
        }
        racha = if (elegido == previa && elegido >= 0) racha + 1 else 1
        for (k in 0 until 3) cansancio[k] = cansancio[k] * DECAIMIENTO + (if (k == elegido) 1f else 0f)
        return elegido
    }

    private fun contar(fuente: FuenteDeNotasGuardadas, s: Int) {
        cuentas.fill(0)
        var desde = s.toLong() * segmentoMs + fuente.desfaseMs
        val fin = desde + segmentoMs
        while (desde < fin) {
            val n = fuente.entre(desde, fin - desde, tiempos, claves)
            for (j in 0 until n) {
                val k = claves[j].toInt()
                if (k in 0 until 3) cuentas[k]++
            }
            if (n < tiempos.size) break
            desde = tiempos[n - 1] + 1L
        }
    }

    companion object {
        const val SEGMENTO_MS = 3000
        const val PERMANENCIA_MINIMA = 2
        const val MAXIMO_DE_SEGMENTOS = 1024
        private const val CAPACIDAD_DEL_BUFFER = 128
        private const val FATIGA_POR_SEGMENTO = 0.18f
        private const val FACTOR_MINIMO = 0.3f
        private const val DECAIMIENTO = 0.85f
        private const val RELACION_PARA_CAMBIAR = 1.1f
    }
}
