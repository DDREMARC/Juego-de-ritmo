package com.dremarc.juegoderitmo

import kotlin.math.abs

class CalibradorDeSincronia {
    enum class Estado { IDLE, COLLECTING, DONE, FAILED }
    enum class Motivo { NONE, TOO_FEW, TOO_SPREAD, NO_RHYTHM }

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

    private fun resolver() {
        if (cuantos < MINIMO_DE_GOLPES) {
            fallar(Motivo.NO_RHYTHM)
            return
        }
        var n = 0
        for (i in 0 until TOQUES_NECESARIOS) {
            val t = tiempos[i]
            var mejor = Double.MAX_VALUE
            var mejorOffset = 0.0
            for (k in 0 until cuantos) {
                val d = t - golpes[(cabeza + k) % CAPACIDAD_DE_GOLPES]
                if (abs(d) < abs(mejor)) {
                    mejor = d
                    mejorOffset = d
                }
            }
            if (abs(mejor) <= RADIO_DE_BUSQUEDA_MS) {
                offsets[n] = mejorOffset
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
        proposedMs = (actualMs + mediana).toInt().coerceIn(0, MAXIMO_RETRASO_MS)
        if (mad > MAXIMA_DISPERSION_MS) {
            fallar(Motivo.TOO_SPREAD)
            return
        }
        motivo = Motivo.NONE
        estado = Estado.DONE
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
        private const val ESCALA_DE_MAD = 1.4826
    }
}
