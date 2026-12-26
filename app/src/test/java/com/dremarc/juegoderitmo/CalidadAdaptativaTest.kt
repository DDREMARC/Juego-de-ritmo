package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalidadAdaptativaTest {

    private fun correr(c: CalidadAdaptativa, segundos: Float, cuadro: Float) {
        var t = 0f
        while (t < segundos) {
            c.avanzar(cuadro)
            t += cuadro
        }
    }

    @Test
    fun conCuadrosRapidosNuncaBaja() {
        val c = CalidadAdaptativa()
        correr(c, 60f, 0.0083f)
        assertEquals(0, c.nivel)
    }

    @Test
    fun conSesentaCuadrosFirmesNoBaja() {
        val c = CalidadAdaptativa()
        correr(c, 60f, 0.0167f)
        assertEquals(0, c.nivel)
    }

    @Test
    fun unTironSueltoNoBaja() {
        val c = CalidadAdaptativa()
        correr(c, 5f, 0.0083f)
        c.avanzar(0.2f)
        correr(c, 5f, 0.0083f)
        assertEquals(0, c.nivel)
    }

    @Test
    fun unaPausaLargaSeIgnora() {
        val c = CalidadAdaptativa()
        correr(c, 3f, 0.0083f)
        repeat(20) { c.avanzar(1.5f) }
        assertEquals(0, c.nivel)
    }

    @Test
    fun treintaCuadrosPorSegundoBajanPorEscalones() {
        val c = CalidadAdaptativa()
        correr(c, 2f, 0.033f)
        assertEquals(0, c.nivel)
        correr(c, 2f, 0.033f)
        assertEquals(1, c.nivel)
        correr(c, 4f, 0.033f)
        assertEquals(2, c.nivel)
        correr(c, 30f, 0.033f)
        assertEquals(2, c.nivel)
    }

    @Test
    fun alRecuperarseVuelveDespuesDeEsperar() {
        val c = CalidadAdaptativa()
        correr(c, 10f, 0.033f)
        assertEquals(2, c.nivel)
        correr(c, 6f, 0.0083f)
        assertEquals(2, c.nivel)
        correr(c, 4f, 0.0083f)
        assertEquals(1, c.nivel)
        correr(c, 10f, 0.0083f)
        assertEquals(0, c.nivel)
    }

    @Test
    fun entreLosUmbralesNoCambiaNada() {
        val c = CalidadAdaptativa()
        correr(c, 10f, 0.033f)
        val bajo = c.nivel
        correr(c, 60f, 0.020f)
        assertEquals(bajo, c.nivel)
    }

    @Test
    fun siRebotaEsperaCadaVezMas() {
        val c = CalidadAdaptativa()
        correr(c, 10f, 0.033f)
        correr(c, 9f, 0.0083f)
        assertEquals(1, c.nivel)
        correr(c, 4f, 0.033f)
        assertEquals(2, c.nivel)
        correr(c, 9f, 0.0083f)
        assertEquals(2, c.nivel)
        correr(c, 9f, 0.0083f)
        assertEquals(1, c.nivel)
    }

    @Test
    fun reiniciarVuelveAlMaximo() {
        val c = CalidadAdaptativa()
        correr(c, 10f, 0.033f)
        assertTrue(c.nivel > 0)
        c.reiniciar()
        assertEquals(0, c.nivel)
    }
}
