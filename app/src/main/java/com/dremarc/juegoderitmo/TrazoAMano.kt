package com.dremarc.juegoderitmo

import kotlin.math.sin

object TrazoAMano {
    const val SOLAPE_EN_RADIANES = 0.5f
    const val PUNTOS = 44

    fun variante(segundos: Float, cuadrosPorSegundo: Float = 7f, cuantas: Int = 3): Int =
        ((segundos * cuadrosPorSegundo).toInt() % cuantas + cuantas) % cuantas

    fun radio(angulo: Float, semilla: Int, variante: Int, amplitud: Float): Float =
        1f + (radio(angulo, semilla * 7 + variante * 131 + 5) - 1f) * amplitud

    fun radio(angulo: Float, semilla: Int): Float {
        val a = fase(semilla, 1)
        val b = fase(semilla, 2)
        val c = fase(semilla, 3)
        return 1f + 0.03f * sin(2f * angulo + a) + 0.02f * sin(3f * angulo + b) + 0.012f * sin(5f * angulo + c)
    }

    fun radioMaximo(amplitud: Float): Float = 1f + 0.062f * amplitud

    fun cierre(progreso: Float): Float = 1f - 0.16f * progreso

    fun ondulacion(x: Float, semilla: Int, variante: Int): Float = ondulacion(x, semilla * 7 + variante * 131 + 5)

    fun ondulacion(x: Float, semilla: Int): Float {
        val a = fase(semilla, 4)
        val b = fase(semilla, 5)
        return 0.6f * sin(x * 9f + a) + 0.4f * sin(x * 23f + b)
    }

    private const val DOS_PI = 6.2831855f
    private const val TAMANO_TABLA = 1024
    private const val MASCARA_TABLA = TAMANO_TABLA - 1
    private const val ESCALA_TABLA = TAMANO_TABLA / DOS_PI
    private const val TAMANO_FASES = 512

    private val tablaSeno = FloatArray(TAMANO_TABLA + 1) { sin(it * DOS_PI / TAMANO_TABLA) }
    private val fasesA = FloatArray(TAMANO_FASES) { fase(it, 11) }
    private val fasesB = FloatArray(TAMANO_FASES) { fase(it, 12) }
    private val fasesC = FloatArray(TAMANO_FASES) { fase(it, 13) }
    private val ritmos = FloatArray(TAMANO_FASES) { 0.7f + 0.6f * fase(it, 14) / DOS_PI }

    fun senoRapido(x: Float): Float {
        var u = x * ESCALA_TABLA
        val entero = u.toInt() - if (u < 0f) 1 else 0
        u -= entero
        val i = entero and MASCARA_TABLA
        val a = tablaSeno[i]
        return a + (tablaSeno[i + 1] - a) * u
    }

    private fun indice(semilla: Int): Int {
        var h = semilla * -1640531535
        h = h xor (h ushr 15)
        return h and (TAMANO_FASES - 1)
    }

    fun ondulacion(x: Float, semilla: Int, tiempo: Float): Float {
        val i = indice(semilla)
        val r = ritmos[i]
        return 0.6f * senoRapido(x * 9f + fasesA[i] + tiempo * 2.1f * r) +
            0.4f * senoRapido(x * 23f + fasesB[i] + tiempo * 3.3f * (2f - r))
    }

    fun radio(angulo: Float, semilla: Int, tiempo: Float, amplitud: Float): Float {
        val i = indice(semilla)
        val r = ritmos[i]
        val t = tiempo * r
        val v = 1f + 0.03f * senoRapido(2f * angulo + fasesA[i] + t * 1.7f) +
            0.02f * senoRapido(3f * angulo + fasesB[i] - t * 2.3f) +
            0.012f * senoRapido(5f * angulo + fasesC[i] + t * 3.1f)
        return 1f + (v - 1f) * amplitud
    }

    fun respiracion(tiempo: Float, semilla: Int, fuerza: Float): Float {
        val i = indice(semilla)
        return 1f + fuerza * senoRapido(tiempo * 1.6f * ritmos[i] + fasesA[i])
    }

    fun balanceo(tiempo: Float, semilla: Int, fuerza: Float): Float {
        val i = indice(semilla)
        return fuerza * senoRapido(tiempo * 1.1f * ritmos[i] + fasesB[i])
    }

    private fun fase(semilla: Int, cual: Int): Float {
        var h = semilla * 374761393 + cual * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFF) / 65536f * 6.2831855f
    }
}
