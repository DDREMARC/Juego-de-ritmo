package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

class PredictorDeRitmo {
    var periodoMs = 0.0
        private set
    var faseMs = 0.0
        private set
    var confianza = 0f
        private set

    val bpm: Double
        get() = if (periodoMs > 0) 60000.0 / periodoMs else 0.0

    private val senal = FloatArray(CAPACIDAD)
    private val x = FloatArray(CAPACIDAD)
    private val r = FloatArray(LAG_MAXIMO * 2 + 2)
    private var binActual = Long.MIN_VALUE
    private var primerBin = Long.MIN_VALUE
    private var ultimaRevisionMs = Double.NEGATIVE_INFINITY
    private var tieneEstimacion = false
    private var fallosSeguidos = 0
    private var ultimoCuadro = 0f
    private var votosDelDoble = 0

    fun reiniciar() {
        senal.fill(0f)
        binActual = Long.MIN_VALUE
        primerBin = Long.MIN_VALUE
        ultimaRevisionMs = Double.NEGATIVE_INFINITY
        tieneEstimacion = false
        fallosSeguidos = 0
        ultimoCuadro = 0f
        votosDelDoble = 0
        periodoMs = 0.0
        faseMs = 0.0
        confianza = 0f
    }

    fun sembrar(periodo: Double, fase: Double, confianzaInicial: Float) {
        if (tieneEstimacion || periodo <= 0.0) return
        periodoMs = periodo
        faseMs = fase
        confianza = confianzaInicial
        tieneEstimacion = true
        fallosSeguidos = 0
    }

    fun proximoGolpe(desdeMs: Double): Double {
        if (periodoMs <= 0.0) return Double.NaN
        val n = Math.ceil((desdeMs - faseMs) / periodoMs)
        return faseMs + n * periodoMs
    }

    fun golpeMasCercano(tMs: Double): Double {
        if (periodoMs <= 0.0) return tMs
        return faseMs + round((tMs - faseMs) / periodoMs) * periodoMs
    }

    fun agregar(subida: Float, tMs: Double) {
        if (tMs < 0.0) return
        val bin = floor(tMs / MS_POR_BIN).toLong()
        if (binActual == Long.MIN_VALUE) {
            binActual = bin
            primerBin = bin
        }
        if (bin > binActual) {
            if (bin - binActual >= CAPACIDAD) {
                senal.fill(ultimoCuadro)
            } else {
                var b = binActual + 1
                while (b < bin) {
                    senal[(b % CAPACIDAD).toInt()] = ultimoCuadro
                    b++
                }
            }
            senal[(bin % CAPACIDAD).toInt()] = 0f
            binActual = bin
        }
        if (bin == binActual) {
            val i = (bin % CAPACIDAD).toInt()
            senal[i] = max(senal[i], subida)
        }
        ultimoCuadro = subida
        if (tMs - ultimaRevisionMs >= MS_ENTRE_REVISIONES) {
            ultimaRevisionMs = tMs
            revisar()
        }
    }

