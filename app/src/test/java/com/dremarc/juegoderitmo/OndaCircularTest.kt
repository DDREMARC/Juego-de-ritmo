package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO = 1f / 60f

private fun seno(amplitud: Int, fase: Double) = IntArray(1024) { (amplitud * sin(2 * PI * 4 * it / 1024 + fase)).roundToInt() }

class OndaCircularTest {
    @Test fun `el silencio deja el circulo liso`() {
        val onda = OndaCircular()
        repeat(60) { onda.avanzar(CUADRO, IntArray(1024)) }
        for (i in 0 until onda.puntos) assertEquals(0f, onda.amplitud(i), 0.001f)
    }

    @Test fun `la onda es simetrica como un icono de voz`() {
        val onda = OndaCircular()
        repeat(120) { onda.avanzar(CUADRO, seno(100, it * 0.4)) }
        for (i in 0 until onda.puntos) assertEquals(onda.amplitud(i), onda.amplitud(onda.puntos - 1 - i), 1e-5f)
    }

    @Test fun `el sonido mueve la onda y se queda dentro de menos uno a uno`() {
        val onda = OndaCircular()
        var maximo = 0f
        var minimo = 0f
        repeat(240) {
            onda.avanzar(CUADRO, seno(120, it * 0.9))
            for (i in 0 until onda.puntos) {
                maximo = maxOf(maximo, onda.amplitud(i))
                minimo = minOf(minimo, onda.amplitud(i))
            }
        }
        assertTrue("maximo $maximo", maximo > 0.5f && maximo <= 1f)
        assertTrue("minimo $minimo", minimo < -0.5f && minimo >= -1f)
    }

    @Test fun `un sonido suave mueve la onda casi tanto como uno fuerte`() {
        fun alcance(amplitud: Int): Float {
            val onda = OndaCircular()
            var pico = 0f
            repeat(60 * 6) {
                onda.avanzar(CUADRO, seno(amplitud, it * 0.9))
                if (it > 60 * 4) for (i in 0 until onda.puntos) pico = maxOf(pico, abs(onda.amplitud(i)))
            }
            return pico
        }
        val fuerte = alcance(120)
        val suave = alcance(12)
        assertTrue("$fuerte vs $suave", suave > 0.6f * fuerte)
    }

    @Test fun `sin lectura la onda se apaga sola`() {
        val onda = OndaCircular()
        repeat(120) { onda.avanzar(CUADRO, seno(100, it * 0.7)) }
        repeat(120) { onda.avanzar(CUADRO, null) }
        for (i in 0 until onda.puntos) assertEquals(0f, onda.amplitud(i), 0.01f)
    }

    @Test fun `reiniciar la deja en cero`() {
        val onda = OndaCircular()
        repeat(120) { onda.avanzar(CUADRO, seno(100, it * 0.7)) }
        onda.reiniciar()
        for (i in 0 until onda.puntos) assertEquals(0f, onda.amplitud(i), 0f)
    }
}
