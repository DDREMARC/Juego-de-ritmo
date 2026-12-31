package com.dremarc.juegoderitmo

import kotlin.math.max

class TeclasDeMemoria(
    private val segmentoMs: Int = SEGMENTO_MS,
    private val maximoDeTeclas: Int = MAX_TECLAS_A_LA_VEZ,
    private val maximoDeSimultaneas: Int = MAX_NOTAS_SIMULTANEAS,
) {
    var topeDeNotasPorSegundo = MAX_NOTAS_POR_SEGUNDO
        set(valor) {
            if (valor == field) return
            field = valor
            reiniciar()
        }

    private val mascaras = IntArray(MAXIMO_DE_SEGMENTOS)
    private val ordenes = IntArray(MAXIMO_DE_SEGMENTOS)
    private val cansancio = FloatArray(3)
    private val cuentas = IntArray(3)
    private val confirmadas = IntArray(3)
    private val puntajes = FloatArray(3)
    private val orden = IntArray(3)
    private val tiempos = IntArray(CAPACIDAD_DEL_BUFFER)
    private val claves = ByteArray(CAPACIDAD_DEL_BUFFER)
    private var calculados = 0
    private var rachaDeTodas = 0

    fun reiniciar() {
        calculados = 0
        rachaDeTodas = 0
        cansancio.fill(0f)
    }

    fun segmentoDe(cancionMs: Long, desfaseMs: Int): Int = max(0L, Math.floorDiv(cancionMs - desfaseMs, segmentoMs.toLong())).toInt()

    fun mascaraEn(fuente: FuenteDeNotasGuardadas, cancionMs: Long): Int {
        val s = segmentoDe(cancionMs, fuente.desfaseMs)
        if (s >= MAXIMO_DE_SEGMENTOS) return 0
        calcularHasta(fuente, s)
        return mascaras[s]
    }

    fun principalEn(fuente: FuenteDeNotasGuardadas, cancionMs: Long): Int {
        val s = segmentoDe(cancionMs, fuente.desfaseMs)
        if (s >= MAXIMO_DE_SEGMENTOS) return -1
        calcularHasta(fuente, s)
        return if (mascaras[s] == 0) -1 else ordenes[s] and 3
    }

    fun admite(fuente: FuenteDeNotasGuardadas, notaMs: Long, tecla: Int): Boolean {
        if (tecla !in 0 until 3) return false
        val s = segmentoDe(notaMs, fuente.desfaseMs)
        if (s >= MAXIMO_DE_SEGMENTOS) return false
        calcularHasta(fuente, s)
        val mascara = mascaras[s]
        if ((mascara shr tecla) and 1 == 0) return false
        if (Integer.bitCount(mascara) <= maximoDeSimultaneas) return true
        val puesto = puestoDe(ordenes[s], mascara, tecla)
        if (puesto < maximoDeSimultaneas) return true
        var antes = 0
        val n = fuente.entre(notaMs - MS_DE_SIMULTANEIDAD, 2L * MS_DE_SIMULTANEIDAD + 1L, tiempos, claves)
        for (j in 0 until n) {
            val k = claves[j].toInt()
            if (k == tecla || k !in 0 until 3 || (mascara shr k) and 1 == 0) continue
            if (puestoDe(ordenes[s], mascara, k) < puesto) antes = antes or (1 shl k)
        }
        return Integer.bitCount(antes) < maximoDeSimultaneas
    }

    private fun puestoDe(ordenPacked: Int, mascara: Int, tecla: Int): Int {
        var puesto = 0
        for (r in 0 until 3) {
            val k = (ordenPacked shr (2 * r)) and 3
            if ((mascara shr k) and 1 == 0) continue
            if (k == tecla) return puesto
            puesto++
        }
        return puesto
    }

    private fun calcularHasta(fuente: FuenteDeNotasGuardadas, s: Int) {
        while (calculados <= s) {
            decidir(fuente, calculados)
            calculados++
        }
    }

    private fun decidir(fuente: FuenteDeNotasGuardadas, s: Int) {
        contar(fuente, s)
        val previa = if (s > 0) mascaras[s - 1] else 0
        var total = 0
        var candidatas = 0
        val hayConfirmadas = confirmadas[0] + confirmadas[1] + confirmadas[2] > 0
        for (k in 0 until 3) {
            total += cuentas[k]
            val factor = max(FACTOR_MINIMO, 1f - FATIGA_POR_SEGMENTO * cansancio[k])
            val inercia = if ((previa shr k) and 1 == 1) INERCIA_DE_LA_PREVIA else 1f
            puntajes[k] = cuentas[k] * factor * inercia
            if (if (hayConfirmadas) confirmadas[k] > 0 else cuentas[k] > 0) orden[candidatas++] = k
        }
        for (i in 1 until candidatas) {
            val k = orden[i]
            var j = i - 1
            while (j >= 0 && puntajes[orden[j]] < puntajes[k]) {
                orden[j + 1] = orden[j]
                j--
            }
            orden[j + 1] = k
        }
        val densidad = total * 1000f / segmentoMs
        val quiero = when {
            densidad >= DENSIDAD_PARA_TRES -> 3
            densidad >= DENSIDAD_PARA_DOS -> 2
            else -> 1
        }.coerceAtMost(maximoDeTeclas.coerceIn(1, 3))
        var elegidas = if (candidatas == 0) 0 else 1
        val maxTeclas = maximoDeTeclas.coerceIn(1, 3)
        for (i in 1 until candidatas) {
            if (elegidas >= maxTeclas) break
            val k = orden[i]
            val propia = confirmadas[k] * 1000f / segmentoMs >= NOTAS_POR_SEGUNDO_PROPIAS
            val admitida = if (propia) {
                puntajes[k] >= FRACCION_MINIMA_DE_UNA_PROPIA * puntajes[orden[0]]
            } else {
                elegidas < quiero && cuentas[k] >= MIN_NOTAS_PARA_SUMARSE && puntajes[k] >= FRACCION_MINIMA_DEL_MEJOR * puntajes[orden[0]]
            }
            if (!admitida) continue
            orden[i] = orden[elegidas]
            orden[elegidas] = k
            elegidas++
        }
        if (elegidas >= 3) {
            var todasPropias = true
            for (i in 0 until 3) if (confirmadas[orden[i]] * 1000f / segmentoMs < NOTAS_POR_SEGUNDO_PROPIAS) todasPropias = false
            val limite = if (todasPropias) RACHA_MAXIMA_CON_TODAS_PROPIAS else RACHA_MAXIMA_CON_TODAS
            if (rachaDeTodas >= limite) elegidas = 2
        }
        while (elegidas > 1) {
            var suma = 0
            for (i in 0 until elegidas) suma += cuentas[orden[i]]
            if (suma * 1000f / segmentoMs <= topeDeNotasPorSegundo) break
            elegidas--
        }
        rachaDeTodas = if (elegidas >= 3) rachaDeTodas + 1 else 0
        var mascara = 0
        var empaquetado = 0
        for (i in 0 until elegidas) mascara = mascara or (1 shl orden[i])
        for (i in 0 until candidatas) empaquetado = empaquetado or (orden[i] shl (2 * i))
        mascaras[s] = mascara
        ordenes[s] = empaquetado
        for (k in 0 until 3) cansancio[k] = cansancio[k] * DECAIMIENTO + (if ((mascara shr k) and 1 == 1) 1f else 0f)
    }

    private fun contar(fuente: FuenteDeNotasGuardadas, s: Int) {
        cuentas.fill(0)
        confirmadas.fill(0)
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
        desde = s.toLong() * segmentoMs + fuente.desfaseMs
        while (desde < fin) {
            val n = fuente.entreConfirmadas(desde, fin - desde, tiempos, claves)
            for (j in 0 until n) {
                val k = claves[j].toInt()
                if (k in 0 until 3) confirmadas[k]++
            }
            if (n < tiempos.size) break
            desde = tiempos[n - 1] + 1L
        }
    }

    companion object {
        const val MAX_TECLAS_A_LA_VEZ = 3
        const val MAX_NOTAS_SIMULTANEAS = 3
        const val SEGMENTO_MS = 3000
        const val MAXIMO_DE_SEGMENTOS = 1024
        const val DENSIDAD_PARA_DOS = 2.5f
        const val DENSIDAD_PARA_TRES = 5f
        const val MAX_NOTAS_POR_SEGUNDO = 16f
        const val MIN_NOTAS_PARA_SUMARSE = 2
        const val RACHA_MAXIMA_CON_TODAS = 2
        const val RACHA_MAXIMA_CON_TODAS_PROPIAS = 4
        private const val MS_DE_SIMULTANEIDAD = 60L
        private const val CAPACIDAD_DEL_BUFFER = 128
        private const val FATIGA_POR_SEGMENTO = 0.18f
        private const val FACTOR_MINIMO = 0.3f
        private const val DECAIMIENTO = 0.85f
        private const val INERCIA_DE_LA_PREVIA = 1.15f
        private const val FRACCION_MINIMA_DEL_MEJOR = 0.25f
        private const val FRACCION_MINIMA_DE_UNA_PROPIA = 0.1f
        private const val NOTAS_POR_SEGUNDO_PROPIAS = 1f
    }
}
