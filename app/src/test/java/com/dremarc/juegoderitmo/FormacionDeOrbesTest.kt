package com.dremarc.juegoderitmo

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormacionDeOrbesTest {
    @Test fun `el centro se queda dentro de la banda libre durante dos minutos`() {
        val f = FormacionDeOrbes()
        var minX = 9f
        var maxX = -9f
        var minY = 9f
        var maxY = -9f
        repeat(60 * 120) {
            f.avanzar(1f / 60f)
            minX = minOf(minX, f.centroX)
            maxX = maxOf(maxX, f.centroX)
            minY = minOf(minY, f.centroY)
            maxY = maxOf(maxY, f.centroY)
        }
        assertTrue(minX >= FormacionDeOrbes.BANDA_X_MIN && maxX <= FormacionDeOrbes.BANDA_X_MAX)
        assertTrue(minY >= FormacionDeOrbes.BANDA_Y_MIN && maxY <= FormacionDeOrbes.BANDA_Y_MAX)
        assertTrue("sube y baja", maxY - minY > 0.3f)
        assertTrue("va de lado a lado", maxX - minX > 0.07f)
    }

    @Test fun `cada orbe se queda dentro de la banda con cualquier aspecto y cualquier puesto`() {
        for (aspecto in listOf(1.5f, 1.78f, 2.2f, 2.4f)) {
            for (total in 1..3) {
                val f = FormacionDeOrbes()
                repeat(60 * 120) {
                    f.avanzar(1f / 60f)
                    for (p in 0 until total) {
                        val d = FormacionDeOrbes.desfaseDelPuesto(p, total)
                        val x = f.xDelOrbe(d, aspecto)
                        val y = f.yDelOrbe(d)
                        assertTrue("x $x aspecto $aspecto", x >= FormacionDeOrbes.BANDA_X_MIN && x <= FormacionDeOrbes.BANDA_X_MAX)
                        assertTrue("y $y", y >= FormacionDeOrbes.BANDA_Y_MIN && y <= FormacionDeOrbes.BANDA_Y_MAX)
                    }
                }
            }
        }
    }

    @Test fun `el movimiento es continuo sin saltos entre cuadros`() {
        for (dt in listOf(1f / 120f, 1f / 60f, 1f / 30f)) {
            val f = FormacionDeOrbes()
            var px = f.xDelOrbe(0f, 1.78f)
            var py = f.yDelOrbe(0f)
            var peor = 0f
            repeat((120f / dt).toInt()) {
                f.avanzar(dt)
                val x = f.xDelOrbe(0f, 1.78f)
                val y = f.yDelOrbe(0f)
                peor = max(peor, hypot((x - px) * 1.78f, y - py))
                px = x
                py = y
            }
            assertTrue("paso $peor con dt $dt", peor < 0.35f * dt)
        }
    }

    @Test fun `gira cerca de 0 35 radianes por segundo y deriva con los periodos pedidos`() {
        val f = FormacionDeOrbes()
        f.avanzar(10f)
        assertEquals(3.5f, f.giro, 1e-3f)
        val g = FormacionDeOrbes()
        g.avanzar(FormacionDeOrbes.PERIODO_Y)
        assertEquals(FormacionDeOrbes.CENTRO_Y, g.centroY, 1e-3f)
        val h = FormacionDeOrbes()
        h.avanzar(FormacionDeOrbes.PERIODO_X)
        assertEquals(FormacionDeOrbes.CENTRO_X + FormacionDeOrbes.AMPLITUD_X * sin(FormacionDeOrbes.FASE_X).toFloat(), h.centroX, 1e-3f)
    }

    @Test fun `uno orbita solo dos quedan opuestos y tres forman un triangulo equilatero`() {
        val f = FormacionDeOrbes()
        f.avanzar(7.7f)
        val a = 2.2f
        fun px(p: Int, n: Int) = f.xDelOrbe(FormacionDeOrbes.desfaseDelPuesto(p, n), a) * a
        fun py(p: Int, n: Int) = f.yDelOrbe(FormacionDeOrbes.desfaseDelPuesto(p, n))
        assertEquals(FormacionDeOrbes.RADIO, hypot(px(0, 1) - f.centroX * a, py(0, 1) - f.centroY), 1e-4f)
        assertEquals(2f * FormacionDeOrbes.RADIO, hypot(px(0, 2) - px(1, 2), py(0, 2) - py(1, 2)), 1e-4f)
        val lado = FormacionDeOrbes.RADIO * 1.7320508f
        assertEquals(lado, hypot(px(0, 3) - px(1, 3), py(0, 3) - py(1, 3)), 1e-4f)
        assertEquals(lado, hypot(px(1, 3) - px(2, 3), py(1, 3) - py(2, 3)), 1e-4f)
        assertEquals(lado, hypot(px(0, 3) - px(2, 3), py(0, 3) - py(2, 3)), 1e-4f)
    }

    @Test fun `el puesto de cada tipo es fijo y el orden de los tipos no se cruza`() {
        for (total in 1..3) for (p in 0 until total) {
            assertEquals((2.0 * PI * p / total).toFloat(), FormacionDeOrbes.desfaseDelPuesto(p, total), 1e-6f)
        }
        assertTrue(abs(cos(FormacionDeOrbes.desfaseDelPuesto(1, 2)) + 1f) < 1e-5f)
    }
}
