package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ZoomAlRitmoTest {
    private val sinGolpes = BooleanArray(3)

    private fun golpe(b: Int) = BooleanArray(3).also { it[b] = true }

    @Test
    fun silencioDaUno() {
        val z = ZoomAlRitmo()
        var f = 1f
        repeat(100) { f = z.avanzar(0.016f, sinGolpes, floatArrayOf(0f, 0f, 0f)) }
        assertEquals(1f, f, 1e-6f)
    }

    @Test
    fun siempreEntreUnoYTresPorCiento() {
        val z = ZoomAlRitmo()
        val niveles = floatArrayOf(1f, 1f, 1f)
        for (i in 0 until 2000) {
            val f = z.avanzar(0.016f, BooleanArray(3) { i % 7 == it }, niveles)
            assertTrue(f >= 1f && f <= 1.03f + 1e-6f)
        }
    }

    @Test
    fun golpesSubenElZoom() {
        val z = ZoomAlRitmo()
        val niveles = floatArrayOf(1f, 0f, 0f)
        var maximo = 1f
        for (i in 0 until 500) {
            val f = z.avanzar(0.016f, if (i % 30 == 0) golpe(0) else sinGolpes, niveles)
            maximo = maxOf(maximo, f)
        }
        assertTrue(maximo > 1.01f)
    }

    @Test
    fun eligeLaBandaDominante() {
        val z = ZoomAlRitmo()
        val niveles = floatArrayOf(0.2f, 0.2f, 0.9f)
        for (i in 0 until 1000) z.avanzar(0.016f, if (i % 20 == 0) golpe(2) else sinGolpes, niveles)
        assertEquals(2, z.banda)
    }

    @Test
    fun noSaltaSiElRivalNoAguanta() {
        val z = ZoomAlRitmo()
        val niveles = floatArrayOf(0.8f, 0.8f, 0.8f)
        for (i in 0 until 600) z.avanzar(0.016f, if (i % 15 == 0) golpe(0) else sinGolpes, niveles)
        assertEquals(0, z.banda)
        for (i in 0 until 40) z.avanzar(0.016f, if (i % 5 == 0) golpe(1) else sinGolpes, niveles)
        assertEquals(0, z.banda)
    }

    @Test
    fun bandasAlternadasNoParpadean() {
        val z = ZoomAlRitmo()
        val niveles = floatArrayOf(0.7f, 0.7f, 0.7f)
        var anterior = 1f
        var salto = 0f
        for (i in 0 until 1500) {
            val f = z.avanzar(0.016f, if (i % 10 == 0) golpe((i / 10) % 3) else sinGolpes, niveles)
            if (i > 300) salto = maxOf(salto, Math.abs(f - anterior))
            anterior = f
        }
        assertTrue(salto < 0.005f)
    }

    @Test
    fun sinPercusionSigueElNivel() {
        val z = ZoomAlRitmo()
        var f = 1f
        repeat(400) { f = z.avanzar(0.016f, sinGolpes, floatArrayOf(0f, 1f, 0f)) }
        assertTrue(f > 1.0f)
        assertTrue(f <= 1.03f)
    }
}
