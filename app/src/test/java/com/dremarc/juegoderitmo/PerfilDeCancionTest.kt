package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PerfilDeCancionTest {
    private val dt = 1f / 60f

    private fun percusiva(i: Int, c: Caracteristicas) {
        val golpe = i % 15 == 0
        c.nivel = 0.8f
        c.flujo = if (golpe) 0.6f else 0.2f
        c.planitud = if ((i / 30) % 2 == 0) 0.15f else 0.25f
        c.centroideHz = 4000f
        c.percusivo = 0.9f
        c.golpes = if (golpe) 1 else 0
    }

    private fun acustica(i: Int, c: Caracteristicas) {
        val t = i * dt
        c.nivel = 0.5f + 0.3f * sin(2.0 * PI * t / 6.0).toFloat()
        c.flujo = 0.15f
        c.planitud = 0.05f
        c.centroideHz = 500f
        c.percusivo = 0.1f
        c.golpes = if (i % 240 == 0) 1 else 0
    }

    private fun correr(p: PerfilDeCancion, segundos: Int, desde: Int, f: (Int, Caracteristicas) -> Unit): Int {
        val c = Caracteristicas()
        val fin = desde + segundos * 60
        for (i in desde until fin) {
            f(i, c)
            p.avanzar(dt, c)
        }
        return fin
    }

    private fun valores(p: PerfilDeCancion) = floatArrayOf(
        p.percusion, p.brillo, p.ruido, p.densidadDeGolpes, p.dinamica
    )

    @Test fun `separa percusiva de acustica`() {
        val a = PerfilDeCancion()
        val b = PerfilDeCancion()
        correr(a, 60, 0, ::percusiva)
        correr(b, 60, 0, ::acustica)
        assertTrue(a.percusion > b.percusion + 0.5f)
        assertTrue(a.brillo > b.brillo + 0.2f)
        assertTrue(a.densidadDeGolpes > b.densidadDeGolpes + 0.3f)
        assertTrue(a.dinamica < b.dinamica)
        assertTrue(a.sensibilidad() > b.sensibilidad())
        assertTrue(a.separacionDeNotasMs() > b.separacionDeNotasMs())
        assertTrue(a.exigencia() > b.exigencia())
        assertEquals(4f, a.golpesPorSegundo, 1.5f)
    }

    @Test fun `ayudas se quedan en rango`() {
        val p = PerfilDeCancion()
        val c = Caracteristicas()
        c.nivel = 5f
        c.flujo = 5f
        c.planitud = 5f
        c.centroideHz = 90000f
        c.percusivo = 5f
        c.golpes = 50
        for (i in 0 until 3000) p.avanzar(dt, c)
        for (v in valores(p)) assertTrue(v in 0f..1f)
        assertTrue(p.sensibilidad() in 0.7f..1.3f)
        assertTrue(p.separacionDeNotasMs() in 350f..700f)
        assertTrue(p.exigencia() in 0f..1f)
        p.reiniciar()
        for (v in valores(p)) assertEquals(0f, v, 0f)
    }

    @Test fun `se mueve poco a poco`() {
        for (f in listOf(::percusiva, ::acustica)) {
            val p = PerfilDeCancion()
            var i = correr(p, 40, 0, f)
            var antes = valores(p)
            repeat(60) {
                i = correr(p, 1, i, f)
                val ahora = valores(p)
                for (k in ahora.indices) assertTrue(abs(ahora[k] - antes[k]) < 0.05f)
                antes = ahora
            }
        }
    }

    @Test fun `cambio de genero no salta`() {
        val p = PerfilDeCancion()
        var i = correr(p, 40, 0, ::percusiva)
        val antes = p.percusion
        i = correr(p, 1, i, ::acustica)
        assertTrue(abs(p.percusion - antes) < 0.15f)
        correr(p, 80, i, ::acustica)
        assertTrue(p.percusion < antes - 0.5f)
    }

    @Test fun `ruido alto da ruido alto`() {
        val p = PerfilDeCancion()
        correr(p, 40, 0) { _, c ->
            c.nivel = 0.5f
            c.flujo = 0.3f
            c.planitud = 0.95f
            c.centroideHz = 3000f
        }
        assertTrue(p.ruido > 0.85f)
    }

    @Test fun `costo bajo`() {
        val p = PerfilDeCancion()
        val c = Caracteristicas()
        c.nivel = 0.6f
        c.flujo = 0.3f
        c.centroideHz = 1500f
        repeat(20000) { p.avanzar(dt, c) }
        val t0 = System.nanoTime()
        for (i in 0 until 100000) {
            c.golpes = i % 3
            p.avanzar(dt, c)
        }
        val ms = (System.nanoTime() - t0) / 1_000_000
        assertTrue("ms=$ms", ms < 50)
    }

    @Test fun `el primer cuadro no dispara la tasa de golpes`() {
        val p = PerfilDeCancion()
        val c = Caracteristicas()
        c.nivel = 0.5f
        c.flujo = 0.2f
        c.golpes = 1
        p.avanzar(1f / 120f, c)
        assertEquals(0f, p.golpesPorSegundo, 0f)
        assertEquals(0f, p.densidadDeGolpes, 0f)
    }
}
