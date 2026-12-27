package com.dremarc.juegoderitmo

import kotlin.math.abs

class CalibradorDeSincronia {
    enum class Estado { IDLE, COLLECTING, DONE, FAILED }
    enum class Motivo { NONE, TOO_FEW, TOO_SPREAD, NO_RHYTHM, AMBIGUOUS, OUT_OF_RANGE, CHANGED }

    var estado = Estado.IDLE
        private set
    var motivo = Motivo.NONE
        private set
    var toques = 0
        private set
    var proposedMs = 0
        private set
    var medianOffsetMs = 0.0
        private set
    var trimmedMeanMs = 0.0
        private set
    var spreadMs = 0.0
        private set
    var validTaps = 0
        private set

    private var actualMs = 0
    private val golpes = DoubleArray(CAPACIDAD_DE_GOLPES)
    private var cabeza = 0
    private var cuantos = 0
    private val tiempos = DoubleArray(TOQUES_NECESARIOS)
    private val offsets = DoubleArray(TOQUES_NECESARIOS)
    private val orden = DoubleArray(TOQUES_NECESARIOS)
    private var ultimoToqueMs = -1.0e18

    fun start(retrasoActualMs: Int) {
        actualMs = retrasoActualMs
        toques = 0
        motivo = Motivo.NONE
        validTaps = 0
        ultimoToqueMs = -1.0e18
        estado = Estado.COLLECTING
    }

    fun reiniciar() {
        estado = Estado.IDLE
        motivo = Motivo.NONE
        toques = 0
        validTaps = 0
        cabeza = 0
        cuantos = 0
        proposedMs = 0
        medianOffsetMs = 0.0
        trimmedMeanMs = 0.0
        spreadMs = 0.0
        ultimoToqueMs = -1.0e18
    }

    fun hit(timeMs: Double) {
        while (cuantos > 0 && golpes[cabeza] < timeMs - VENTANA_DE_GOLPES_MS) {
            cabeza = (cabeza + 1) % CAPACIDAD_DE_GOLPES
            cuantos--
        }
        if (cuantos == CAPACIDAD_DE_GOLPES) {
            cabeza = (cabeza + 1) % CAPACIDAD_DE_GOLPES
            cuantos--
        }
        golpes[(cabeza + cuantos) % CAPACIDAD_DE_GOLPES] = timeMs
        cuantos++
    }

    fun tap(timeMs: Double) {
        if (estado != Estado.COLLECTING) return
        if (timeMs - ultimoToqueMs < SEPARACION_MINIMA_DE_TOQUES_MS) return
        ultimoToqueMs = timeMs
        tiempos[toques] = timeMs
        toques++
        if (toques >= TOQUES_NECESARIOS) resolver()
    }

    private fun puntaje(retraso: Double): Double {
        val desplazamiento = retraso - actualMs
        var suma = 0.0
        for (i in 0 until TOQUES_NECESARIOS) {
            var mejor = RADIO_DE_BUSQUEDA_MS
            for (k in 0 until cuantos) {
                val d = abs(tiempos[i] - golpes[(cabeza + k) % CAPACIDAD_DE_GOLPES] - desplazamiento)
                if (d < mejor) mejor = d
            }
            suma += mejor
        }
        return suma
    }

