package com.dremarc.juegoderitmo

import kotlin.math.cos
import kotlin.math.sin

class Particulas(private val capacidad: Int = 160) {
    private val xs = FloatArray(capacidad)
    private val ys = FloatArray(capacidad)
    private val vxs = FloatArray(capacidad)
    private val vys = FloatArray(capacidad)
    private val vidas = FloatArray(capacidad)
    private val vidasTotales = FloatArray(capacidad)
    private var semilla = 0x2F6E2B1

    var cantidad = 0
        private set

    fun x(i: Int) = xs[i]

    fun y(i: Int) = ys[i]

    fun vida(i: Int) = vidas[i] / vidasTotales[i]

    fun emitir(cuantas: Int, x: Float, y: Float, velocidad: Float, segundosDeVida: Float = 0.6f) {
        repeat(cuantas) {
            if (cantidad == capacidad) return
            val angulo = azar() * 6.2831855f
            val rapidez = velocidad * (0.4f + 0.6f * azar())
            xs[cantidad] = x
            ys[cantidad] = y
            vxs[cantidad] = cos(angulo) * rapidez
            vys[cantidad] = sin(angulo) * rapidez
            vidasTotales[cantidad] = segundosDeVida * (0.6f + 0.4f * azar())
            vidas[cantidad] = vidasTotales[cantidad]
            cantidad++
        }
    }

    fun avanzar(segundos: Float) {
        var i = 0
        while (i < cantidad) {
            vidas[i] -= segundos
            if (vidas[i] <= 0f) {
                cantidad--
                xs[i] = xs[cantidad]
                ys[i] = ys[cantidad]
                vxs[i] = vxs[cantidad]
                vys[i] = vys[cantidad]
                vidas[i] = vidas[cantidad]
                vidasTotales[i] = vidasTotales[cantidad]
            } else {
                xs[i] += vxs[i] * segundos
                ys[i] += vys[i] * segundos
                vxs[i] *= FRENO
                vys[i] *= FRENO
                i++
            }
        }
    }

    private fun azar(): Float {
        semilla = semilla xor (semilla shl 13)
        semilla = semilla xor (semilla ushr 17)
        semilla = semilla xor (semilla shl 5)
        return (semilla ushr 8) / 16777216f
    }

    private companion object {
        const val FRENO = 0.97f
    }
}
