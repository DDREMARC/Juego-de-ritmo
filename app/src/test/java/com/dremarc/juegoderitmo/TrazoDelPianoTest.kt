package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrazoDelPianoTest {
    @Test
    fun sonidoSeLeeEnElTiempoPedido() {
        val t = TrazoDelPiano()
        var ms = 0.0
        while (ms <= 1000.0) {
            t.muestrear(ms, if (ms in 400.0..600.0) 1f else 0f, 0.2f, 0f)
            ms += 10.0
        }
        assertEquals(1f, t.nivelSonido(0, 500.0), 0.01f)
        assertEquals(0f, t.nivelSonido(0, 100.0), 0.01f)
        assertEquals(0.2f, t.nivelSonido(1, 700.0), 0.01f)
    }

    @Test
    fun elAnilloNoCreceMasDeSuCapacidad() {
        val t = TrazoDelPiano()
        var ms = 0.0
        repeat(1000) {
            t.muestrear(ms, 0.5f, 0.5f, 0.5f)
            ms += 40.0
        }
        assertEquals(0.5f, t.nivelSonido(2, ms - 40.0), 0.01f)
        assertEquals(0f, t.nivelSonido(2, 100.0), 0.01f)
        repeat(100) { t.tocar(0, ms + it) }
        assertEquals(TrazoDelPiano.TOQUES, t.cantidadDeToques(0))
    }

    @Test
    fun toqueSueltoEsPicoChico() {
        val t = TrazoDelPiano()
        t.tocar(0, 1000.0)
        t.sostener(0, false, 1030.0)
        val pico = t.altura(0, 1000.0)
        assertEquals(TrazoDelPiano.FUERZA_BASE, pico, 0.01f)
        assertEquals(0f, t.altura(0, 1500.0), 0.001f)
        assertEquals(0f, t.altura(0, 900.0), 0.001f)
        assertTrue(t.altura(0, 970.0) in 0.01f..pico)
    }

    @Test
    fun toquesRapidosSubenElPico() {
        val t = TrazoDelPiano()
        var ms = 1000.0
        repeat(4) {
            t.tocar(1, ms)
            t.sostener(1, false, ms + 20)
            ms += 120.0
        }
        assertTrue(t.altura(1, ms - 120.0) > TrazoDelPiano.FUERZA_BASE + 0.4f)
        assertTrue(t.altura(1, ms - 120.0) <= 1f)
    }

    @Test
    fun teclaSostenidaHaceMeseta() {
        val t = TrazoDelPiano()
        t.tocar(2, 1000.0)
        var ms = 1000.0
        while (ms <= 2200.0) {
            t.sostener(2, true, ms)
            ms += 20.0
        }
        t.sostener(2, false, ms)
        assertTrue(t.altura(2, 1100.0) > 0.25f)
        assertTrue(t.altura(2, 2000.0) >= TrazoDelPiano.FUERZA_SOSTENIDA)
        assertEquals(t.altura(2, 1500.0), t.altura(2, 1800.0) - 0f, 0.4f)
        assertTrue(t.altura(2, 2500.0) < t.altura(2, 2000.0))
    }

    @Test
    fun soltarCongelaLaDuracion() {
        val t = TrazoDelPiano()
        t.tocar(0, 0.0)
        t.sostener(0, true, 500.0)
        t.sostener(0, false, 520.0)
        t.sostener(0, true, 5000.0)
        assertEquals(0f, t.altura(0, 3000.0), 0.001f)
    }

    @Test
    fun calificarMarcaElToqueExacto() {
        val t = TrazoDelPiano()
        t.tocar(0, 1000.0)
        t.sostener(0, false, 1010.0)
        t.tocar(0, 1300.0)
        t.sostener(0, false, 1310.0)
        t.calificar(0, true, 1000.0)
        t.calificar(0, false, 1300.0)
        t.altura(0, 1000.0)
        assertEquals(TrazoDelPiano.BIEN, t.resultadoDeLaConsulta)
        t.altura(0, 1300.0)
        assertEquals(TrazoDelPiano.MAL, t.resultadoDeLaConsulta)
    }

    @Test
    fun toquePendienteViejoSeDaPorPerdido() {
        val t = TrazoDelPiano()
        t.tocar(2, 1000.0)
        t.sostener(2, false, 1010.0)
        t.altura(2, 1000.0)
        assertEquals(TrazoDelPiano.PENDIENTE, t.resultadoDeLaConsulta)
        t.muestrear(1000.0 + TrazoDelPiano.MS_PARA_DAR_POR_PERDIDO + 10, 0f, 0f, 0f)
        t.altura(2, 1000.0)
        assertEquals(TrazoDelPiano.MAL, t.resultadoDeLaConsulta)
    }

    @Test
    fun reiniciarLimpiaTodo() {
        val t = TrazoDelPiano()
        t.tocar(0, 10.0)
        t.muestrear(10.0, 1f, 1f, 1f)
        t.reiniciar()
        assertEquals(0, t.cantidadDeToques(0))
        assertEquals(0f, t.nivelSonido(0, 10.0), 0f)
        assertEquals(0f, t.altura(0, 10.0), 0f)
    }

    @Test
    fun sostenidaConfirmadaSeVeBienAunqueSigaAbajo() {
        val t = TrazoDelPiano()
        t.tocar(0, 1000.0)
        var ms = 1000.0
        while (ms <= 2300.0) {
            t.sostener(0, true, ms)
            t.muestrear(ms, 0.5f, 0f, 0f)
            ms += 20.0
        }
        t.calificarSostenida(0, true, 1000.0)
        t.altura(0, 2000.0)
        assertEquals(TrazoDelPiano.BIEN, t.resultadoDeLaConsulta)
    }

    @Test
    fun noEnvejeceMientrasSigueAbajoPeroSiAlSoltar() {
        val t = TrazoDelPiano()
        t.tocar(0, 1000.0)
        t.sostener(0, true, 1100.0)
        t.muestrear(1900.0, 0f, 0f, 0f)
        t.altura(0, 1050.0)
        assertEquals(TrazoDelPiano.PENDIENTE, t.resultadoDeLaConsulta)
        t.sostener(0, false, 2000.0)
        t.muestrear(2100.0, 0f, 0f, 0f)
        t.altura(0, 1050.0)
        assertEquals(TrazoDelPiano.MAL, t.resultadoDeLaConsulta)
    }

    @Test
    fun toquePerdonadoEsNeutroYNoCaduca() {
        val t = TrazoDelPiano()
        t.tocar(1, 1000.0)
        t.sostener(1, false, 1050.0)
        t.perdonar(1, 1000.0)
        t.muestrear(5000.0, 0f, 0f, 0f)
        t.altura(1, 1000.0)
        assertEquals(TrazoDelPiano.NEUTRO, t.resultadoDeLaConsulta)
    }

    @Test
    fun elAnilloDeSonidoCubreAlmenosCincoSegundosA120Hz() {
        assertTrue(TrazoDelPiano.MUESTRAS * TrazoDelPiano.MS_ENTRE_MUESTRAS >= 5000.0)
    }
}
