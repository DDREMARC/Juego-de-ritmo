package com.dremarc.juegoderitmo

import kotlin.math.abs

enum class Acierto { NADA, BIEN, PERFECTO }

class JuegoDeNotas {
    var cantidad = 0
        private set
    var aciertos = 0
        private set
    var fallos = 0
        private set
    var racha = 0
        private set
    var mejorRacha = 0
        private set
    var falloAhora = false
        private set
    var carrilDelFallo = -1
        private set
    val falloDelCarrilAhora = BooleanArray(NivelDeTeclas.CARRILES)
    var aciertoAhora = Acierto.NADA
        private set
    var carrilDelAcierto = -1
        private set
    var aparicionDelAcierto = Double.NaN
        private set
    var caidaDelAcierto = false
        private set
    var claveDelAcierto = Double.NaN
        private set
    var desvioDelAcierto = 0.0
        private set

    private val carriles = IntArray(CAPACIDAD)
    private val tiempos = DoubleArray(CAPACIDAD)
    private val estados = IntArray(CAPACIDAD)
    private val apariciones = DoubleArray(CAPACIDAD)
    private val caidas = BooleanArray(CAPACIDAD)
    private val claves = DoubleArray(CAPACIDAD)
    private val delLider = BooleanArray(CAPACIDAD)
    private val sinCosto = BooleanArray(CAPACIDAD)
    var carrilLiderAhora = -1

    fun carril(i: Int) = carriles[i]

    fun tiempo(i: Int) = tiempos[i]

    fun estado(i: Int) = estados[i]

    fun esCaida(i: Int) = caidas[i]

    fun reiniciar() {
        cantidad = 0
        aciertos = 0
        fallos = 0
        racha = 0
        mejorRacha = 0
    }

    fun limpiar() {
        cantidad = 0
    }

    fun agregar(carril: Int, tMs: Double, separacionMs: Double = 100.0, aparicionMs: Double = Double.NaN): Boolean {
        if (cantidad >= CAPACIDAD) return false
        for (i in 0 until cantidad) if (carriles[i] == carril && abs(tiempos[i] - tMs) < separacionMs) return false
        carriles[cantidad] = carril
        tiempos[cantidad] = tMs
        estados[cantidad] = PENDIENTE
        apariciones[cantidad] = aparicionMs
        caidas[cantidad] = false
        claves[cantidad] = Double.NaN
        delLider[cantidad] = carril == carrilLiderAhora
        sinCosto[cantidad] = false
        cantidad++
        return true
    }

    fun agregarCaida(carril: Int, tMs: Double, clave: Double, separacionMs: Double = 100.0, deMemoria: Boolean = false): Boolean {
        if (!agregar(carril, tMs, separacionMs)) return false
        caidas[cantidad - 1] = true
        claves[cantidad - 1] = clave
        if (deMemoria) {
            delLider[cantidad - 1] = false
            sinCosto[cantidad - 1] = true
        }
        return true
    }

    private fun buscarCaida(carril: Int, clave: Double): Int {
        for (i in 0 until cantidad) {
            if (caidas[i] && carriles[i] == carril && claves[i] == clave) return i
        }
        return -1
    }

    fun confirmarCaida(carril: Int, clave: Double, tMs: Double): Boolean {
        val i = buscarCaida(carril, clave)
        if (i < 0 || estados[i] != PENDIENTE) return false
        tiempos[i] = tMs
        return true
    }

    fun moverCaida(carril: Int, clave: Double, tMs: Double) {
        val i = buscarCaida(carril, clave)
        if (i >= 0 && estados[i] == PENDIENTE) tiempos[i] = tMs
    }

    fun quitarCaida(carril: Int, clave: Double): Boolean {
        val i = buscarCaida(carril, clave)
        if (i < 0 || estados[i] != PENDIENTE) return false
        quitarEn(i)
        return true
    }

    private fun quitarEn(i: Int) {
        for (j in i until cantidad - 1) {
            carriles[j] = carriles[j + 1]
            tiempos[j] = tiempos[j + 1]
            estados[j] = estados[j + 1]
            apariciones[j] = apariciones[j + 1]
            caidas[j] = caidas[j + 1]
            claves[j] = claves[j + 1]
            delLider[j] = delLider[j + 1]
            sinCosto[j] = sinCosto[j + 1]
        }
        cantidad--
    }

