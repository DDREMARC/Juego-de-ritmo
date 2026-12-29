package com.dremarc.juegoderitmo

import kotlin.math.abs
import kotlin.math.hypot

enum class Gesto { NINGUNO, SALTO, VUELCO_ARRIBA, VUELCO_ABAJO, EMBESTIDA }

class ArbitroDeGestos(private val maximoDeDedos: Int = 6) {
    private val activo = BooleanArray(maximoDeDedos)
    private val xInicio = FloatArray(maximoDeDedos)
    private val yInicio = FloatArray(maximoDeDedos)
    private val tInicio = LongArray(maximoDeDedos)
    private val enSueloAlTocar = BooleanArray(maximoDeDedos)
    private val saltoHecho = BooleanArray(maximoDeDedos)
    private val empuja = BooleanArray(maximoDeDedos)
    private val planea = BooleanArray(maximoDeDedos)
    private val vuelcoHecho = BooleanArray(maximoDeDedos)
    private val bloqueado = BooleanArray(maximoDeDedos)
    private val xUltimo = FloatArray(maximoDeDedos)
    private val tMovimiento = LongArray(maximoDeDedos)
    private val histX = FloatArray(maximoDeDedos * MUESTRAS)
    private val histY = FloatArray(maximoDeDedos * MUESTRAS)
    private val histT = LongArray(maximoDeDedos * MUESTRAS)
    private val cuantas = IntArray(maximoDeDedos)
    private val cabeza = IntArray(maximoDeDedos)

    var ancho = 1f
    var alto = 1f

    val empujando: Boolean
        get() {
            for (i in 0 until maximoDeDedos) if (activo[i] && empuja[i]) return true
            return false
        }

    val planeando: Boolean
        get() {
            for (i in 0 until maximoDeDedos) if (activo[i] && planea[i]) return true
            return false
        }

    fun configurar(anchoDePantalla: Float, altoDePantalla: Float) {
        ancho = anchoDePantalla
        alto = altoDePantalla
    }

    fun reiniciar() {
        for (i in 0 until maximoDeDedos) soltarEstado(i)
    }

    fun alTocar(dedo: Int, x: Float, y: Float, tMs: Long, enSuelo: Boolean) {
        if (dedo !in 0 until maximoDeDedos) return
        activo[dedo] = true
        xInicio[dedo] = x
        yInicio[dedo] = y
        tInicio[dedo] = tMs
        enSueloAlTocar[dedo] = enSuelo
        saltoHecho[dedo] = false
        empuja[dedo] = false
        planea[dedo] = false
        vuelcoHecho[dedo] = false
        bloqueado[dedo] = false
        xUltimo[dedo] = x
        tMovimiento[dedo] = tMs
        cuantas[dedo] = 0
        cabeza[dedo] = 0
        anotar(dedo, x, y, tMs)
    }

    private fun anotar(dedo: Int, x: Float, y: Float, tMs: Long) {
        val k = dedo * MUESTRAS + cabeza[dedo]
        histX[k] = x
        histY[k] = y
        histT[k] = tMs
        cabeza[dedo] = (cabeza[dedo] + 1) % MUESTRAS
        if (cuantas[dedo] < MUESTRAS) cuantas[dedo]++
    }

