package com.dremarc.juegoderitmo

import com.dremarc.juegoderitmo.PartesDeLaCancion.Parte
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PartesDeLaCancionTest {
    private val dt = 1f / 60f

    private fun cancion(i: Int, c: Caracteristicas) {
        val t = i * dt
        val golpe = i % 15 == 0
        c.percusivo = 0.5f
        c.planitud = 0.2f
        c.centroideHz = 1500f
        c.golpes = 0
        when {
            t < 10f -> {
                c.nivel = 0.15f
                c.flujo = 0.05f
            }
            t < 16f -> {
                c.nivel = 0.2f + 0.5f * (t - 10f) / 6f
                c.flujo = 0.4f
            }
            t < 26f -> {
                c.nivel = 0.9f
                c.flujo = if (golpe) 0.6f else 0.35f
                c.golpes = if (golpe) 1 else 0
            }
            t < 34f -> {
                c.nivel = 0.15f
                c.flujo = 0.05f
            }
            else -> {
                c.nivel = 0.6f
                c.flujo = 0.03f
            }
        }
    }

    private class Cambio(val segundo: Float, val parte: Parte)

    private fun correr(p: PartesDeLaCancion, total: Int): List<Cambio> {
        val lista = ArrayList<Cambio>()
        val c = Caracteristicas()
        for (i in 0 until total * 60) {
            cancion(i, c)
            p.avanzar(dt, c)
            if (p.cambioAhora) lista.add(Cambio(i * dt, p.parte))
        }
        return lista
    }

    @Test fun `partes salen en orden cerca de cada frontera`() {
        val p = PartesDeLaCancion()
        val cambios = correr(p, 42)
        val esperadas = listOf(Parte.SUBIDA, Parte.CLIMAX, Parte.CALMA, Parte.SOSTENIDO)
        val fronteras = listOf(10f, 16f, 26f, 34f)
        assertEquals(esperadas, cambios.map { it.parte })
        for (k in esperadas.indices) {
            val s = cambios[k].segundo
            assertTrue("${esperadas[k]} en $s", s >= fronteras[k] && s <= fronteras[k] + 3f)
        }
    }

    @Test fun `no parpadea`() {
        val p = PartesDeLaCancion()
        val cambios = correr(p, 42)
        for (k in 1 until cambios.size) {
            assertTrue(cambios[k].segundo - cambios[k - 1].segundo >= 2.5f - 0.02f)
        }
    }

    @Test fun `ruido parejo no cambia nada`() {
        val p = PartesDeLaCancion()
        val c = Caracteristicas()
        var cambios = 0
        for (i in 0 until 3600) {
            c.nivel = 0.5f + 0.02f * (i % 7)
            c.flujo = 0.2f
            c.golpes = if (i % 20 == 0) 1 else 0
            p.avanzar(dt, c)
            if (p.cambioAhora) cambios++
        }
        assertEquals(0, cambios)
        assertEquals(Parte.CALMA, p.parte)
    }

    @Test fun `reiniciar vuelve a calma`() {
        val p = PartesDeLaCancion()
        correr(p, 42)
        p.reiniciar()
        assertEquals(Parte.CALMA, p.parte)
        assertEquals(0f, p.segundosEnLaParte, 0f)
    }

    @Test fun `costo bajo`() {
        val p = PartesDeLaCancion()
        val c = Caracteristicas()
        c.nivel = 0.6f
        c.flujo = 0.3f
        repeat(20000) { p.avanzar(dt, c) }
        val t0 = System.nanoTime()
        for (i in 0 until 100000) {
            c.golpes = i % 3
            p.avanzar(dt, c)
        }
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertTrue("ms=$ms", ms < 50)
    }

    @Test fun `un golpe en el primer cuadro no inventa un climax`() {
        val p = PartesDeLaCancion()
        val c = Caracteristicas()
        c.nivel = 0.8f
        c.flujo = 0.2f
        c.golpes = 1
        p.avanzar(1f / 120f, c)
        c.golpes = 0
        repeat(60 * 6) {
            p.avanzar(dt, c)
            assertTrue(p.parte != Parte.CLIMAX)
        }
    }
}
