package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val CUADRO = 1f / 60f
private const val DOS_PI = (2.0 * PI).toFloat()

private fun correr(r: RitmoVisual, segundos: Float, bpm: Double, conocido: Boolean, intensidad: Float, sonando: Boolean) {
    repeat((segundos * 60).toInt()) { r.avanzar(CUADRO, bpm, conocido, intensidad, sonando) }
}

private fun distancia(a: Float, b: Float): Float {
    var d = abs(a - b)
    if (d > DOS_PI / 2f) d = DOS_PI - d
    return d
}

class RitmoVisualTest {
    @Test fun `ritmo desconocido da uno`() {
        assertEquals(1f, RitmoVisual.objetivo(0.0, false, 0.9f, true), 1e-6f)
        assertEquals(1f, RitmoVisual.objetivo(150.0, false, 0.9f, true), 1e-6f)
        assertEquals(1f, RitmoVisual.objetivo(0.0, true, 0.9f, true), 1e-6f)
    }

    @Test fun `silencio o pausa va lento`() {
        val f = RitmoVisual.objetivo(170.0, true, 1f, false)
        assertTrue(f in 0.5f..0.6f)
        val r = RitmoVisual().also { correr(it, 20f, 170.0, true, 1f, false) }
        assertTrue(r.factor in 0.5f..0.6f)
    }

    @Test fun `cancion calma va lenta y cancion intensa va rapida`() {
        val calma = RitmoVisual.objetivo(70.0, true, 0.1f, true)
        val intensa = RitmoVisual.objetivo(180.0, true, 1f, true)
        assertEquals(0.6f, calma, 1e-5f)
        assertEquals(1.5f, intensa, 1e-5f)
        assertTrue(intensa > calma + 0.8f)
        assertTrue(RitmoVisual.objetivo(150.0, true, 0.2f, true) < RitmoVisual.objetivo(150.0, true, 0.9f, true))
    }

    @Test fun `el objetivo siempre queda dentro de los limites`() {
        for (bpm in listOf(1.0, 40.0, 70.0, 120.0, 180.0, 400.0)) {
            for (i in listOf(-1f, 0f, 0.5f, 1f, 5f)) {
                for (s in listOf(true, false)) {
                    for (c in listOf(true, false)) {
                        val f = RitmoVisual.objetivo(bpm, c, i, s)
                        assertTrue("$bpm $i $s $c -> $f", f >= RitmoVisual.FACTOR_MINIMO && f <= RitmoVisual.FACTOR_MAXIMO)
                    }
                }
            }
        }
    }

    @Test fun `el factor sube sin saltos y sin pasarse`() {
        val r = RitmoVisual()
        var anterior = r.factor
        val meta = RitmoVisual.objetivo(180.0, true, 1f, true)
        var maxSalto = 0f
        repeat(60 * 15) {
            r.avanzar(CUADRO, 180.0, true, 1f, true)
            assertTrue(r.factor >= anterior - 1e-6f)
            assertTrue(r.factor <= meta + 1e-5f)
            maxSalto = maxOf(maxSalto, r.factor - anterior)
            anterior = r.factor
        }
        assertTrue(maxSalto < 0.02f)
        assertEquals(meta, r.factor, 0.02f)
    }

    @Test fun `el factor baja monotono al llegar el silencio`() {
        val r = RitmoVisual().also { correr(it, 20f, 170.0, true, 1f, true) }
        var anterior = r.factor
        repeat(60 * 10) {
            r.avanzar(CUADRO, 170.0, true, 1f, false)
            assertTrue(r.factor <= anterior + 1e-6f)
            assertTrue(r.factor >= RitmoVisual.FACTOR_EN_SILENCIO - 1e-5f)
            anterior = r.factor
        }
    }

    @Test fun `tarda alrededor de un segundo y medio en alcanzar la mayor parte`() {
        val r = RitmoVisual()
        correr(r, 1.5f, 180.0, true, 1f, true)
        val meta = RitmoVisual.objetivo(180.0, true, 1f, true)
        val avance = (r.factor - 1f) / (meta - 1f)
        assertEquals(0.63f, avance, 0.05f)
    }