    private fun revisar() {
        val n = min(CAPACIDAD.toLong(), binActual - primerBin + 1).toInt()
        if (n < MINIMO_DE_BINS) return
        val inicio = binActual - n + 1
        var media = 0f
        for (i in 0 until n) {
            x[i] = senal[((inicio + i) % CAPACIDAD).toInt()]
            media += x[i]
        }
        media /= n
        var energia = 0f
        for (i in 0 until n) {
            x[i] -= media
            energia += x[i] * x[i]
        }
        energia /= n
        if (energia < 1e-6f) {
            confianza = 0f
            return
        }

        val lagTope = min(LAG_MAXIMO * 2 + 1, n / 2)
        for (lag in LAG_MINIMO..lagTope) {
            var suma = 0f
            for (i in lag until n) suma += x[i] * x[i - lag]
            r[lag] = suma / (n - lag) / energia
        }

        var mejorLag = -1
        var mejorPuntaje = -1f
        var sumaR = 0f
        var cuantos = 0
        val ultimo = min(LAG_MAXIMO, lagTope)
        for (lag in LAG_MINIMO..ultimo) {
            sumaR += r[lag]
            cuantos++
            val doble = if (2 * lag <= lagTope) r[2 * lag] else 0f
            val bpmDelLag = 60000.0 / (lag * MS_POR_BIN)
            val cercaDelActual = tieneEstimacion && periodoMs > 0 && abs(lag * MS_POR_BIN - periodoMs) < 0.06 * periodoMs
            val puntaje = (r[lag] + 0.5f * doble) * previo(bpmDelLag) * (if (cercaDelActual) 1.15f else 1f)
            if (puntaje > mejorPuntaje) {
                mejorPuntaje = puntaje
                mejorLag = lag
            }
        }
        if (mejorLag < 0) return
        val mitad = mejorLag / 2
        val fuerteALaMitad = mitad >= LAG_MINIMO && r[mitad] >= RAZON_DEL_DOBLE * r[mejorLag] &&
            60000.0 / (mitad * MS_POR_BIN) <= BPM_MAXIMO_AL_DOBLAR
        votosDelDoble = if (fuerteALaMitad) votosDelDoble + 1 else 0
        if (fuerteALaMitad && (!tieneEstimacion || votosDelDoble >= VOTOS_PARA_DOBLAR)) {
            mejorLag = mitad
            votosDelDoble = 0
        }

        val base = if (cuantos > 0) sumaR / cuantos else 0f
        val confianzaNueva = ((r[mejorLag] - base - 0.1f) * 2.5f).coerceIn(0f, 1f)
        confianza = confianzaNueva

        var mejorPeriodo = mejorLag.toDouble()
        var mejorFase = 0.0
        var mejorSuma = -Float.MAX_VALUE
        var candidato = mejorLag - 1.0
        while (candidato <= mejorLag + 1.0 + 1e-9) {
            var fase = 0.0
            while (fase < candidato) {
                var suma = 0f
                var pos = fase
                while (pos < n - 1) {
                    val i = pos.toInt()
                    val fr = (pos - i).toFloat()
                    suma += x[i] * (1f - fr) + x[i + 1] * fr
                    pos += candidato
                }
                if (suma > mejorSuma) {
                    mejorSuma = suma
                    mejorPeriodo = candidato
                    mejorFase = fase
                }
                fase += 0.5
            }
            candidato += 0.05
        }
        val periodoNuevo = mejorPeriodo * MS_POR_BIN
        val faseNueva = (inicio + mejorFase) * MS_POR_BIN + MS_POR_BIN / 2

        if (!tieneEstimacion) {
            if (confianzaNueva < CONFIANZA_PARA_CORREGIR) return
            periodoMs = periodoNuevo
            faseMs = faseNueva
            tieneEstimacion = true
            fallosSeguidos = 0
            return
        }
        if (confianzaNueva < CONFIANZA_PARA_CORREGIR) return

        var errorFase = (faseNueva - faseMs) % periodoMs
        if (errorFase > periodoMs / 2) errorFase -= periodoMs
        if (errorFase < -periodoMs / 2) errorFase += periodoMs
        val errorPeriodo = (periodoNuevo - periodoMs) / periodoMs
        if (abs(errorFase) < 0.15 * periodoMs && abs(errorPeriodo) < 0.08) {
            periodoMs += CORRECCION * (periodoNuevo - periodoMs)
            faseMs += CORRECCION * errorFase
            fallosSeguidos = 0
        } else {
            fallosSeguidos++
            confianza = min(confianza, 0.2f)
            if (fallosSeguidos >= FALLOS_PARA_REINICIAR) {
                periodoMs = periodoNuevo
                faseMs = faseNueva
                fallosSeguidos = 0
            }
        }
    }

    private fun previo(bpm: Double): Float {
        val octavas = ln(bpm / 120.0) / ln(2.0)
        return exp(-0.5 * (octavas / 0.9) * (octavas / 0.9)).toFloat()
    }

    private companion object {
        const val MS_POR_BIN = 10.0
        const val CAPACIDAD = 600
        const val MINIMO_DE_BINS = 300
        const val LAG_MINIMO = 33
        const val LAG_MAXIMO = 86
        const val MS_ENTRE_REVISIONES = 500.0
        const val CORRECCION = 0.2
        const val FALLOS_PARA_REINICIAR = 3
        const val CONFIANZA_PARA_CORREGIR = 0.15f
        const val RAZON_DEL_DOBLE = 0.7f
        const val BPM_MAXIMO_AL_DOBLAR = 182.0
        const val VOTOS_PARA_DOBLAR = 2
    }
}