    fun alMover(dedo: Int, x: Float, y: Float, tMs: Long): Gesto {
        if (dedo !in 0 until maximoDeDedos || !activo[dedo]) return Gesto.NINGUNO
        if (abs(x - xUltimo[dedo]) > QUIETO_PX * alto) {
            xUltimo[dedo] = x
            tMovimiento[dedo] = tMs
        }
        val dx = x - xInicio[dedo]
        val dy = yInicio[dedo] - y
        val recorrido = hypot(dx, dy)
        val duracion = tMs - tInicio[dedo]

        anotar(dedo, x, y, tMs)
        if (!vuelcoHecho[dedo] && !planea[dedo]) {
            val umbral = UMBRAL_VUELCO * alto * (if (empuja[dedo]) FACTOR_VUELCO_EMPUJANDO else 1f)
            for (m in 0 until cuantas[dedo]) {
                val k = dedo * MUESTRAS + m
                if (tMs - histT[k] > VENTANA_VUELCO_MS) continue
                val ay = histY[k] - y
                val ax = x - histX[k]
                if (abs(ay) >= umbral && abs(ax) <= abs(ay) * DOMINIO_VERTICAL) {
                    empuja[dedo] = false
                    bloqueado[dedo] = true
                    vuelcoHecho[dedo] = true
                    return if (ay > 0f) Gesto.VUELCO_ARRIBA else Gesto.VUELCO_ABAJO
                }
            }
        }

        if (!planea[dedo] && !vuelcoHecho[dedo]) {
            val minimo = UMBRAL_PLANEO * ancho * (if (empuja[dedo]) FACTOR_PLANEO_EMPUJANDO else 1f)
            val horizontal = dx >= minimo && abs(dy) <= dx * DOMINIO_HORIZONTAL
            val asentado = duracion > DASH_MAXIMO_MS || tMs - tMovimiento[dedo] >= QUIETO_MS
            if (horizontal && asentado) {
                planea[dedo] = true
                empuja[dedo] = false
                bloqueado[dedo] = true
            }
        } else if (planea[dedo] && dx < UMBRAL_PLANEO * ancho * HISTERESIS_PLANEO) {
            planea[dedo] = false
        }

        if (!empuja[dedo] && !planea[dedo] && !bloqueado[dedo] && !vuelcoHecho[dedo] &&
            duracion >= MANTENER_MS && recorrido <= TOLERANCIA_DE_MANTENER * alto
        ) {
            empuja[dedo] = true
        }

        if (!saltoHecho[dedo] && enSueloAlTocar[dedo] && !empuja[dedo] && !planea[dedo] && !vuelcoHecho[dedo] &&
            duracion >= CONFIRMAR_SALTO_MS && recorrido <= CONFIRMAR_SALTO_PX * alto
        ) {
            saltoHecho[dedo] = true
            return Gesto.SALTO
        }
        return Gesto.NINGUNO
    }

    fun vuelcoAplicado(dedo: Int) {
        if (dedo in 0 until maximoDeDedos) vuelcoHecho[dedo] = true
    }

    fun vuelcoRechazado(dedo: Int) {
        if (dedo in 0 until maximoDeDedos) {
            vuelcoHecho[dedo] = false
            val k = dedo * MUESTRAS + (cabeza[dedo] + MUESTRAS - 1) % MUESTRAS
            val x = histX[k]
            val y = histY[k]
            val t = histT[k]
            cuantas[dedo] = 0
            cabeza[dedo] = 0
            anotar(dedo, x, y, t)
        }
    }

    fun alSoltar(dedo: Int, x: Float, y: Float, tMs: Long): Gesto {
        if (dedo !in 0 until maximoDeDedos || !activo[dedo]) return Gesto.NINGUNO
        val dx = x - xInicio[dedo]
        val dy = y - yInicio[dedo]
        val duracion = tMs - tInicio[dedo]
        var resultado = Gesto.NINGUNO
        if (!empuja[dedo] && !planea[dedo] && !vuelcoHecho[dedo]) {
            if (duracion <= DASH_MAXIMO_MS && dx >= DASH_MINIMO * ancho && abs(dy) <= dx * DOMINIO_HORIZONTAL) {
                resultado = Gesto.EMBESTIDA
            } else if (!saltoHecho[dedo] && duracion < MANTENER_MS && hypot(dx, dy) <= TOLERANCIA_QUIETO * alto) {
                resultado = Gesto.SALTO
            }
        }
        soltarEstado(dedo)
        return resultado
    }

    private fun soltarEstado(dedo: Int) {
        activo[dedo] = false
        empuja[dedo] = false
        planea[dedo] = false
        vuelcoHecho[dedo] = false
        saltoHecho[dedo] = false
        bloqueado[dedo] = false
    }

    companion object {
        const val MUESTRAS = 48
        const val MANTENER_MS = 150L
        const val CONFIRMAR_SALTO_MS = 45L
        const val CONFIRMAR_SALTO_PX = 0.025f
        const val TOLERANCIA_QUIETO = 0.09f
        const val TOLERANCIA_DE_MANTENER = 0.05f
        const val QUIETO_PX = 0.006f
        const val QUIETO_MS = 100L
        const val UMBRAL_VUELCO = 0.12f
        const val FACTOR_VUELCO_EMPUJANDO = 1.5f
        const val VENTANA_VUELCO_MS = 350L
        const val DOMINIO_VERTICAL = 0.8f
        const val UMBRAL_PLANEO = 0.07f
        const val FACTOR_PLANEO_EMPUJANDO = 1.6f
        const val HISTERESIS_PLANEO = 0.4f
        const val DOMINIO_HORIZONTAL = 0.6f
        const val DASH_MAXIMO_MS = 240L
        const val DASH_MINIMO = 0.1f
    }
}
