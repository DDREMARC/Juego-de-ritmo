package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.expm1
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

class PatronDeNotas {
    val notasPrevistas = IntArray(CAPACIDAD_DE_SALIDA)
    val tiemposPrevistos = DoubleArray(CAPACIDAD_DE_SALIDA)
    var cantidadPrevista = 0
        private set
    var hayPatron = false
        private set

    private val nivelAnterior = FloatArray(CARRILES)
    private val nivelLento = FloatArray(CARRILES) { 1e-3f }
    private val flujoMedio = FloatArray(CARRILES)
    private val flujoCuadrado = FloatArray(CARRILES)
    private val ultimoOnset = DoubleArray(CARRILES) { Double.NEGATIVE_INFINITY }
    private val ultimaNota = DoubleArray(CARRILES) { Double.NEGATIVE_INFINITY }
    private val tiempos = Array(CARRILES) { DoubleArray(CAPACIDAD_DE_HISTORIA) }
    private val cuentas = IntArray(CARRILES)
    private var generadoHasta = Double.NEGATIVE_INFINITY
    private var primeraLectura = true
    private var inicioMs = Double.NaN

    fun reiniciar() {
        nivelAnterior.fill(0f)
        nivelLento.fill(1e-3f)
        flujoMedio.fill(0f)
        flujoCuadrado.fill(0f)
        ultimoOnset.fill(Double.NEGATIVE_INFINITY)
        ultimaNota.fill(Double.NEGATIVE_INFINITY)
        cuentas.fill(0)
        generadoHasta = Double.NEGATIVE_INFINITY
        cantidadPrevista = 0
        hayPatron = false
        primeraLectura = true
        inicioMs = Double.NaN
    }

    fun avanzar(segundos: Float, tMs: Double, espectro: FloatArray) {
        if (segundos <= 0f || espectro.size < CARRILES * 2) return
        if (inicioMs.isNaN()) inicioMs = tMs
        val mezcla = 1f - exp(-segundos / SEGUNDOS_DEL_FLUJO)
        val mezclaLenta = 1f - exp(-segundos / SEGUNDOS_DEL_NIVEL)
        for (c in 0 until CARRILES) {
            val nivel = linealDe(espectro[2 * c]) + linealDe(espectro[2 * c + 1])
            val flujo = nivel - nivelAnterior[c]
            nivelAnterior[c] = nivel
            if (primeraLectura) continue
            val positivo = max(0f, flujo)
            val umbral = flujoMedio[c] + 1.0f * sqrt(max(0f, flujoCuadrado[c] - flujoMedio[c] * flujoMedio[c]))
            val suficiente = positivo > FLUJO_RELATIVO_MINIMO * nivelLento[c] && positivo > 1e-4f
            if (positivo > umbral && suficiente && tMs - ultimoOnset[c] >= MS_ENTRE_ONSETS) {
                ultimoOnset[c] = tMs
                guardar(c, tMs)
            }
            flujoMedio[c] += (positivo - flujoMedio[c]) * mezcla
            flujoCuadrado[c] += (positivo * positivo - flujoCuadrado[c]) * mezcla
            nivelLento[c] = max(1e-3f, nivelLento[c] + (nivel - nivelLento[c]) * mezclaLenta)
        }
        primeraLectura = false
    }

    fun hubo(carril: Int, tMs: Double, tolerancia: Double): Boolean {
        val lista = tiempos[carril]
        for (i in 0 until cuentas[carril]) if (abs(lista[i] - tMs) <= tolerancia) return true
        return false
    }

    fun generar(predictor: PredictorDeRitmo, ahoraMs: Double, anticipoMs: Double, intensidad: Float) {
        cantidadPrevista = 0
        val hasta = ahoraMs + anticipoMs
        if (predictor.periodoMs <= 0.0 || predictor.confianza < UMBRAL_DE_CONFIANZA) {
            generadoHasta = hasta
            hayPatron = false
            return
        }
        podar(ahoraMs, predictor.periodoMs)
        val periodo = predictor.periodoMs
        val ranura = periodo / RANURAS_POR_TIEMPO
        val compas = periodo * TIEMPOS_POR_COMPAS
        val compasesDeAtraso = max(1, ceil((anticipoMs + MARGEN_DEL_ATRASO_MS) / compas).toInt())
        val tolerancia = max(ranura * 0.4, MS_DE_TOLERANCIA_MINIMA)
        val desde = max(generadoHasta, ahoraMs + ANTICIPO_MINIMO_MS)
        var t = predictor.faseMs + ceil((desde - predictor.faseMs) / ranura) * ranura
        if (t <= generadoHasta) t += ranura
        val historiaLarga = ahoraMs - inicioMs >= (compasesDeAtraso + 3) * compas
        var previstas = 0
        while (t <= hasta && cantidadPrevista < CAPACIDAD_DE_SALIDA) {
            var enEstaRanura = 0
            for (c in 0 until CARRILES) {
                if (enEstaRanura >= MAXIMO_POR_RANURA) break
                val a = hubo(c, t - compasesDeAtraso * compas, tolerancia)
                val b = hubo(c, t - (compasesDeAtraso + 1) * compas, tolerancia)
                val c2 = hubo(c, t - (compasesDeAtraso + 2) * compas, tolerancia)
                val confirmada = if (historiaLarga) a && b && c2 else a && b
                if (confirmada && t - ultimaNota[c] >= MS_ENTRE_NOTAS_DEL_CARRIL) {
                    agregarPrevista(c, t)
                    enEstaRanura++
                    previstas++
                }
            }
            t += ranura
        }
        hayPatron = previstas > 0 || patronReciente(ahoraMs, compas)
        if (!hayPatron) generarEnLosTiempos(predictor, desde, hasta, intensidad)
        generadoHasta = hasta
    }