    fun quitarPendiente(carril: Int, desdeMs: Double): Boolean {
        for (i in 0 until cantidad) {
            if (estados[i] != PENDIENTE || caidas[i] || carriles[i] != carril || tiempos[i] < desdeMs) continue
            quitarEn(i)
            return true
        }
        return false
    }

    fun hayPendienteCerca(carril: Int, tMs: Double, margenMs: Double): Boolean {
        for (i in 0 until cantidad) {
            if (estados[i] == PENDIENTE && carriles[i] == carril && abs(tiempos[i] - tMs) <= VENTANA_BIEN_MS + margenMs) return true
        }
        return false
    }

    fun tocar(carril: Int, tMs: Double, ventanaDeCaidaMs: Double = VENTANA_PERFECTO_MS): Acierto {
        var mejor = -1
        var mejorDistancia = Double.MAX_VALUE
        for (i in 0 until cantidad) {
            if (estados[i] != PENDIENTE || carriles[i] != carril) continue
            val d = abs(tiempos[i] - tMs)
            if (d <= VENTANA_BIEN_MS && d < mejorDistancia) {
                mejorDistancia = d
                mejor = i
            }
        }
        if (mejor < 0) return Acierto.NADA
        estados[mejor] = ACERTADA
        aciertos++
        racha++
        if (racha > mejorRacha) mejorRacha = racha
        val limitePerfecto = if (caidas[mejor]) ventanaDeCaidaMs else VENTANA_PERFECTO_MS
        val resultado = if (mejorDistancia <= limitePerfecto) Acierto.PERFECTO else Acierto.BIEN
        aciertoAhora = resultado
        carrilDelAcierto = carril
        aparicionDelAcierto = apariciones[mejor]
        caidaDelAcierto = caidas[mejor]
        claveDelAcierto = claves[mejor]
        desvioDelAcierto = tMs - tiempos[mejor]
        return resultado
    }

    fun avanzar(tMs: Double) {
        falloAhora = false
        carrilDelFallo = -1
        falloDelCarrilAhora.fill(false)
        aciertoAhora = Acierto.NADA
        carrilDelAcierto = -1
        for (i in 0 until cantidad) {
            if (estados[i] == PENDIENTE && tMs - tiempos[i] > VENTANA_BIEN_MS + MS_DE_GRACIA) {
                if (sinCosto[i]) {
                    estados[i] = NEUTRA
                    racha = 0
                    continue
                }
                if (delLider[i] && carrilLiderAhora >= 0 && carriles[i] != carrilLiderAhora) {
                    estados[i] = NEUTRA
                    continue
                }
                estados[i] = FALLADA
                fallos++
                racha = 0
                falloAhora = true
                carrilDelFallo = carriles[i]
                if (carriles[i] in 0 until NivelDeTeclas.CARRILES) falloDelCarrilAhora[carriles[i]] = true
            }
        }
        var escritos = 0
        for (i in 0 until cantidad) {
            if (estados[i] != PENDIENTE && tMs - tiempos[i] > MS_EN_PANTALLA_DESPUES) continue
            if (escritos != i) {
                carriles[escritos] = carriles[i]
                tiempos[escritos] = tiempos[i]
                estados[escritos] = estados[i]
                apariciones[escritos] = apariciones[i]
                caidas[escritos] = caidas[i]
                claves[escritos] = claves[i]
                delLider[escritos] = delLider[i]
                sinCosto[escritos] = sinCosto[i]
            }
            escritos++
        }
        cantidad = escritos
    }

    fun romperRacha() {
        racha = 0
    }

    fun acertarSinNota() {
        aciertos++
        racha++
        if (racha > mejorRacha) mejorRacha = racha
    }

    fun avanzarSinResultados() {
        aciertoAhora = Acierto.NADA
        carrilDelAcierto = -1
        falloAhora = false
    }

    companion object {
        const val PENDIENTE = 0
        const val ACERTADA = 1
        const val FALLADA = 2
        const val NEUTRA = 3
        const val VENTANA_PERFECTO_MS = 100.0
        const val VENTANA_BIEN_MS = 230.0
        private const val CAPACIDAD = 48
        private const val MS_DE_GRACIA = 20.0
        private const val MS_EN_PANTALLA_DESPUES = 500.0
    }
}