    private fun resolver() {
        if (cuantos < MINIMO_DE_GOLPES) {
            fallar(Motivo.NO_RHYTHM)
            return
        }
        val pasos = ((MAXIMO_RETRASO_MS + 2 * MARGEN_DE_BUSQUEDA_MS) / PASO_DE_BUSQUEDA_MS).toInt() + 1
        val candidatos = DoubleArray(pasos) { -MARGEN_DE_BUSQUEDA_MS + it * PASO_DE_BUSQUEDA_MS }
        val puntajes = DoubleArray(pasos) { puntaje(candidatos[it]) }
        var minimo = Double.MAX_VALUE
        for (v in puntajes) if (v < minimo) minimo = v
        val umbral = minimo * TOLERANCIA_DE_EMPATE + HOLGURA_POR_TOQUE_MS * TOQUES_NECESARIOS
        var elegido = -1
        for (c in 0 until pasos) {
            if (!esMinimoLocal(puntajes, c) || puntajes[c] > umbral) continue
            if (elegido < 0 || mejorQue(candidatos[c], candidatos[elegido])) elegido = c
        }
        val desplazamiento = candidatos[elegido] - actualMs
        var n = 0
        for (i in 0 until TOQUES_NECESARIOS) {
            var mejor = RADIO_DE_BUSQUEDA_MS
            var hallado = Double.NaN
            for (k in 0 until cuantos) {
                val g = golpes[(cabeza + k) % CAPACIDAD_DE_GOLPES]
                val d = abs(tiempos[i] - g - desplazamiento)
                if (d <= mejor) {
                    mejor = d
                    hallado = tiempos[i] - g
                }
            }
            if (!hallado.isNaN()) {
                offsets[n] = hallado
                n++
            }
        }
        validTaps = n
        if (n < MINIMO_DE_TOQUES_VALIDOS) {
            fallar(Motivo.TOO_FEW)
            return
        }
        for (i in 0 until n) orden[i] = offsets[i]
        ordenar(n)
        val mediana = medianaDeOrden(n)
        for (i in 0 until n) orden[i] = abs(offsets[i] - mediana)
        ordenar(n)
        val mad = medianaDeOrden(n) * ESCALA_DE_MAD
        for (i in 0 until n) orden[i] = abs(offsets[i] - mediana)
        val descartar = minOf(TOQUES_DESCARTADOS, n - 1)
        var suma = 0.0
        var cuenta = 0
        for (i in 0 until n) {
            var mayores = 0
            for (j in 0 until n) if (orden[j] > orden[i] || (orden[j] == orden[i] && j < i)) mayores++
            if (mayores >= descartar) {
                suma += offsets[i]
                cuenta++
            }
        }
        medianOffsetMs = mediana
        trimmedMeanMs = if (cuenta > 0) suma / cuenta else mediana
        spreadMs = mad
        val propuesto = actualMs + mediana
        proposedMs = actualMs
        if (mad > MAXIMA_DISPERSION_MS) {
            fallar(Motivo.TOO_SPREAD)
            return
        }
        for (c in 0 until pasos) {
            if (!esMinimoLocal(puntajes, c) || puntajes[c] > umbral) continue
            val separacion = abs(candidatos[c] - candidatos[elegido])
            if (separacion >= SEPARACION_AMBIGUA_MINIMA_MS && separacion <= SEPARACION_AMBIGUA_MAXIMA_MS) {
                fallar(Motivo.AMBIGUOUS)
                return
            }
        }
        if (propuesto < 0.0 || propuesto > MAXIMO_RETRASO_MS) {
            fallar(Motivo.OUT_OF_RANGE)
            return
        }
        proposedMs = Math.round(propuesto).toInt()
        motivo = Motivo.NONE
        estado = Estado.DONE
    }

    private fun mejorQue(a: Double, b: Double): Boolean {
        val aDentro = a >= 0.0 && a <= MAXIMO_RETRASO_MS
        val bDentro = b >= 0.0 && b <= MAXIMO_RETRASO_MS
        if (aDentro != bDentro) return aDentro
        return abs(a - actualMs) < abs(b - actualMs)
    }

    private fun esMinimoLocal(puntajes: DoubleArray, c: Int): Boolean =
        (c == 0 || puntajes[c] <= puntajes[c - 1]) && (c == puntajes.size - 1 || puntajes[c] <= puntajes[c + 1])

    fun invalidar() {
        if (estado == Estado.COLLECTING || estado == Estado.DONE) fallar(Motivo.CHANGED)
    }

    private fun fallar(m: Motivo) {
        motivo = m
        estado = Estado.FAILED
    }

    private fun ordenar(n: Int) {
        for (i in 1 until n) {
            val v = orden[i]
            var j = i - 1
            while (j >= 0 && orden[j] > v) {
                orden[j + 1] = orden[j]
                j--
            }
            orden[j + 1] = v
        }
    }

    private fun medianaDeOrden(n: Int): Double =
        if (n % 2 == 1) orden[n / 2] else (orden[n / 2 - 1] + orden[n / 2]) * 0.5

    companion object {
        const val TOQUES_NECESARIOS = 16
        const val MINIMO_DE_TOQUES_VALIDOS = 10
        const val TOQUES_DESCARTADOS = 3
        const val RADIO_DE_BUSQUEDA_MS = 350.0
        const val MAXIMA_DISPERSION_MS = 60.0
        const val MAXIMO_RETRASO_MS = 600
        const val VENTANA_DE_GOLPES_MS = 20000.0
        const val CAPACIDAD_DE_GOLPES = 256
        const val MINIMO_DE_GOLPES = 8
        const val SEPARACION_MINIMA_DE_TOQUES_MS = 80.0
        const val MARGEN_DE_BUSQUEDA_MS = 300.0
        const val PASO_DE_BUSQUEDA_MS = 5.0
        const val TOLERANCIA_DE_EMPATE = 1.2
        const val HOLGURA_POR_TOQUE_MS = 3.0
        const val SEPARACION_AMBIGUA_MINIMA_MS = 40.0
        const val SEPARACION_AMBIGUA_MAXIMA_MS = 450.0
        private const val ESCALA_DE_MAD = 1.4826
    }
}
