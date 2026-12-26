package com.dremarc.juegoderitmo

import org.junit.Assert.assertEquals
import org.junit.Test

class ReflejoDelPianoTest {
    @Test fun `los escalones dan 30 20 10 y 0`() {
        assertEquals(0, ReflejoDelPiano.bonoPara(0.0))
        assertEquals(0, ReflejoDelPiano.bonoPara(89.9))
        assertEquals(30, ReflejoDelPiano.bonoPara(90.0))
        assertEquals(30, ReflejoDelPiano.bonoPara(160.0))
        assertEquals(20, ReflejoDelPiano.bonoPara(160.1))
        assertEquals(20, ReflejoDelPiano.bonoPara(250.0))
        assertEquals(10, ReflejoDelPiano.bonoPara(250.1))
        assertEquals(10, ReflejoDelPiano.bonoPara(340.0))
        assertEquals(0, ReflejoDelPiano.bonoPara(340.1))
    }

    @Test fun `adelantarse o un valor raro no da nada ni cuenta`() {
        val r = ReflejoDelPiano()
        assertEquals(0, r.registrar(-1.0))
        assertEquals(0, r.registrar(Double.NaN))
        assertEquals(0, r.registrar(ReflejoDelPiano.MAXIMO_MS + 1.0))
        assertEquals(0, r.registrar(89.0))
        assertEquals(0, r.cantidad)
        assertEquals(0, r.puntosExtra)
    }

    @Test fun `un toque anticipado de menos de 90 ms no cuenta en promedio ni mejor`() {
        val r = ReflejoDelPiano()
        assertEquals(20, r.registrar(200.0))
        assertEquals(0, r.registrar(40.0))
        assertEquals(1, r.cantidad)
        assertEquals(200.0, r.promedioMs, 1e-9)
        assertEquals(200.0, r.mejorMs, 1e-9)
        assertEquals(20, r.puntosExtra)
    }

    @Test fun `lleva promedio mejor y puntos`() {
        val r = ReflejoDelPiano()
        assertEquals(30, r.registrar(150.0))
        assertEquals(20, r.registrar(200.0))
        assertEquals(10, r.registrar(300.0))
        assertEquals(3, r.cantidad)
        assertEquals(60, r.puntosExtra)
        assertEquals(150.0, r.mejorMs, 1e-9)
        assertEquals(216.666, r.promedioMs, 0.01)
    }

    @Test fun `reiniciar lo deja en cero`() {
        val r = ReflejoDelPiano()
        r.registrar(100.0)
        r.reiniciar()
        assertEquals(0, r.cantidad)
        assertEquals(0, r.puntosExtra)
        assertEquals(0.0, r.mejorMs, 0.0)
        assertEquals(0.0, r.promedioMs, 0.0)
        assertEquals(30, r.registrar(120.0))
        assertEquals(120.0, r.mejorMs, 1e-9)
    }

    @Test fun `el escalon del texto sale del bono`() {
        assertEquals(3, ReflejoDelPiano.escalonDe(30))
        assertEquals(2, ReflejoDelPiano.escalonDe(20))
        assertEquals(1, ReflejoDelPiano.escalonDe(10))
        assertEquals(0, ReflejoDelPiano.escalonDe(0))
    }
}
