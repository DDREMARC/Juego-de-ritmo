package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotasPredichasBajasTest {
    private fun campo(n: NotasPredichas, nombre: String): Any {
        val f = NotasPredichas::class.java.getDeclaredField(nombre)
        f.isAccessible = true
        return f.get(n)!!
    }

    @Test
    fun laCadenciaSeMideEntreCapturasYNoEntreCuadros() {
        val n = NotasPredichas()
        val golpes = BooleanArray(3)
        val niveles = floatArrayOf(0.5f, 0.5f, 0.5f)
        var t = 0.0
        var cuadro = 0
        while (t < 4000.0) {
            n.avanzar(t, golpes, niveles, 0, cuadro % 3 == 0)
            t += 16.7
            cuadro++
        }
        val cadencia = campo(n, "cadenciaMs") as Double
        assertTrue("cadencia $cadencia", cadencia > 40.0 && cadencia < 55.0)
    }

    @Test
    fun elSilencioReiniciaExitoYCalidad() {
        val n = NotasPredichas()
        val golpes = BooleanArray(3)
        val sonando = floatArrayOf(0.5f, 0.5f, 0.5f)
        val callado = floatArrayOf(0f, 0f, 0f)
        val exito = campo(n, "exito") as FloatArray
        val calidad = campo(n, "calidad") as FloatArray
        var t = 0.0
        while (t < 1000.0) {
            n.avanzar(t, golpes, sonando, 0)
            t += 16.7
        }
        exito[1] = 0.3f
        calidad[1] = 0.7f
        while (t < 4000.0) {
            n.avanzar(t, golpes, callado, 0)
            t += 16.7
        }
        assertEquals(0f, calidad[1], 0f)
        assertEquals(0.8f, exito[1], 0f)
    }
}
