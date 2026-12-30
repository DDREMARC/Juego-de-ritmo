package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DuracionDeAvisosTest {

    private fun visibles(a: DuracionDeAvisos, clave: Int, hasta: Float): Float {
        var t = 0f
        var visible = 0f
        while (t < hasta) {
            if (a.avanzar(clave, 0.05f) > 0f) visible += 0.05f
            t += 0.05f
        }
        return visible
    }

    @Test
    fun elAvisoSeVeComoMuchoCuatroSegundos() {
        val a = DuracionDeAvisos()
        val v = visibles(a, DuracionDeAvisos.OFRECER, 12f)
        assertTrue(v <= 4.06f)
        assertTrue(v >= 3.9f)
    }

    @Test
    fun laPreguntaSeVeComoMuchoSeisSegundos() {
        val a = DuracionDeAvisos()
        val v = visibles(a, DuracionDeAvisos.PREGUNTA, 20f)
        assertTrue(v <= 6.06f)
        assertTrue(v >= 5.9f)
    }

    @Test
    fun nuncaVuelveEnLaMismaCancion() {
        val a = DuracionDeAvisos()
        visibles(a, DuracionDeAvisos.SUBIENDO, 10f)
        assertTrue(a.agotado(DuracionDeAvisos.SUBIENDO))
        a.avanzar(0, 0.05f)
        assertEquals(0f, a.avanzar(DuracionDeAvisos.SUBIENDO, 0.05f), 0f)
        assertEquals(0f, visibles(a, DuracionDeAvisos.SUBIENDO, 5f), 0f)
    }

    @Test
    fun alReiniciarLaCancionVuelveAMostrarse() {
        val a = DuracionDeAvisos()
        visibles(a, DuracionDeAvisos.OFRECER, 10f)
        a.reiniciar()
        assertTrue(a.avanzar(DuracionDeAvisos.OFRECER, 0.05f) > 0f)
    }

    @Test
    fun desvaneceEnLosUltimosTresDecimas() {
        val a = DuracionDeAvisos()
        assertEquals(1f, a.avanzar(DuracionDeAvisos.OFRECER, 0.05f), 0f)
        var ultimo = 1f
        var t = 0.05f
        while (t < 3.6f) { ultimo = a.avanzar(DuracionDeAvisos.OFRECER, 0.05f); t += 0.05f }
        assertEquals(1f, ultimo, 0f)
        var minimo = 1f
        while (t < 4.0f) { minimo = minOf(minimo, a.avanzar(DuracionDeAvisos.OFRECER, 0.05f)); t += 0.05f }
        assertTrue(minimo < 0.4f)
    }

    @Test
    fun cadaAvisoGastaSuPropioTiempo() {
        val a = DuracionDeAvisos()
        visibles(a, DuracionDeAvisos.SUBIENDO, 6f)
        assertTrue(a.avanzar(DuracionDeAvisos.PREGUNTA, 0.05f) > 0f)
    }

    @Test
    fun unaNuevaOfertaVuelveAMostrarseTrasAgotarse() {
        val a = DuracionDeAvisos()
        visibles(a, DuracionDeAvisos.OFRECER, 10f)
        assertTrue(a.agotado(DuracionDeAvisos.OFRECER))
        a.avanzar(0, 0.05f)
        assertTrue(a.avanzar(DuracionDeAvisos.OFRECER, 0.05f) > 0f)
        assertTrue(visibles(a, DuracionDeAvisos.OFRECER, 10f) >= 3.8f)
    }

    @Test
    fun unaNuevaPreguntaVuelveAMostrarse() {
        val a = DuracionDeAvisos()
        visibles(a, DuracionDeAvisos.PREGUNTA, 10f)
        a.avanzar(0, 0.05f)
        assertTrue(a.avanzar(DuracionDeAvisos.PREGUNTA, 0.05f) > 0f)
    }

    @Test
    fun sinDibujarElTiempoNoCorre() {
        val a = DuracionDeAvisos()
        for (i in 0 until 200) a.avanzar(DuracionDeAvisos.OFRECER, 0.05f, false)
        assertFalse(a.agotado(DuracionDeAvisos.OFRECER))
        assertEquals(1f, a.avanzar(DuracionDeAvisos.OFRECER, 0.05f, true), 0f)
        assertTrue(visibles(a, DuracionDeAvisos.OFRECER, 10f) >= 3.8f)
    }
}
