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

    fun cierre(progreso: Float): Float = 1f - 0.16f * progreso

    fun ondulacion(x: Float, semilla: Int, variante: Int): Float = ondulacion(x, semilla * 7 + variante * 131 + 5)

    fun ondulacion(x: Float, semilla: Int): Float {
        val a = fase(semilla, 4)
        val b = fase(semilla, 5)
        return 0.6f * sin(x * 9f + a) + 0.4f * sin(x * 23f + b)
    }

    private fun fase(semilla: Int, cual: Int): Float {
        var h = semilla * 374761393 + cual * 668265263
        h = (h xor (h ushr 13)) * 1274126177
        h = h xor (h ushr 16)
        return (h and 0xFFFF) / 65536f * 6.2831855f
    }
}