    @Test fun `la fase por latido avanza medio ciclo por latido`() {
        val r = RitmoVisual()
        correr(r, 6f, 120.0, true, 0.5f, true)
        val inicio = r.fase
        correr(r, 0.5f, 120.0, true, 0.5f, true)
        val avance = ((r.fase - inicio) + DOS_PI) % DOS_PI
        assertEquals(PI.toFloat(), avance, 0.25f)
    }

    @Test fun `la fase es continua en todo cambio`() {
        val r = RitmoVisual()
        var anterior = r.fase
        var maxPaso = 0f
        val bpms = doubleArrayOf(0.0, 90.0, 90.0, 170.0, 170.0, 60.0, 130.0)
        for (b in bpms) {
            repeat(60 * 4) { k ->
                val fraccion = if (b > 0.0) ((k / 60f) * (b / 60.0).toFloat()) % 1f else Float.NaN
                r.avanzar(CUADRO, b, b > 0.0, 0.6f, k < 200, fraccion)
                maxPaso = maxOf(maxPaso, distancia(anterior, r.fase))
                anterior = r.fase
                assertTrue(r.fase >= 0f && r.fase < DOS_PI)
            }
        }
        assertTrue("salto $maxPaso", maxPaso < 0.25f)
    }

    @Test fun `la fase se acerca al latido sin saltar`() {
        val r = RitmoVisual()
        correr(r, 5f, 120.0, true, 0.5f, true)
        var maxPaso = 0f
        var anterior = r.fase
        repeat(60 * 8) { k ->
            val fraccion = ((k / 60f) * 2f + 0.37f) % 1f
            r.avanzar(CUADRO, 120.0, true, 0.5f, true, fraccion)
            maxPaso = maxOf(maxPaso, distancia(anterior, r.fase))
            anterior = r.fase
        }
        assertTrue("salto $maxPaso", maxPaso < 0.2f)
        val fraccionFinal = ((8 * 60 - 1) / 60f * 2f + 0.37f) % 1f
        val deseada = PI.toFloat() * fraccionFinal
        var e = (r.fase - deseada) % PI.toFloat()
        if (e > PI.toFloat() / 2f) e -= PI.toFloat()
        if (e < -PI.toFloat() / 2f) e += PI.toFloat()
        assertTrue("error $e", abs(e) < 0.35f)
    }

    @Test fun `latidos por segundo se pliegan al rango`() {
        assertEquals(2f, RitmoVisual.latidosPorSegundo(120.0), 1e-5f)
        assertEquals(2.25f, RitmoVisual.latidosPorSegundo(270.0), 1e-4f)
        assertEquals(1.2f, RitmoVisual.latidosPorSegundo(36.0 * 2), 0.21f)
        for (b in listOf(30.0, 50.0, 90.0, 200.0, 400.0)) {
            val l = RitmoVisual.latidosPorSegundo(b)
            assertTrue(l >= RitmoVisual.LATIDOS_MINIMOS_POR_SEGUNDO && l <= RitmoVisual.LATIDOS_MAXIMOS_POR_SEGUNDO)
        }
    }

    @Test fun `sin ritmo la fase avanza libre y mas lenta en silencio`() {
        val a = RitmoVisual().also { correr(it, 10f, 0.0, false, 0f, true) }
        val b = RitmoVisual().also { correr(it, 10f, 0.0, false, 0f, false) }
        val ia = a.fase
        val ib = b.fase
        a.avanzar(0.1f, 0.0, false, 0f, true)
        b.avanzar(0.1f, 0.0, false, 0f, false)
        val da = (a.fase - ia + DOS_PI) % DOS_PI
        val db = (b.fase - ib + DOS_PI) % DOS_PI
        assertTrue("$da $db", da > db)
        assertTrue(!a.enLatido && !b.enLatido)
    }
}