    private fun generarEnLosTiempos(predictor: PredictorDeRitmo, desde: Double, hasta: Double, intensidad: Float) {
        val periodo = predictor.periodoMs
        val cada = if (intensidad > 0.6f) 1 else 2
        var n = ceil((desde - predictor.faseMs) / periodo).toLong()
        var t = predictor.faseMs + n * periodo
        while (t <= hasta && cantidadPrevista < CAPACIDAD_DE_SALIDA) {
            if (n % cada == 0L) {
                val carril = carrilDominante()
                if (t - ultimaNota[carril] >= MS_ENTRE_NOTAS_DEL_CARRIL) agregarPrevista(carril, t)
            }
            n++
            t = predictor.faseMs + n * periodo
        }
    }

    private fun carrilDominante(): Int {
        var mejor = 0
        for (c in 1 until CARRILES) if (nivelLento[c] > nivelLento[mejor]) mejor = c
        return mejor
    }

    private fun patronReciente(ahoraMs: Double, compas: Double): Boolean {
        var recientes = 0
        for (c in 0 until CARRILES) {
            val lista = tiempos[c]
            for (i in 0 until cuentas[c]) if (ahoraMs - lista[i] <= 2 * compas) recientes++
        }
        return recientes >= 6 && cantidadPrevista > 0
    }

    private fun agregarPrevista(carril: Int, t: Double) {
        notasPrevistas[cantidadPrevista] = carril
        tiemposPrevistos[cantidadPrevista] = t
        cantidadPrevista++
        ultimaNota[carril] = t
    }

    private fun guardar(carril: Int, t: Double) {
        if (cuentas[carril] == CAPACIDAD_DE_HISTORIA) {
            val lista = tiempos[carril]
            System.arraycopy(lista, 1, lista, 0, CAPACIDAD_DE_HISTORIA - 1)
            cuentas[carril]--
        }
        tiempos[carril][cuentas[carril]++] = t
    }

    private fun podar(ahoraMs: Double, periodo: Double) {
        val limite = ahoraMs - (TIEMPOS_POR_COMPAS * periodo * 6 + 1000.0)
        for (c in 0 until CARRILES) {
            val lista = tiempos[c]
            var primero = 0
            while (primero < cuentas[c] && lista[primero] < limite) primero++
            if (primero > 0) {
                System.arraycopy(lista, primero, lista, 0, cuentas[c] - primero)
                cuentas[c] -= primero
            }
        }
    }

    private fun linealDe(v: Float): Float = expm1(v.toDouble()).toFloat() / 10f

    companion object {
        const val CARRILES = 4
        const val RANURAS_POR_TIEMPO = 4
        const val TIEMPOS_POR_COMPAS = 4
        const val UMBRAL_DE_CONFIANZA = 0.3f
        private const val CAPACIDAD_DE_SALIDA = 24
        private const val CAPACIDAD_DE_HISTORIA = 160
        private const val SEGUNDOS_DEL_FLUJO = 0.8f
        private const val SEGUNDOS_DEL_NIVEL = 3f
        private const val FLUJO_RELATIVO_MINIMO = 0.25f
        private const val MS_ENTRE_ONSETS = 140.0
        private const val MS_ENTRE_NOTAS_DEL_CARRIL = 150.0
        private const val MARGEN_DEL_ATRASO_MS = 150.0
        private const val ANTICIPO_MINIMO_MS = 500.0
        private const val MAXIMO_POR_RANURA = 2
        private const val MS_DE_TOLERANCIA_MINIMA = 45.0
    }
}
