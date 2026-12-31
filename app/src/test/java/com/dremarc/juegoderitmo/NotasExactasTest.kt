package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotasExactasTest {
    @Test
    fun colaSinSiguienteQuedaIgual() {
        assertEquals(800.0, NotasGuardadas.duracionRecortada(800.0, Double.POSITIVE_INFINITY), 0.0)
    }

    @Test
    fun colaSeRecortaAntesDeLaSiguienteDeLaMismaTecla() {
        val r = NotasGuardadas.duracionRecortada(1000.0, 600.0)
        assertEquals(600.0 - NotasGuardadas.MS_DE_AIRE_ANTES_DE_LA_SIGUIENTE, r, 0.0)
        assertTrue(r < 600.0)
    }

    @Test
    fun colaQueQuedariaCortaDesapareceYNoSePasaDeLaSiguiente() {
        assertEquals(0.0, NotasGuardadas.duracionRecortada(1000.0, 300.0), 0.0)
        assertEquals(0.0, NotasGuardadas.duracionRecortada(1000.0, 100.0), 0.0)
        assertEquals(0.0, NotasGuardadas.duracionRecortada(1000.0, 0.0), 0.0)
    }

    @Test
    fun sinColaSigueSinCola() {
        assertEquals(0.0, NotasGuardadas.duracionRecortada(0.0, 5000.0), 0.0)
        assertEquals(0.0, NotasGuardadas.duracionRecortada(200.0, Double.POSITIVE_INFINITY), 0.0)
    }

    @Test
    fun golpesPegadosDeUnaTeclaSeConservanComoLosGuardoLaCaptura() {
        assertEquals(RegistroDeNotas.DEDUPE_MS.toDouble(), NotasGuardadas.MS_MINIMOS_ENTRE_GOLPES_DE_UNA_TECLA, 0.0)
        val j = JuegoDeNotas()
        assertTrue(j.agregarCaida(0, 1000.0, 1.0, NotasGuardadas.MS_MINIMOS_ENTRE_GOLPES_DE_UNA_TECLA, true))
        assertTrue(j.agregarCaida(0, 1070.0, 2.0, NotasGuardadas.MS_MINIMOS_ENTRE_GOLPES_DE_UNA_TECLA, true))
        assertTrue(j.agregarCaida(0, 1240.0, 3.0, NotasGuardadas.MS_MINIMOS_ENTRE_GOLPES_DE_UNA_TECLA, true))
    }
}
