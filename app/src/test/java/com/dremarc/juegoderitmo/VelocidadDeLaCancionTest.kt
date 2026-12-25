package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO = 1f / 60f

private fun correr(v: VelocidadDeLaCancion, segundos: Float, bpm: Double, intensidad: Float) {
    repeat((segundos * 60).toInt()) { v.avanzar(CUADRO, bpm, intensidad) }
}

class VelocidadDeLaCancionTest {
    @Test fun `una cancion rapida va mas rapido que una lenta`() {
        val lenta = VelocidadDeLaCancion().also { correr(it, 30f, 75.0, 0.2f) }
        val rapida = VelocidadDeLaCancion().also { correr(it, 30f, 174.0, 0.8f) }
        assertTrue("${lenta.factor} vs ${rapida.factor}", rapida.factor > lenta.factor + 0.3f)
    }

    @Test fun `tiene piso y tope`() {
        val minima = VelocidadDeLaCancion().also { correr(it, 60f, 70.0, 0f) }
        val maxima = VelocidadDeLaCancion().also { correr(it, 60f, 400.0, 5f) }
        assertEquals(VelocidadDeLaCancion.MINIMO + 0.0f, minima.factor, 0.05f)
        assertTrue(maxima.factor <= VelocidadDeLaCancion.MAXIMO + 1e-4f)
        assertTrue(maxima.factor > 1.3f)
    }

    @Test fun `cambia poco a poco sin saltos`() {
        val v = VelocidadDeLaCancion()
        correr(v, 20f, 80.0, 0.1f)
        var anterior = v.factor
        var mayorSalto = 0f
        repeat(60 * 20) {
            v.avanzar(CUADRO, 170.0, 0.9f)
            mayorSalto = maxOf(mayorSalto, kotlin.math.abs(v.factor - anterior))
            anterior = v.factor
        }
        assertTrue("salto $mayorSalto", mayorSalto < 0.01f)
    }

    @Test fun `sin tempo conocido da un valor medio y reiniciar vuelve a uno`() {
        val v = VelocidadDeLaCancion().also { correr(it, 60f, 0.0, 0f) }
        assertTrue(v.factor in 0.85f..1.1f)
        v.reiniciar()
        assertEquals(1f, v.factor, 0f)
    }
}
