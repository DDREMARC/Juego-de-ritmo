package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class TrazoDelPiano {
    private val tiemposSonido = Array(TECLAS) { DoubleArray(MUESTRAS) }
    private val nivelesSonido = Array(TECLAS) { FloatArray(MUESTRAS) }
    private val cabezaSonido = IntArray(TECLAS)
    private val cuentaSonido = IntArray(TECLAS)
    private var ultimaMuestraMs = Double.NEGATIVE_INFINITY

    private val inicios = Array(TECLAS) { DoubleArray(TOQUES) }
    private val duraciones = Array(TECLAS) { DoubleArray(TOQUES) }
    private val fuerzas = Array(TECLAS) { FloatArray(TOQUES) }
    private val resultados = Array(TECLAS) { IntArray(TOQUES) }
    private val cabezaToques = IntArray(TECLAS)
    private val cuentaToques = IntArray(TECLAS)
    private val abajo = BooleanArray(TECLAS)

    var resultadoDeLaConsulta = PENDIENTE
        private set

    fun reiniciar() {
        for (k in 0 until TECLAS) {
            cabezaSonido[k] = 0
            cuentaSonido[k] = 0
            cabezaToques[k] = 0
            cuentaToques[k] = 0
            abajo[k] = false
        }
        ultimaMuestraMs = Double.NEGATIVE_INFINITY
        resultadoDeLaConsulta = PENDIENTE
    }

    fun cantidadDeToques(k: Int): Int = cuentaToques[k]

    fun muestrear(tMs: Double, graves: Float, medios: Float, agudos: Float, mediosAltos: Float = medios) {
        envejecer(tMs)
        if (tMs - ultimaMuestraMs < MS_ENTRE_MUESTRAS) return
        ultimaMuestraMs = tMs
        agregarSonido(0, tMs, graves)
        agregarSonido(1, tMs, medios)
        agregarSonido(2, tMs, agudos)
        agregarSonido(3, tMs, mediosAltos)
    }

    private fun agregarSonido(k: Int, tMs: Double, nivel: Float) {
        val i = cabezaSonido[k]
        tiemposSonido[k][i] = tMs
        nivelesSonido[k][i] = nivel.coerceIn(0f, 1f)
        cabezaSonido[k] = (i + 1) % MUESTRAS
        if (cuentaSonido[k] < MUESTRAS) cuentaSonido[k]++
    }

    fun nivelSonido(k: Int, tMs: Double): Float {
        val n = cuentaSonido[k]
        if (n == 0) return 0f
        var siguiente = -1
        for (paso in 0 until n) {
            val i = (cabezaSonido[k] - 1 - paso + MUESTRAS) % MUESTRAS
            val t = tiemposSonido[k][i]
            if (t <= tMs) {
                if (siguiente < 0) return if (tMs - t > MS_ENTRE_MUESTRAS * 3) 0f else nivelesSonido[k][i]
                val ts = tiemposSonido[k][siguiente]
                val f = if (ts > t) ((tMs - t) / (ts - t)).toFloat() else 0f
                return nivelesSonido[k][i] + (nivelesSonido[k][siguiente] - nivelesSonido[k][i]) * f
            }
            siguiente = i
        }
        return 0f
    }

    fun tocar(k: Int, tMs: Double) {
        var recientes = 0
        for (j in 0 until cuentaToques[k]) {
            if (tMs - inicios[k][j] in 0.0..MS_RAPIDO) recientes++
        }
        val i = cabezaToques[k]
        inicios[k][i] = tMs
        duraciones[k][i] = 0.0
        fuerzas[k][i] = min(1f, FUERZA_BASE + FUERZA_POR_TOQUE_RAPIDO * recientes)
        resultados[k][i] = PENDIENTE
        cabezaToques[k] = (i + 1) % TOQUES
        if (cuentaToques[k] < TOQUES) cuentaToques[k]++
        abajo[k] = true
    }

    fun sostener(k: Int, apretada: Boolean, tMs: Double) {
        if (!apretada) {
            abajo[k] = false
            return
        }
        if (!abajo[k] || cuentaToques[k] == 0) return
        val i = (cabezaToques[k] - 1 + TOQUES) % TOQUES
        val duracion = max(0.0, tMs - inicios[k][i])
        duraciones[k][i] = duracion
        if (duracion >= MS_PARA_SOSTENER) {
            val extra = min(1f, ((duracion - MS_PARA_SOSTENER) / MS_DE_SUBIDA_SOSTENIDA).toFloat())
            fuerzas[k][i] = max(fuerzas[k][i], FUERZA_SOSTENIDA + (1f - FUERZA_SOSTENIDA) * extra)
        }
    }

    fun inicioDelUltimo(k: Int): Double =
        if (cuentaToques[k] == 0) Double.NEGATIVE_INFINITY else inicios[k][(cabezaToques[k] - 1 + TOQUES) % TOQUES]

    fun calificar(k: Int, bien: Boolean, inicioMs: Double) {
        for (j in 0 until cuentaToques[k]) {
            if (abs(inicios[k][j] - inicioMs) < 0.5 && resultados[k][j] == PENDIENTE) {
                resultados[k][j] = if (bien) BIEN else MAL
                return
            }
        }
    }

    fun calificarSostenida(k: Int, bien: Boolean, inicioMs: Double) {
        for (j in 0 until cuentaToques[k]) {
            if (abs(inicios[k][j] - inicioMs) < 0.5) {
                resultados[k][j] = if (bien) BIEN else MAL
                return
            }
        }
    }

    fun perdonar(k: Int, inicioMs: Double) {
        for (j in 0 until cuentaToques[k]) {
            if (abs(inicios[k][j] - inicioMs) < 0.5 && resultados[k][j] == PENDIENTE) {
                resultados[k][j] = NEUTRO
                return
            }
        }
    }

    private fun envejecer(tMs: Double) {
        for (k in 0 until TECLAS) {
            val ultimo = (cabezaToques[k] - 1 + TOQUES) % TOQUES
            for (j in 0 until cuentaToques[k]) {
                if (abajo[k] && j == ultimo) continue
                if (resultados[k][j] == PENDIENTE && tMs - inicios[k][j] > MS_PARA_DAR_POR_PERDIDO) resultados[k][j] = MAL
            }
        }
    }

    fun altura(k: Int, tMs: Double): Float {
        var mejor = 0f
        var resultado = PENDIENTE
        for (j in 0 until cuentaToques[k]) {
            val dt = tMs - inicios[k][j]
            if (dt < -MS_DE_SUBIDA || dt > duraciones[k][j] + MS_DE_BAJADA) continue
            val f = fuerzas[k][j]
            val h = when {
                dt < 0.0 -> f * (1.0 + dt / MS_DE_SUBIDA).toFloat()
                dt <= duraciones[k][j] -> f
                else -> f * (1.0 - (dt - duraciones[k][j]) / MS_DE_BAJADA).toFloat()
            }
            if (h > mejor) {
                mejor = h
                resultado = resultados[k][j]
            }
        }
        resultadoDeLaConsulta = resultado
        return mejor
    }

    companion object {
        const val TECLAS = 4
        const val PENDIENTE = 0
        const val BIEN = 1
        const val MAL = 2
        const val NEUTRO = 3
        const val MUESTRAS = 128
        const val TOQUES = 24
        const val MS_ENTRE_MUESTRAS = 40.0
        const val MS_RAPIDO = 500.0
        const val MS_DE_SUBIDA = 50.0
        const val MS_DE_BAJADA = 160.0
        const val MS_PARA_SOSTENER = 350.0
        const val MS_DE_SUBIDA_SOSTENIDA = 1000.0
        const val MS_PARA_DAR_POR_PERDIDO = 600.0
        const val FUERZA_BASE = 0.3f
        const val FUERZA_POR_TOQUE_RAPIDO = 0.22f
        const val FUERZA_SOSTENIDA = 0.6f
    }
}
